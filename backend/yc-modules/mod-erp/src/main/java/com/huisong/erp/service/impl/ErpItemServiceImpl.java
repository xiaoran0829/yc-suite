package com.huisong.erp.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.exception.BizException;
import com.huisong.common.core.PageResult;
import com.huisong.erp.dto.ErpItemQuery;
import com.huisong.erp.entity.ErpMaterial;
import com.huisong.erp.mapper.ErpMaterialMapper;
import com.huisong.erp.service.ErpItemService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 物料（基础资料）业务实现。
 *
 * <p>V1.2 起开放写入口。规则：
 * <ul>
 *   <li>物料编码唯一（含已删除的也算占用，避免历史单据指向歧义）；</li>
 *   <li>安全库存、单价允许为空，但传了负数直接拒绝；</li>
 *   <li>删除是逻辑删除，历史单据不受影响。</li>
 * </ul>
 * </p>
 *
 * @author 阿强
 * @since 2026-10-07
 */
@Service
public class ErpItemServiceImpl implements ErpItemService {

    private final ErpMaterialMapper materialMapper;

    public ErpItemServiceImpl(ErpMaterialMapper materialMapper) {
        this.materialMapper = materialMapper;
    }

    @Override
    public PageResult<ErpMaterial> page(ErpItemQuery query) {
        LambdaQueryWrapper<ErpMaterial> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.and(w -> w.like(ErpMaterial::getMaterialName, query.getKeyword())
                    .or().like(ErpMaterial::getMaterialNo, query.getKeyword()));
        }
        if (query.getCategoryId() != null) {
            wrapper.eq(ErpMaterial::getCategoryId, query.getCategoryId());
        }
        if (query.getStatus() != null) {
            wrapper.eq(ErpMaterial::getStatus, query.getStatus());
        }
        wrapper.orderByDesc(ErpMaterial::getCreateTime);
        Page<ErpMaterial> page = materialMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        return PageResult.of(page.getTotal(), query.getPageNum(), query.getPageSize(), page.getRecords());
    }

    @Override
    public Long create(ErpMaterial material) {
        validate(material);
        assertNoDuplicate(material.getMaterialNo(), null);
        if (material.getStatus() == null) {
            material.setStatus(1);
        }
        material.setCreateTime(LocalDateTime.now());
        materialMapper.insert(material);
        return material.getId();
    }

    @Override
    public void update(Long id, ErpMaterial material) {
        ErpMaterial exist = materialMapper.selectById(id);
        if (exist == null) {
            throw new BizException(404, "物料不存在");
        }
        validate(material);
        assertNoDuplicate(material.getMaterialNo(), id);
        material.setId(id);
        material.setCreateTime(exist.getCreateTime());
        materialMapper.updateById(material);
    }

    @Override
    public void remove(Long id) {
        if (materialMapper.selectById(id) == null) {
            throw new BizException(404, "物料不存在");
        }
        materialMapper.deleteById(id);
    }

    private void validate(ErpMaterial m) {
        if (!StringUtils.hasText(m.getMaterialNo())) {
            throw new BizException(400, "物料编码不能为空");
        }
        if (!StringUtils.hasText(m.getMaterialName())) {
            throw new BizException(400, "物料名称不能为空");
        }
        if (m.getMaterialNo().length() > 64) {
            throw new BizException(400, "物料编码不能超过 64 个字符");
        }
        if (negative(m.getSafeStock()) || negative(m.getPrice())) {
            throw new BizException(400, "安全库存与单价不能为负数");
        }
    }

    private boolean negative(BigDecimal v) {
        return v != null && v.signum() < 0;
    }

    private void assertNoDuplicate(String materialNo, Long excludeId) {
        LambdaQueryWrapper<ErpMaterial> w = new LambdaQueryWrapper<ErpMaterial>()
                .eq(ErpMaterial::getMaterialNo, materialNo);
        if (excludeId != null) {
            w.ne(ErpMaterial::getId, excludeId);
        }
        Long count = materialMapper.selectCount(w);
        if (count != null && count > 0) {
            throw new BizException(409, "物料编码已存在：" + materialNo);
        }
    }
}
