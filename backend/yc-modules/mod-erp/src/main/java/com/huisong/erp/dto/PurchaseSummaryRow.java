package com.huisong.erp.dto;

import java.math.BigDecimal;

/**
 * 采购对账行（按供应商汇总）。
 *
 * @author 技术线
 * @since 2026-12-10
 */
public class PurchaseSummaryRow {

    private Long supplierId;
    private String supplierName;
    /** 单数 */
    private int docCount;
    /** 采购总额 */
    private BigDecimal totalAmount = BigDecimal.ZERO;
    /** 已收货金额（已收数量 × 单价） */
    private BigDecimal receivedAmount = BigDecimal.ZERO;
    /** 未收金额 */
    private BigDecimal pendingAmount = BigDecimal.ZERO;

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }
    public int getDocCount() { return docCount; }
    public void setDocCount(int docCount) { this.docCount = docCount; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public BigDecimal getReceivedAmount() { return receivedAmount; }
    public void setReceivedAmount(BigDecimal receivedAmount) { this.receivedAmount = receivedAmount; }
    public BigDecimal getPendingAmount() { return pendingAmount; }
    public void setPendingAmount(BigDecimal pendingAmount) { this.pendingAmount = pendingAmount; }
}
