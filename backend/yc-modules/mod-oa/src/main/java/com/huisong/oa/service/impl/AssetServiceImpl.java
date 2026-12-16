package com.huisong.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.oa.entity.OaAsset;
import com.huisong.oa.entity.OaAssetChange;
import com.huisong.oa.mapper.OaAssetChangeMapper;
import com.huisong.oa.mapper.OaAssetMapper;
import com.huisong.oa.service.AssetService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 固定资产实现。
 *
 * <p>折旧采用直线法：月折旧 =（原值 − 原值×残值率）/ 折旧月数；
 * 累计折旧 = 月折旧 × 已计提月数（不超过折旧月数）；净值 = 原值 − 累计折旧。</p>
 *
 * @author 技术线
 * @since 2026-12-12
 */
@Service
public class AssetServiceImpl implements AssetService {

    private static final int ST_IN_STORE = 0;
    private static final int ST_IN_USE = 1;
    private static final int ST_REPAIRING = 2;
    private static final int ST_SCRAPPED = 3;

    private final OaAssetMapper assetMapper;
    private final OaAssetChangeMapper changeMapper;

    public AssetServiceImpl(OaAssetMapper assetMapper, OaAssetChangeMapper changeMapper) {
        this.assetMapper = assetMapper;
        this.changeMapper = changeMapper;
    }

    @Override
    public PageResult<OaAsset> page(String keyword, String category, Integer status, Long deptId,
                                    int pageNum, int pageSize) {
        LambdaQueryWrapper<OaAsset> w = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            w.and(x -> x.like(OaAsset::getAssetName, keyword).or().like(OaAsset::getAssetNo, keyword));
        }
        if (StringUtils.hasText(category)) {
            w.eq(OaAsset::getCategory, category);
        }
        if (status != null) {
            w.eq(OaAsset::getStatus, status);
        }
        if (deptId != null) {
            w.eq(OaAsset::getDeptId, deptId);
        }
        w.orderByDesc(OaAsset::getCreateTime);
        Page<OaAsset> p = assetMapper.selectPage(new Page<>(pageNum, pageSize), w);
        for (OaAsset a : p.getRecords()) {
            calcDepreciation(a);
        }
        return PageResult.of(p.getTotal(), pageNum, pageSize, p.getRecords());
    }

    @Override
    public OaAsset detail(Long id) {
        OaAsset a = mustGet(id);
        calcDepreciation(a);
        return a;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(OaAsset asset, Long operatorId) {
        if (!StringUtils.hasText(asset.getAssetName())) {
            throw new BizException(400, "资产名称不能为空");
        }
        if (asset.getId() == null) {
            asset.setAssetNo(nextNo());
            asset.setStatus(ST_IN_STORE);
            if (asset.getOriginalValue() == null) {
                asset.setOriginalValue(BigDecimal.ZERO);
            }
            if (asset.getResidualRate() == null) {
                asset.setResidualRate(new BigDecimal("5.00"));
            }
            if (asset.getUsefulMonths() == null || asset.getUsefulMonths() <= 0) {
                asset.setUsefulMonths(60);
            }
            asset.setCategory(StringUtils.hasText(asset.getCategory()) ? asset.getCategory() : "EQ");
            asset.setCreateBy(operatorId);
            asset.setCreateTime(LocalDateTime.now());
            asset.setUpdateTime(LocalDateTime.now());
            asset.setTenantId(0L);
            asset.setDelFlag(0);
            assetMapper.insert(asset);
            return asset.getId();
        }
        mustGet(asset.getId());
        OaAsset upd = new OaAsset();
        upd.setId(asset.getId());
        upd.setAssetName(asset.getAssetName());
        upd.setCategory(asset.getCategory());
        upd.setSpec(asset.getSpec());
        upd.setPurchaseDate(asset.getPurchaseDate());
        upd.setOriginalValue(asset.getOriginalValue());
        upd.setResidualRate(asset.getResidualRate());
        upd.setUsefulMonths(asset.getUsefulMonths());
        upd.setLocation(asset.getLocation());
        upd.setRemark(asset.getRemark());
        upd.setUpdateTime(LocalDateTime.now());
        assetMapper.updateById(upd);
        return asset.getId();
    }

    @Override
    public void remove(Long id) {
        OaAsset a = mustGet(id);
        if (Integer.valueOf(ST_IN_USE).equals(a.getStatus())) {
            throw new BizException(409, "在用资产不能删除，请先归还");
        }
        assetMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void receive(Long id, Long deptId, Long userId, String remark, Long operatorId) {
        OaAsset a = mustGet(id);
        if (!Integer.valueOf(ST_IN_STORE).equals(a.getStatus())) {
            throw new BizException(409, "只有在库资产可以领用");
        }
        OaAsset upd = new OaAsset();
        upd.setId(id);
        upd.setStatus(ST_IN_USE);
        upd.setDeptId(deptId);
        upd.setKeeperId(userId);
        upd.setUpdateTime(LocalDateTime.now());
        assetMapper.updateById(upd);
        writeChange(id, "RECEIVE", a.getDeptId(), deptId, a.getKeeperId(), userId, null, remark, operatorId);
    }

    @Override
    public void returnBack(Long id, Long operatorId) {
        OaAsset a = mustGet(id);
        if (!Integer.valueOf(ST_IN_USE).equals(a.getStatus())) {
            throw new BizException(409, "只有在用资产可以归还");
        }
        OaAsset upd = new OaAsset();
        upd.setId(id);
        upd.setStatus(ST_IN_STORE);
        upd.setKeeperId(null);
        upd.setUpdateTime(LocalDateTime.now());
        assetMapper.updateById(upd);
        writeChange(id, "RETURN", a.getDeptId(), null, a.getKeeperId(), null, null, "归还入库", operatorId);
    }

    @Override
    public void transfer(Long id, Long toDeptId, Long toUserId, String remark, Long operatorId) {
        OaAsset a = mustGet(id);
        if (Integer.valueOf(ST_SCRAPPED).equals(a.getStatus())) {
            throw new BizException(409, "已报废资产不能调拨");
        }
        OaAsset upd = new OaAsset();
        upd.setId(id);
        upd.setDeptId(toDeptId);
        upd.setKeeperId(toUserId);
        upd.setStatus(toUserId == null ? ST_IN_STORE : ST_IN_USE);
        upd.setUpdateTime(LocalDateTime.now());
        assetMapper.updateById(upd);
        writeChange(id, "TRANSFER", a.getDeptId(), toDeptId, a.getKeeperId(), toUserId, null, remark, operatorId);
    }

    @Override
    public void repair(Long id, boolean start, BigDecimal amount, String remark, Long operatorId) {
        OaAsset a = mustGet(id);
        if (Integer.valueOf(ST_SCRAPPED).equals(a.getStatus())) {
            throw new BizException(409, "已报废资产不能维修");
        }
        if (start && Integer.valueOf(ST_REPAIRING).equals(a.getStatus())) {
            throw new BizException(409, "该资产已在维修中");
        }
        OaAsset upd = new OaAsset();
        upd.setId(id);
        upd.setStatus(start ? ST_REPAIRING : ST_IN_USE);
        upd.setUpdateTime(LocalDateTime.now());
        assetMapper.updateById(upd);
        writeChange(id, "REPAIR", a.getDeptId(), a.getDeptId(), a.getKeeperId(), a.getKeeperId(),
                amount, (start ? "送修：" : "修好：") + (remark == null ? "" : remark), operatorId);
    }

    @Override
    public void scrap(Long id, BigDecimal residualValue, String remark, Long operatorId) {
        OaAsset a = mustGet(id);
        if (Integer.valueOf(ST_SCRAPPED).equals(a.getStatus())) {
            throw new BizException(409, "该资产已报废");
        }
        OaAsset upd = new OaAsset();
        upd.setId(id);
        upd.setStatus(ST_SCRAPPED);
        upd.setUpdateTime(LocalDateTime.now());
        assetMapper.updateById(upd);
        writeChange(id, "SCRAP", a.getDeptId(), null, a.getKeeperId(), null, residualValue, remark, operatorId);
    }

    @Override
    public List<OaAssetChange> changes(Long assetId) {
        return changeMapper.selectList(new LambdaQueryWrapper<OaAssetChange>()
                .eq(OaAssetChange::getAssetId, assetId)
                .orderByDesc(OaAssetChange::getChangeDate));
    }

    @Override
    public Map<String, Object> overview() {
        List<OaAsset> all = assetMapper.selectList(new LambdaQueryWrapper<>());
        BigDecimal totalValue = BigDecimal.ZERO;
        BigDecimal netValue = BigDecimal.ZERO;
        int inStore = 0, inUse = 0, repairing = 0, scrapped = 0;
        for (OaAsset a : all) {
            calcDepreciation(a);
            totalValue = totalValue.add(a.getOriginalValue() == null ? BigDecimal.ZERO : a.getOriginalValue());
            netValue = netValue.add(a.getNetValue() == null ? BigDecimal.ZERO : a.getNetValue());
            switch (a.getStatus() == null ? 0 : a.getStatus()) {
                case ST_IN_STORE: inStore++; break;
                case ST_IN_USE: inUse++; break;
                case ST_REPAIRING: repairing++; break;
                case ST_SCRAPPED: scrapped++; break;
                default: break;
            }
        }
        Map<String, Object> m = new HashMap<>();
        m.put("count", all.size());
        m.put("totalValue", totalValue.setScale(2, RoundingMode.HALF_UP));
        m.put("netValue", netValue.setScale(2, RoundingMode.HALF_UP));
        m.put("inStore", inStore);
        m.put("inUse", inUse);
        m.put("repairing", repairing);
        m.put("scrapped", scrapped);
        return m;
    }

    // ---------- 内部 ----------

    /** 直线法折旧 */
    private void calcDepreciation(OaAsset a) {
        BigDecimal original = a.getOriginalValue() == null ? BigDecimal.ZERO : a.getOriginalValue();
        BigDecimal rate = a.getResidualRate() == null ? BigDecimal.ZERO : a.getResidualRate();
        int months = a.getUsefulMonths() == null || a.getUsefulMonths() <= 0 ? 60 : a.getUsefulMonths();
        BigDecimal residual = original.multiply(rate).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        BigDecimal depreciable = original.subtract(residual);
        BigDecimal perMonth = depreciable.divide(new BigDecimal(months), 2, RoundingMode.HALF_UP);

        long usedMonths = 0;
        if (a.getPurchaseDate() != null) {
            usedMonths = ChronoUnit.MONTHS.between(a.getPurchaseDate(), LocalDate.now());
            usedMonths = Math.max(0, Math.min(usedMonths, months));
        }
        BigDecimal acc = perMonth.multiply(new BigDecimal(usedMonths));
        if (acc.compareTo(depreciable) > 0) {
            acc = depreciable;
        }
        a.setMonthDepreciation(perMonth);
        a.setAccumulatedDepreciation(acc.setScale(2, RoundingMode.HALF_UP));
        a.setNetValue(original.subtract(acc).setScale(2, RoundingMode.HALF_UP));
    }

    private void writeChange(Long assetId, String action, Long fromDept, Long toDept,
                             Long fromUser, Long toUser, BigDecimal amount, String remark, Long operatorId) {
        OaAssetChange c = new OaAssetChange();
        c.setAssetId(assetId);
        c.setAction(action);
        c.setFromDeptId(fromDept);
        c.setToDeptId(toDept);
        c.setFromUserId(fromUser);
        c.setToUserId(toUser);
        c.setChangeDate(LocalDate.now());
        c.setAmount(amount);
        c.setRemark(remark);
        c.setOperatorId(operatorId);
        c.setCreateTime(LocalDateTime.now());
        changeMapper.insert(c);
    }

    private OaAsset mustGet(Long id) {
        OaAsset a = assetMapper.selectById(id);
        if (a == null) {
            throw new BizException(404, "资产不存在");
        }
        return a;
    }

    private String nextNo() {
        String prefix = "ZC" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        Long n = assetMapper.selectCount(new LambdaQueryWrapper<OaAsset>()
                .likeRight(OaAsset::getAssetNo, prefix));
        return prefix + String.format("%04d", (n == null ? 0 : n) + 1);
    }
}
