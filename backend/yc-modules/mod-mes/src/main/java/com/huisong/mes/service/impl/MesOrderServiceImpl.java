package com.huisong.mes.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.exception.BizException;
import com.huisong.common.core.PageResult;
import com.huisong.mes.dto.MesOrderQuery;
import com.huisong.mes.entity.MesWorkorder;
import com.huisong.mes.mapper.MesWorkorderMapper;
import com.huisong.mes.service.MesOrderService;
import com.huisong.erp.service.ErpStockService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 生产工单业务实现。
 *
 * <p>V1.2 起开放写入口与报工。规则：
 * <ul>
 *   <li>工单号唯一；未传则生成 WO+yyyyMMdd+3 位序号；</li>
 *   <li>报工累加完成数/不良数，累计完成不得超过计划量（防手滑多报）；</li>
 *   <li>已报工的工单禁止删除，只能关闭；</li>
 *   <li>状态：0 待生产 / 1 生产中 / 2 已完工 / 3 已关闭。</li>
 * </ul>
 * </p>
 *
 * @author 阿强
 * @since 2026-10-07
 */
@Service
public class MesOrderServiceImpl implements MesOrderService {

    private static final int STATUS_PENDING = 0;
    private static final int STATUS_DONE = 2;
    private static final int STATUS_CLOSED = 3;

    private final MesWorkorderMapper workorderMapper;
    private final ErpStockService stockService;

    public MesOrderServiceImpl(MesWorkorderMapper workorderMapper, ErpStockService stockService) {
        this.workorderMapper = workorderMapper;
        this.stockService = stockService;
    }

    @Override
    public PageResult<MesWorkorder> page(MesOrderQuery query) {
        LambdaQueryWrapper<MesWorkorder> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.like(MesWorkorder::getWoNo, query.getKeyword());
        }
        if (query.getStatus() != null) {
            wrapper.eq(MesWorkorder::getStatus, query.getStatus());
        }
        if (StringUtils.hasText(query.getWorkshop())) {
            wrapper.eq(MesWorkorder::getWorkshop, query.getWorkshop());
        }
        wrapper.orderByDesc(MesWorkorder::getCreateTime);
        Page<MesWorkorder> page = workorderMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        return PageResult.of(page.getTotal(), query.getPageNum(), query.getPageSize(), page.getRecords());
    }

    @Override
    public Long create(MesWorkorder order) {
        if (order.getMaterialId() == null) {
            throw new BizException(400, "请选择物料");
        }
        if (order.getPlanQty() == null || order.getPlanQty().signum() <= 0) {
            throw new BizException(400, "计划数量必须大于 0");
        }
        if (order.getPlanStart() != null && order.getPlanEnd() != null
                && order.getPlanEnd().isBefore(order.getPlanStart())) {
            throw new BizException(400, "计划完工时间不能早于计划开工时间");
        }
        String woNo = StringUtils.hasText(order.getWoNo()) ? order.getWoNo() : nextWoNo();
        assertNoDuplicate(woNo, null);
        order.setWoNo(woNo);
        if (order.getStatus() == null) {
            order.setStatus(STATUS_PENDING);
        }
        if (order.getDoneQty() == null) {
            order.setDoneQty(BigDecimal.ZERO);
        }
        if (order.getNgQty() == null) {
            order.setNgQty(BigDecimal.ZERO);
        }
        order.setCreateTime(LocalDateTime.now());
        workorderMapper.insert(order);
        return order.getId();
    }

    @Override
    public void update(Long id, MesWorkorder order) {
        MesWorkorder exist = workorderMapper.selectById(id);
        if (exist == null) {
            throw new BizException(404, "工单不存在");
        }
        if (exist.getStatus() != null && exist.getStatus() == STATUS_CLOSED) {
            throw new BizException(409, "工单已关闭，不能修改");
        }
        if (StringUtils.hasText(order.getWoNo()) && !order.getWoNo().equals(exist.getWoNo())) {
            assertNoDuplicate(order.getWoNo(), id);
        }
        if (order.getPlanQty() != null && order.getPlanQty().signum() <= 0) {
            throw new BizException(400, "计划数量必须大于 0");
        }
        // 完成数只走报工接口，编辑不允许直接改，避免绕过累计校验
        order.setDoneQty(null);
        order.setNgQty(null);
        order.setId(id);
        order.setCreateTime(exist.getCreateTime());
        workorderMapper.updateById(order);
    }

    @Override
    public void report(Long id, BigDecimal doneQty, BigDecimal ngQty) {
        MesWorkorder exist = workorderMapper.selectById(id);
        if (exist == null) {
            throw new BizException(404, "工单不存在");
        }
        if (exist.getStatus() != null && exist.getStatus() == STATUS_CLOSED) {
            throw new BizException(409, "工单已关闭，不能报工");
        }
        BigDecimal addDone = doneQty == null ? BigDecimal.ZERO : doneQty;
        BigDecimal addNg = ngQty == null ? BigDecimal.ZERO : ngQty;
        if (addDone.signum() < 0 || addNg.signum() < 0) {
            throw new BizException(400, "报工数量不能为负数");
        }
        if (addDone.signum() == 0 && addNg.signum() == 0) {
            throw new BizException(400, "报工数量不能全为 0");
        }
        BigDecimal plan = nz(exist.getPlanQty());
        // 原子累加：校验「不超过计划量」与累加放在同一条 UPDATE 里。
        // 原来是读-改-写，两个并发报工读到同一旧值，后写覆盖前写，完成数少记。
        int touched = workorderMapper.addReport(id, addDone, addNg);
        if (touched == 0) {
            MesWorkorder fresh = workorderMapper.selectById(id);
            BigDecimal nowDone = fresh == null ? BigDecimal.ZERO : nz(fresh.getDoneQty());
            throw new BizException(409, "累计完成（" + nowDone.add(addDone).stripTrailingZeros().toPlainString()
                    + "）超过计划量（" + plan.stripTrailingZeros().toPlainString() + "），请核对");
        }
    }

    @Override
    public void remove(Long id) {
        MesWorkorder exist = workorderMapper.selectById(id);
        if (exist == null) {
            throw new BizException(404, "工单不存在");
        }
        if (nz(exist.getDoneQty()).signum() > 0) {
            throw new BizException(409, "工单已有报工记录，不能删除（请改为关闭）");
        }
        workorderMapper.deleteById(id);
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public BigDecimal stockIn(Long id, Long warehouseId, String batchNo, Long operatorId) {
        // 行锁：并发两次入库请求必须串行，第二个请求等第一个提交后再读 stock_in_qty，
        // 否则两个请求都读到同一 remain，库存在两边各加一次（翻倍）。
        MesWorkorder wo = workorderMapper.selectOne(new LambdaQueryWrapper<MesWorkorder>()
                .eq(MesWorkorder::getId, id)
                .last("FOR UPDATE"));
        if (wo == null) {
            throw new BizException(404, "工单不存在");
        }
        if (wo.getStatus() == null || wo.getStatus() != STATUS_DONE) {
            throw new BizException(409, "只有已完工的工单可以入库");
        }
        if (warehouseId == null) {
            throw new BizException(400, "请选择入库仓库");
        }
        BigDecimal done = nz(wo.getDoneQty());
        BigDecimal already = nz(wo.getStockInQty());
        BigDecimal remain = done.subtract(already);
        if (remain.signum() <= 0) {
            throw new BizException(409, "该工单已全部入库（完工 " + done.stripTrailingZeros().toPlainString() + "）");
        }
        // 先记账再入库：入库失败会整体回滚，不会出现「记了账没进库」
        stockService.inboundForBiz(wo.getMaterialId(), warehouseId, remain, batchNo,
                "WORKORDER", id, operatorId);

        MesWorkorder upd = new MesWorkorder();
        upd.setId(id);
        upd.setStockInQty(already.add(remain));
        workorderMapper.updateById(upd);
        return remain;
    }

    private BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private String nextWoNo() {
        String day = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String prefix = "WO" + day;
        Long count = workorderMapper.selectCount(new LambdaQueryWrapper<MesWorkorder>()
                .likeRight(MesWorkorder::getWoNo, prefix));
        return prefix + String.format("%03d", (count == null ? 0 : count) + 1);
    }

    private void assertNoDuplicate(String woNo, Long excludeId) {
        LambdaQueryWrapper<MesWorkorder> w = new LambdaQueryWrapper<MesWorkorder>()
                .eq(MesWorkorder::getWoNo, woNo);
        if (excludeId != null) {
            w.ne(MesWorkorder::getId, excludeId);
        }
        Long count = workorderMapper.selectCount(w);
        if (count != null && count > 0) {
            throw new BizException(409, "工单号已存在：" + woNo);
        }
    }
}
