package com.huisong.erp.dto;

import java.math.BigDecimal;

/**
 * 手工入库单。
 *
 * @param materialId  物料
 * @param warehouseId 仓库
 * @param qty         入库数量（正数）
 * @param batchNo     批次号（可空）
 * @param remark      备注
 * @author 技术线
 * @since 2026-12-10
 */
public record StockInForm(Long materialId, Long warehouseId, BigDecimal qty,
                          String batchNo, String remark) {
}
