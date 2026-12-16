package com.huisong.erp.dto;

import java.math.BigDecimal;

/**
 * 应收/应付行（按客户或供应商汇总）。
 *
 * @author 技术线
 * @since 2026-12-10
 */
public class FinanceRow {

    /** 往来单位 id（客户或供应商） */
    private Long partyId;
    private String partyName;
    /** 单据数 */
    private int docCount;
    /** 单据总额 */
    private BigDecimal totalAmount = BigDecimal.ZERO;
    /** 已结（发货额 / 收货额） */
    private BigDecimal settledAmount = BigDecimal.ZERO;
    /** 未结（应收 / 应付） */
    private BigDecimal openAmount = BigDecimal.ZERO;
    /** 完成单据数（已完成状态） */
    private int doneCount;
    /** 已收款/已付款金额（来自收付款登记） */
    private BigDecimal paidAmount = BigDecimal.ZERO;
    /** 实收/实付余额 = 应收(应付) − 已收(已付) */
    private BigDecimal actualOpenAmount = BigDecimal.ZERO;

    public Long getPartyId() { return partyId; }
    public void setPartyId(Long partyId) { this.partyId = partyId; }
    public String getPartyName() { return partyName; }
    public void setPartyName(String partyName) { this.partyName = partyName; }
    public int getDocCount() { return docCount; }
    public void setDocCount(int docCount) { this.docCount = docCount; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public BigDecimal getSettledAmount() { return settledAmount; }
    public void setSettledAmount(BigDecimal settledAmount) { this.settledAmount = settledAmount; }
    public BigDecimal getOpenAmount() { return openAmount; }
    public void setOpenAmount(BigDecimal openAmount) { this.openAmount = openAmount; }
    public int getDoneCount() { return doneCount; }
    public void setDoneCount(int doneCount) { this.doneCount = doneCount; }
    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }
    public BigDecimal getActualOpenAmount() { return actualOpenAmount; }
    public void setActualOpenAmount(BigDecimal actualOpenAmount) { this.actualOpenAmount = actualOpenAmount; }
}
