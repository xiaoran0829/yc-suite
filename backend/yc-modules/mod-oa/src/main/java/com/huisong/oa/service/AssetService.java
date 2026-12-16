package com.huisong.oa.service;

import com.huisong.common.core.PageResult;
import com.huisong.oa.entity.OaAsset;
import com.huisong.oa.entity.OaAssetChange;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 固定资产服务。
 *
 * @author 技术线
 * @since 2026-12-12
 */
public interface AssetService {

    PageResult<OaAsset> page(String keyword, String category, Integer status, Long deptId,
                             int pageNum, int pageSize);

    OaAsset detail(Long id);

    Long save(OaAsset asset, Long operatorId);

    void remove(Long id);

    /** 领用（在库 → 在用） */
    void receive(Long id, Long deptId, Long userId, String remark, Long operatorId);

    /** 归还（在用 → 在库） */
    void returnBack(Long id, Long operatorId);

    /** 调拨（换部门/人） */
    void transfer(Long id, Long toDeptId, Long toUserId, String remark, Long operatorId);

    /** 送修 / 修好 */
    void repair(Long id, boolean start, BigDecimal amount, String remark, Long operatorId);

    /** 报废 */
    void scrap(Long id, BigDecimal residualValue, String remark, Long operatorId);

    /** 变动记录 */
    List<OaAssetChange> changes(Long assetId);

    /** 资产概览：总值/净值/各状态数量 */
    Map<String, Object> overview();
}
