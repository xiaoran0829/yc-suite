package com.huisong.mes.service;

import com.huisong.common.core.PageResult;
import com.huisong.mes.dto.MesOrderQuery;
import com.huisong.mes.entity.MesWorkorder;

/**
 * 生产工单业务接口。
 *
 * @author 阿强
 * @since 2026-10-07
 */
public interface MesOrderService {

    /** 只读分页列表。 */
    PageResult<MesWorkorder> page(MesOrderQuery query);

    /** 新建工单（工单号唯一，未传则按 WO+日期+序号生成）。 */
    Long create(MesWorkorder order);

    /** 编辑工单（已完工/已关闭的只允许改备注类字段，见实现）。 */
    void update(Long id, MesWorkorder order);

    /** 报工：累加完成数/不良数，超计划量拒绝。 */
    void report(Long id, java.math.BigDecimal doneQty, java.math.BigDecimal ngQty);

    /** 删除（逻辑删除；已报工的工单不允许删）。 */
    void remove(Long id);

    /**
     * 完工入库：把「已完工 − 已入库」的数量入到指定仓库，并写库存流水。
     *
     * @return 本次入库数量
     */
    java.math.BigDecimal stockIn(Long id, Long warehouseId, String batchNo, Long operatorId);
}
