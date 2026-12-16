package com.huisong.oa.service;

import com.huisong.common.core.PageResult;
import com.huisong.oa.entity.OaSupply;
import com.huisong.oa.entity.OaSupplyRecord;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 办公用品服务。
 *
 * @author 技术线
 * @since 2026-12-12
 */
public interface SupplyService {

    PageResult<OaSupply> page(String keyword, String category, Boolean lowStockOnly,
                              int pageNum, int pageSize);

    Long save(OaSupply supply);

    void remove(Long id);

    /** 入库 */
    void stockIn(Long id, BigDecimal qty, String remark, Long operatorId);

    /** 领用（库存不足拒绝） */
    void stockOut(Long id, BigDecimal qty, Long userId, Long deptId, String remark, Long operatorId);

    /** 出入库记录 */
    List<OaSupplyRecord> records(Long supplyId, Integer limit);

    /** 低库存清单 */
    List<OaSupply> lowStock();

    /** 概览 */
    Map<String, Object> overview();
}
