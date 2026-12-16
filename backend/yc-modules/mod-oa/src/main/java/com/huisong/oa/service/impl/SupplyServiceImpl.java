package com.huisong.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.oa.entity.OaSupply;
import com.huisong.oa.entity.OaSupplyRecord;
import com.huisong.oa.mapper.OaSupplyMapper;
import com.huisong.oa.mapper.OaSupplyRecordMapper;
import com.huisong.oa.service.SupplyService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 办公用品实现。
 *
 * <p>领用校验库存；低于安全库存标记，并在概览里单列。</p>
 *
 * @author 技术线
 * @since 2026-12-12
 */
@Service
public class SupplyServiceImpl implements SupplyService {

    private final OaSupplyMapper supplyMapper;
    private final OaSupplyRecordMapper recordMapper;

    public SupplyServiceImpl(OaSupplyMapper supplyMapper, OaSupplyRecordMapper recordMapper) {
        this.supplyMapper = supplyMapper;
        this.recordMapper = recordMapper;
    }

    @Override
    public PageResult<OaSupply> page(String keyword, String category, Boolean lowStockOnly,
                                     int pageNum, int pageSize) {
        LambdaQueryWrapper<OaSupply> w = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            w.and(x -> x.like(OaSupply::getSupplyName, keyword).or().like(OaSupply::getSupplyNo, keyword));
        }
        if (StringUtils.hasText(category)) {
            w.eq(OaSupply::getCategory, category);
        }
        if (Boolean.TRUE.equals(lowStockOnly)) {
            w.apply("qty <= safe_qty");
        }
        w.orderByAsc(OaSupply::getSupplyNo);
        Page<OaSupply> p = supplyMapper.selectPage(new Page<>(pageNum, pageSize), w);
        for (OaSupply s : p.getRecords()) {
            s.setLowStock(s.getQty() != null && s.getSafeQty() != null
                    && s.getQty().compareTo(s.getSafeQty()) <= 0);
        }
        return PageResult.of(p.getTotal(), pageNum, pageSize, p.getRecords());
    }

    @Override
    public Long save(OaSupply supply) {
        if (!StringUtils.hasText(supply.getSupplyName())) {
            throw new BizException(400, "用品名称不能为空");
        }
        if (supply.getId() == null) {
            supply.setSupplyNo(nextNo());
            supply.setCategory(StringUtils.hasText(supply.getCategory()) ? supply.getCategory() : "OFFICE");
            supply.setUnit(StringUtils.hasText(supply.getUnit()) ? supply.getUnit() : "个");
            if (supply.getQty() == null) {
                supply.setQty(BigDecimal.ZERO);
            }
            if (supply.getSafeQty() == null) {
                supply.setSafeQty(BigDecimal.ZERO);
            }
            if (supply.getPrice() == null) {
                supply.setPrice(BigDecimal.ZERO);
            }
            supply.setStatus(1);
            supply.setTenantId(0L);
            supply.setCreateTime(LocalDateTime.now());
            supply.setUpdateTime(LocalDateTime.now());
            supply.setDelFlag(0);
            supplyMapper.insert(supply);
            return supply.getId();
        }
        supplyMapper.updateById(supply);
        return supply.getId();
    }

    @Override
    public void remove(Long id) {
        mustGet(id);
        supplyMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void stockIn(Long id, BigDecimal qty, String remark, Long operatorId) {
        OaSupply s = mustGet(id);
        if (qty == null || qty.signum() <= 0) {
            throw new BizException(400, "入库数量必须大于 0");
        }
        BigDecimal before = s.getQty() == null ? BigDecimal.ZERO : s.getQty();
        BigDecimal after = before.add(qty);
        OaSupply upd = new OaSupply();
        upd.setId(id);
        upd.setQty(after);
        upd.setUpdateTime(LocalDateTime.now());
        supplyMapper.updateById(upd);
        writeRecord(id, "IN", qty, before, after, null, null, remark, operatorId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void stockOut(Long id, BigDecimal qty, Long userId, Long deptId, String remark, Long operatorId) {
        OaSupply s = mustGet(id);
        if (qty == null || qty.signum() <= 0) {
            throw new BizException(400, "领用数量必须大于 0");
        }
        BigDecimal before = s.getQty() == null ? BigDecimal.ZERO : s.getQty();
        if (before.compareTo(qty) < 0) {
            throw new BizException(409, "库存不足：当前 " + before.stripTrailingZeros().toPlainString()
                    + " " + s.getUnit() + "，本次领用 " + qty.stripTrailingZeros().toPlainString());
        }
        BigDecimal after = before.subtract(qty);
        OaSupply upd = new OaSupply();
        upd.setId(id);
        upd.setQty(after);
        upd.setUpdateTime(LocalDateTime.now());
        supplyMapper.updateById(upd);
        writeRecord(id, "OUT", qty, before, after, userId, deptId, remark, operatorId);
    }

    @Override
    public List<OaSupplyRecord> records(Long supplyId, Integer limit) {
        LambdaQueryWrapper<OaSupplyRecord> w = new LambdaQueryWrapper<>();
        if (supplyId != null) {
            w.eq(OaSupplyRecord::getSupplyId, supplyId);
        }
        w.orderByDesc(OaSupplyRecord::getId)
                .last("LIMIT " + Math.max(1, Math.min(limit == null ? 50 : limit, 200)));
        List<OaSupplyRecord> list = recordMapper.selectList(w);
        if (!list.isEmpty() && supplyId == null) {
            Map<Long, String> names = new HashMap<>();
            for (OaSupply s : supplyMapper.selectList(null)) {
                names.put(s.getId(), s.getSupplyName());
            }
            for (OaSupplyRecord r : list) {
                r.setSupplyName(names.get(r.getSupplyId()));
            }
        }
        return list;
    }

    @Override
    public List<OaSupply> lowStock() {
        List<OaSupply> list = supplyMapper.selectList(new LambdaQueryWrapper<OaSupply>()
                .apply("qty <= safe_qty")
                .orderByAsc(OaSupply::getQty));
        for (OaSupply s : list) {
            s.setLowStock(true);
        }
        return list;
    }

    @Override
    public Map<String, Object> overview() {
        List<OaSupply> all = supplyMapper.selectList(null);
        BigDecimal totalValue = BigDecimal.ZERO;
        int low = 0;
        for (OaSupply s : all) {
            BigDecimal q = s.getQty() == null ? BigDecimal.ZERO : s.getQty();
            BigDecimal p = s.getPrice() == null ? BigDecimal.ZERO : s.getPrice();
            totalValue = totalValue.add(q.multiply(p));
            if (s.getSafeQty() != null && q.compareTo(s.getSafeQty()) <= 0) {
                low++;
            }
        }
        Map<String, Object> m = new HashMap<>();
        m.put("count", all.size());
        m.put("lowStock", low);
        m.put("totalValue", totalValue);
        return m;
    }

    // ---------- 内部 ----------

    private void writeRecord(Long supplyId, String action, BigDecimal qty, BigDecimal before,
                             BigDecimal after, Long userId, Long deptId, String remark, Long operatorId) {
        OaSupplyRecord r = new OaSupplyRecord();
        r.setSupplyId(supplyId);
        r.setAction(action);
        r.setQty(qty);
        r.setBeforeQty(before);
        r.setAfterQty(after);
        r.setUserId(userId);
        r.setDeptId(deptId);
        r.setRecordDate(LocalDate.now());
        r.setRemark(remark);
        r.setOperatorId(operatorId);
        r.setCreateTime(LocalDateTime.now());
        recordMapper.insert(r);
    }

    private OaSupply mustGet(Long id) {
        OaSupply s = supplyMapper.selectById(id);
        if (s == null) {
            throw new BizException(404, "用品不存在");
        }
        return s;
    }

    private String nextNo() {
        Long n = supplyMapper.selectCount(null);
        return "YP" + String.format("%04d", (n == null ? 0 : n) + 1);
    }
}
