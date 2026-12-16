package com.huisong.fin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.fin.entity.FinAccount;
import com.huisong.fin.entity.FinPeriod;
import com.huisong.fin.entity.FinVoucher;
import com.huisong.fin.entity.FinVoucherItem;
import com.huisong.fin.mapper.FinAccountMapper;
import com.huisong.fin.mapper.FinVoucherItemMapper;
import com.huisong.fin.mapper.FinPeriodMapper;
import com.huisong.fin.mapper.FinVoucherMapper;
import com.huisong.fin.service.FinVoucherService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 凭证服务实现。
 *
 * <p><b>三条红线</b>（见 30_YC会计引擎设计）：
 * <ol>
 *   <li>业务不直接改账——业务只调 {@link #autoGenerate} 生成草稿，会计审核才记账；</li>
 *   <li>记账后只能红冲——{@link #remove} 只允许删草稿；</li>
 *   <li>期间结账是硬闸——已结账期间禁止新增/修改凭证。</li>
 * </ol>
 * </p>
 *
 * @author 技术线
 * @since 2026-12-11
 */
@Service
public class FinVoucherServiceImpl implements FinVoucherService {

    private static final int ST_DRAFT = 0;
    private static final int ST_AUDITED = 1;
    private static final int ST_POSTED = 2;
    private static final int ST_REVERSED = 3;
    /** 当前为单租户部署，与凭证/科目写入保持一致 */
    private static final long TENANT_ID = 0L;

    private final FinVoucherMapper voucherMapper;
    private final FinVoucherItemMapper itemMapper;
    private final FinAccountMapper accountMapper;
    private final FinPeriodMapper periodMapper;

    public FinVoucherServiceImpl(FinVoucherMapper voucherMapper, FinVoucherItemMapper itemMapper,
                                 FinAccountMapper accountMapper, FinPeriodMapper periodMapper) {
        this.voucherMapper = voucherMapper;
        this.itemMapper = itemMapper;
        this.accountMapper = accountMapper;
        this.periodMapper = periodMapper;
    }

    @Override
    public PageResult<FinVoucher> page(String period, Integer status, String bizType,
                                       int pageNum, int pageSize) {
        LambdaQueryWrapper<FinVoucher> w = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(period)) {
            w.eq(FinVoucher::getPeriod, period);
        }
        if (status != null) {
            w.eq(FinVoucher::getStatus, status);
        }
        if (StringUtils.hasText(bizType)) {
            w.eq(FinVoucher::getBizType, bizType);
        }
        w.orderByDesc(FinVoucher::getVoucherDate).orderByDesc(FinVoucher::getId);
        Page<FinVoucher> p = voucherMapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(p.getTotal(), pageNum, pageSize, p.getRecords());
    }

    @Override
    public FinVoucher detail(Long id) {
        FinVoucher v = voucherMapper.selectById(id);
        if (v == null) {
            throw new BizException(404, "凭证不存在");
        }
        v.setItems(items(id));
        return v;
    }

    @Override
    public List<FinVoucherItem> items(Long voucherId) {
        return itemMapper.selectList(new LambdaQueryWrapper<FinVoucherItem>()
                .eq(FinVoucherItem::getVoucherId, voucherId)
                .orderByAsc(FinVoucherItem::getLineNo));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(FinVoucher voucher, Long operatorId) {
        if (voucher.getVoucherDate() == null) {
            throw new BizException(400, "凭证日期不能为空");
        }
        String period = periodOf(voucher.getVoucherDate());
        if (isClosed(lockPeriod(period))) {
            throw new BizException(409, "会计期间 " + period + " 已结账，不能新增凭证");
        }
        List<FinVoucherItem> lines = voucher.getItems();
        validateLines(lines);

        if (voucher.getId() == null) {
            FinVoucher v = new FinVoucher();
            v.setVoucherNo(nextVoucherNo(voucher.getVoucherDate()));
            v.setPeriod(period);
            v.setVoucherDate(voucher.getVoucherDate());
            v.setVoucherType(StringUtils.hasText(voucher.getVoucherType()) ? voucher.getVoucherType() : "JZ");
            v.setSource("MANUAL");
            v.setSummary(StringUtils.hasText(voucher.getSummary()) ? voucher.getSummary() : lines.get(0).getSummary());
            v.setAttachCount(voucher.getAttachCount() == null ? 0 : voucher.getAttachCount());
            v.setStatus(ST_DRAFT);
            v.setCreatedBy(operatorId);
            v.setCreateTime(LocalDateTime.now());
            v.setTenantId(0L);
            fillTotals(v, lines);
            voucherMapper.insert(v);
            insertItems(v.getId(), lines);
            return v.getId();
        }

        FinVoucher old = mustGet(voucher.getId());
        if (old.getStatus() != ST_DRAFT) {
            throw new BizException(409, "只有草稿凭证可以修改");
        }
        if (isClosed(lockPeriod(old.getPeriod()))) {
            throw new BizException(409, "会计期间已结账，不能修改凭证");
        }
        FinVoucher upd = new FinVoucher();
        upd.setId(old.getId());
        upd.setVoucherDate(voucher.getVoucherDate());
        upd.setPeriod(period);
        upd.setSummary(voucher.getSummary());
        upd.setAttachCount(voucher.getAttachCount());
        fillTotals(upd, lines);
        voucherMapper.updateById(upd);

        itemMapper.delete(new LambdaQueryWrapper<FinVoucherItem>()
                .eq(FinVoucherItem::getVoucherId, old.getId()));
        insertItems(old.getId(), lines);
        return old.getId();
    }

    @Override
    public void audit(Long id, Long operatorId) {
        FinVoucher v = mustGet(id);
        if (v.getStatus() != ST_DRAFT) {
            throw new BizException(409, "只有草稿凭证可以审核");
        }
        FinVoucher upd = new FinVoucher();
        upd.setId(id);
        upd.setStatus(ST_AUDITED);
        upd.setAuditBy(operatorId);
        upd.setAuditTime(LocalDateTime.now());
        voucherMapper.updateById(upd);
    }

    @Override
    public void post(Long id, Long operatorId) {
        FinVoucher v = mustGet(id);
        if (v.getStatus() != ST_AUDITED) {
            throw new BizException(409, "只有已审核凭证可以记账");
        }
        if (isClosed(lockPeriod(v.getPeriod()))) {
            throw new BizException(409, "会计期间 " + v.getPeriod() + " 已结账，不能记账");
        }
        FinVoucher upd = new FinVoucher();
        upd.setId(id);
        upd.setStatus(ST_POSTED);
        upd.setPostBy(operatorId);
        upd.setPostTime(LocalDateTime.now());
        voucherMapper.updateById(upd);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long reverse(Long id, Long operatorId) {
        FinVoucher v = mustGet(id);
        if (v.getStatus() != ST_POSTED) {
            throw new BizException(409, "只有已记账凭证可以红冲");
        }
        List<FinVoucherItem> old = items(id);
        List<FinVoucherItem> rev = new ArrayList<>();
        for (FinVoucherItem it : old) {
            FinVoucherItem n = new FinVoucherItem();
            n.setSummary("红冲：" + it.getSummary());
            n.setSubjectCode(it.getSubjectCode());
            n.setSubjectName(it.getSubjectName());
            n.setDirection("D".equals(it.getDirection()) ? "C" : "D");
            n.setAmount(it.getAmount());
            n.setAuxDeptId(it.getAuxDeptId());
            n.setAuxCustomerId(it.getAuxCustomerId());
            n.setAuxSupplierId(it.getAuxSupplierId());
            rev.add(n);
        }
        FinVoucher rv = new FinVoucher();
        rv.setVoucherNo(nextVoucherNo(LocalDate.now()));
        rv.setPeriod(periodOf(LocalDate.now()));
        rv.setVoucherDate(LocalDate.now());
        rv.setVoucherType(v.getVoucherType());
        rv.setSource("MANUAL");
        rv.setBizType(v.getBizType());
        // 红冲凭证不继承 biz_id：红冲是会计行为，不是「业务单据又生成了一张凭证」。
        // 继承会导致 uk_fin_voucher_active_biz 与原凭证撞键（原凭证此时仍是已记账），
        // 也会让原单据在作废后无法重新生成。biz_no 保留用于追溯。
        rv.setBizId(null);
        rv.setBizNo(v.getBizNo());
        rv.setSummary("红冲 " + v.getVoucherNo());
        rv.setAttachCount(0);
        rv.setStatus(ST_POSTED);
        rv.setPostBy(operatorId);
        rv.setPostTime(LocalDateTime.now());
        rv.setCreatedBy(operatorId);
        rv.setCreateTime(LocalDateTime.now());
        rv.setTenantId(0L);
        fillTotals(rv, rev);
        voucherMapper.insert(rv);
        insertItems(rv.getId(), rev);

        FinVoucher upd = new FinVoucher();
        upd.setId(id);
        upd.setStatus(ST_REVERSED);
        voucherMapper.updateById(upd);
        return rv.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FinVoucher v = mustGet(id);
        if (v.getStatus() != ST_DRAFT) {
            throw new BizException(409, "只有草稿凭证可以删除（记账后请用红冲）");
        }
        itemMapper.delete(new LambdaQueryWrapper<FinVoucherItem>()
                .eq(FinVoucherItem::getVoucherId, id));
        voucherMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long autoGenerate(String bizType, Long bizId, String bizNo, String summary,
                             List<FinVoucherItem> items, Long operatorId) {
        // 幂等：同一业务单据只自动生成一次（红冲/重传除外）
        Long exists = voucherMapper.selectCount(new LambdaQueryWrapper<FinVoucher>()
                .eq(FinVoucher::getBizType, bizType)
                .eq(FinVoucher::getBizId, bizId)
                .ne(FinVoucher::getStatus, ST_REVERSED));
        if (exists != null && exists > 0) {
            throw new BizException(409, "该单据已生成过凭证，请勿重复生成");
        }
        validateLines(items);

        LocalDate today = LocalDate.now();
        String period = periodOf(today);
        if (isClosed(lockPeriod(period))) {
            throw new BizException(409, "会计期间 " + period + " 已结账，不能生成凭证");
        }
        FinVoucher v = new FinVoucher();
        v.setVoucherNo(nextVoucherNo(today));
        v.setPeriod(period);
        v.setVoucherDate(today);
        v.setVoucherType("JZ");
        v.setSource("AUTO");
        v.setBizType(bizType);
        v.setBizId(bizId);
        v.setBizNo(bizNo);
        v.setSummary(StringUtils.hasText(summary) ? summary : items.get(0).getSummary());
        v.setAttachCount(0);
        v.setStatus(ST_DRAFT);
        v.setCreatedBy(operatorId);
        v.setCreateTime(LocalDateTime.now());
        v.setTenantId(0L);
        fillTotals(v, items);
        try {
            voucherMapper.insert(v);
        } catch (org.springframework.dao.DuplicateKeyException dup) {
            // 数据库层兜底：应用层查重与插入之间有缺口，并发时会同时通过查重。
            // uk_fin_voucher_biz(tenant_id, biz_type, biz_id, status) 是最后一道闸。
            throw new BizException(409, "该单据已生成过凭证，请勿重复生成");
        }
        insertItems(v.getId(), items);
        return v.getId();
    }

    private boolean isClosed(FinPeriod row) {
        return row != null && row.getStatus() != null && row.getStatus() == FinPeriod.STATUS_CLOSED;
    }

    @Override
    public boolean periodClosed(String period) {
        if (!StringUtils.hasText(period)) {
            return false;
        }
        // 真实读期间表：只有「已结账(2)」才拦凭证写入。
        // 表里没有该期间的行 = 从未结账 = 开放（向后兼容历史数据）。
        FinPeriod row = periodRow(period);
        return row != null && row.getStatus() != null && row.getStatus() == FinPeriod.STATUS_CLOSED;
    }

    @Override
    public List<Map<String, Object>> periods() {
        // 以期间表为准；最近 12 个月里表里没有的，按「开放」补齐展示，
        // 避免「表没初始化就看不出期间」这种假象。
        Map<String, FinPeriod> stored = new HashMap<>();
        List<FinPeriod> rows = periodMapper.selectList(
                new LambdaQueryWrapper<FinPeriod>().eq(FinPeriod::getTenantId, TENANT_ID));
        if (rows != null) {
            for (FinPeriod p : rows) {
                stored.put(p.getPeriod(), p);
            }
        }
        List<Map<String, Object>> list = new ArrayList<>();
        LocalDate now = LocalDate.now();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM");
        for (int i = 0; i < 12; i++) {
            String key = now.minusMonths(i).format(fmt);
            FinPeriod p = stored.get(key);
            int status = p == null || p.getStatus() == null ? FinPeriod.STATUS_OPEN : p.getStatus();
            Map<String, Object> m = new HashMap<>();
            m.put("period", key);
            m.put("status", status);
            m.put("statusText", status == FinPeriod.STATUS_CLOSED ? "已结账"
                    : status == FinPeriod.STATUS_SETTLED ? "已结转" : "开放");
            m.put("closed", status == FinPeriod.STATUS_CLOSED);
            m.put("closeTime", p == null ? null : p.getCloseTime());
            list.add(m);
        }
        return list;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void closePeriod(String period, Long operatorId) {
        if (!StringUtils.hasText(period)) {
            throw new BizException(400, "期间不能为空");
        }
        lockPeriod(period);           // 与凭证写入互斥
        String prev = previousPeriod(period);
        if (prev != null && !periodClosed(prev)) {
            // 硬约束：上一期间没结账，本期间不许结——否则跨期调整会乱
            throw new BizException(409, "上一期间 " + prev + " 尚未结账，不能跳到 " + period + " 结账");
        }
        Long draft = voucherMapper.selectCount(new LambdaQueryWrapper<FinVoucher>()
                .eq(FinVoucher::getPeriod, period)
                .eq(FinVoucher::getTenantId, TENANT_ID)
                .lt(FinVoucher::getStatus, ST_POSTED));
        if (draft != null && draft > 0) {
            throw new BizException(409, "本期还有 " + draft + " 张未记账凭证（草稿/已审核），请先处理");
        }
        FinPeriod row = periodRow(period);
        if (row == null) {
            row = new FinPeriod();
            row.setPeriod(period);
            row.setTenantId(TENANT_ID);
            row.setStatus(FinPeriod.STATUS_CLOSED);
            row.setCloseBy(operatorId);
            row.setCloseTime(LocalDateTime.now());
            periodMapper.insert(row);
        } else {
            row.setStatus(FinPeriod.STATUS_CLOSED);
            row.setCloseBy(operatorId);
            row.setCloseTime(LocalDateTime.now());
            periodMapper.updateById(row);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reopenPeriod(String period, Long operatorId) {
        if (!StringUtils.hasText(period)) {
            throw new BizException(400, "期间不能为空");
        }
        lockPeriod(period);
        String next = nextPeriod(period);
        if (next != null && periodClosed(next)) {
            // 反结账也要守规矩：下一期已结账时不许动本期
            throw new BizException(409, "下一期间 " + next + " 已结账，请先对 " + next + " 反结账");
        }
        FinPeriod row = periodRow(period);
        if (row == null) {
            row = new FinPeriod();
            row.setPeriod(period);
            row.setTenantId(TENANT_ID);
            row.setStatus(FinPeriod.STATUS_OPEN);
            periodMapper.insert(row);
        } else {
            row.setStatus(FinPeriod.STATUS_OPEN);
            row.setCloseBy(operatorId);
            row.setCloseTime(LocalDateTime.now());
            periodMapper.updateById(row);
        }
    }

    /**
     * 锁定期间行（SELECT ... FOR UPDATE），并在行不存在时先建一行。
     *
     * <p>为什么必须有：凭证写入只读期间状态、结账只查未记账数后改状态，
     * 两条路径没有共同的行锁 —— 并发时「新增凭证」与「结账」都能通过各自检查，
     * 结果结账后的期间里凭空多出一张草稿凭证。所有凭证写路径和结账/反结账
     * 都先锁同一行，才能做到互斥。</p>
     */
    private FinPeriod lockPeriod(String period) {
        FinPeriod row = periodRow(period);
        if (row == null) {
            try {
                FinPeriod p = new FinPeriod();
                p.setPeriod(period);
                p.setTenantId(TENANT_ID);
                p.setStatus(FinPeriod.STATUS_OPEN);
                periodMapper.insert(p);
            } catch (org.springframework.dao.DuplicateKeyException ignore) {
                // 并发下另一个事务先建了，下面直接 select 即可
            }
            row = periodRow(period);
        }
        return periodMapper.selectOne(new LambdaQueryWrapper<FinPeriod>()
                .eq(FinPeriod::getTenantId, TENANT_ID)
                .eq(FinPeriod::getPeriod, period)
                .last("FOR UPDATE"));
    }

    /** 取期间行（不存在返回 null） */
    private FinPeriod periodRow(String period) {
        return periodMapper.selectOne(new LambdaQueryWrapper<FinPeriod>()
                .eq(FinPeriod::getTenantId, TENANT_ID)
                .eq(FinPeriod::getPeriod, period)
                .last("limit 1"));
    }

    private String previousPeriod(String period) {
        try {
            return java.time.YearMonth.parse(period).minusMonths(1).toString();
        } catch (Exception e) {
            return null;
        }
    }

    private String nextPeriod(String period) {
        try {
            return java.time.YearMonth.parse(period).plusMonths(1).toString();
        } catch (Exception e) {
            return null;
        }
    }

    // ---------- 内部 ----------

    private void validateLines(List<FinVoucherItem> lines) {
        if (lines == null || lines.size() < 2) {
            throw new BizException(400, "凭证至少需要一借一贷两条分录");
        }
        BigDecimal debit = BigDecimal.ZERO;
        BigDecimal credit = BigDecimal.ZERO;
        for (FinVoucherItem it : lines) {
            if (!StringUtils.hasText(it.getSubjectCode())) {
                throw new BizException(400, "分录缺少科目");
            }
            if (it.getAmount() == null || it.getAmount().signum() <= 0) {
                throw new BizException(400, "分录金额必须大于 0");
            }
            if (!"D".equals(it.getDirection()) && !"C".equals(it.getDirection())) {
                throw new BizException(400, "分录方向只能是 D（借）或 C（贷）");
            }
            // 科目必须是末级
            FinAccount acc = accountMapper.selectOne(new LambdaQueryWrapper<FinAccount>()
                    .eq(FinAccount::getAccountCode, it.getSubjectCode()));
            if (acc == null) {
                throw new BizException(400, "科目不存在：" + it.getSubjectCode());
            }
            if (!Integer.valueOf(1).equals(acc.getIsDetail())) {
                throw new BizException(400, "科目 " + it.getSubjectCode() + " 是汇总科目，不能记账");
            }
            it.setSubjectName(acc.getAccountName());
            if ("D".equals(it.getDirection())) {
                debit = debit.add(it.getAmount());
            } else {
                credit = credit.add(it.getAmount());
            }
        }
        if (debit.compareTo(credit) != 0) {
            throw new BizException(400, "借贷不平衡：借 " + debit + "，贷 " + credit);
        }
    }

    private void fillTotals(FinVoucher v, List<FinVoucherItem> lines) {
        BigDecimal d = BigDecimal.ZERO;
        BigDecimal c = BigDecimal.ZERO;
        for (FinVoucherItem it : lines) {
            if ("D".equals(it.getDirection())) {
                d = d.add(it.getAmount());
            } else {
                c = c.add(it.getAmount());
            }
        }
        v.setTotalDebit(d);
        v.setTotalCredit(c);
    }

    private void insertItems(Long voucherId, List<FinVoucherItem> lines) {
        int no = 1;
        for (FinVoucherItem it : lines) {
            FinVoucherItem row = new FinVoucherItem();
            row.setVoucherId(voucherId);
            row.setLineNo(no++);
            row.setSummary(it.getSummary());
            row.setSubjectCode(it.getSubjectCode());
            row.setSubjectName(it.getSubjectName());
            row.setDirection(it.getDirection());
            row.setAmount(it.getAmount());
            row.setAuxDeptId(it.getAuxDeptId());
            row.setAuxCustomerId(it.getAuxCustomerId());
            row.setAuxSupplierId(it.getAuxSupplierId());
            itemMapper.insert(row);
        }
    }

    private FinVoucher mustGet(Long id) {
        FinVoucher v = voucherMapper.selectById(id);
        if (v == null) {
            throw new BizException(404, "凭证不存在");
        }
        return v;
    }

    private String periodOf(LocalDate d) {
        return d.format(DateTimeFormatter.ofPattern("yyyy-MM"));
    }

    private String nextVoucherNo(LocalDate date) {
        String prefix = "记-" + date.format(DateTimeFormatter.ofPattern("yyyy-MM")) + "-";
        Long n = voucherMapper.selectCount(new LambdaQueryWrapper<FinVoucher>()
                .likeRight(FinVoucher::getVoucherNo, prefix));
        return prefix + String.format("%04d", (n == null ? 0 : n) + 1);
    }
}
