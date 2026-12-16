package com.huisong.erp.service;

import com.huisong.common.core.PageResult;
import com.huisong.erp.dto.StockInForm;
import com.huisong.erp.dto.StockRow;
import com.huisong.erp.entity.ErpStockTxn;
import com.huisong.erp.entity.ErpWarehouse;

import java.util.List;

/**
 * 库存业务接口。
 *
 * @author 技术线
 * @since 2026-12-10
 */
public interface ErpStockService {

    /** 仓库下拉（只返回启用中的） */
    List<ErpWarehouse> warehouses();

    /** 库存余额分页 */
    PageResult<StockRow> page(String keyword, Long warehouseId, Boolean belowSafe, int pageNum, int pageSize);

    /** 手工入库：加库存 + 写流水，同一事务 */
    Long stockIn(StockInForm form, Long operatorId);

    /** 手工出库：校验库存充足 → 扣减 + 写流水；低于安全库存时给人发消息 */
    Long stockOut(StockInForm form, Long operatorId);

    /**
     * 带业务来源的入库（采购收货等内部调用）。
     *
     * @param bizType 业务类型：MANUAL / PURCHASE / WORKORDER
     * @param bizId   业务单据 id
     */
    void inboundForBiz(Long materialId, Long warehouseId, java.math.BigDecimal qty,
                       String batchNo, String bizType, Long bizId, Long operatorId);

    /**
     * 带业务来源的出库（销售发货等内部调用）：校验库存充足 → 扣减 + 写流水。
     *
     * @param bizType 业务类型：SALES / WORKORDER / MANUAL
     */
    void outboundForBiz(Long materialId, Long warehouseId, java.math.BigDecimal qty,
                        String batchNo, String bizType, Long bizId, Long operatorId);

    /** 触发一次库存预警扫描，返回命中物料数 */
    int scanAlert();

    /** 库存流水（最近 N 条，按物料过滤可选） */
    List<ErpStockTxn> txns(Long materialId, int limit);
}
