package com.huisong.erp.dto;

import java.math.BigDecimal;

/**
 * 库存周转行（按物料）。
 *
 * <p>周转天数 = 期末库存 ÷（期间出库 ÷ 天数）。出库为 0 时周转天数返回 null
 * （显示为「—」），不要用 0 或无穷大冒充，会误导判断。</p>
 *
 * @author 技术线
 * @since 2026-12-10
 */
public class StockTurnoverRow {

    private Long materialId;
    private String materialNo;
    private String materialName;
    private String unit;
    /** 期末库存（多仓合计） */
    private BigDecimal stockQty = BigDecimal.ZERO;
    /** 期间出库量 */
    private BigDecimal outQty = BigDecimal.ZERO;
    /** 期间入库量 */
    private BigDecimal inQty = BigDecimal.ZERO;
    /** 日均出库 */
    private BigDecimal dailyOut = BigDecimal.ZERO;
    /** 周转天数（可空） */
    private BigDecimal turnoverDays;
    /** 是否低于安全库存 */
    private Boolean belowSafe;

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }
    public String getMaterialNo() { return materialNo; }
    public void setMaterialNo(String materialNo) { this.materialNo = materialNo; }
    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public BigDecimal getStockQty() { return stockQty; }
    public void setStockQty(BigDecimal stockQty) { this.stockQty = stockQty; }
    public BigDecimal getOutQty() { return outQty; }
    public void setOutQty(BigDecimal outQty) { this.outQty = outQty; }
    public BigDecimal getInQty() { return inQty; }
    public void setInQty(BigDecimal inQty) { this.inQty = inQty; }
    public BigDecimal getDailyOut() { return dailyOut; }
    public void setDailyOut(BigDecimal dailyOut) { this.dailyOut = dailyOut; }
    public BigDecimal getTurnoverDays() { return turnoverDays; }
    public void setTurnoverDays(BigDecimal turnoverDays) { this.turnoverDays = turnoverDays; }
    public Boolean getBelowSafe() { return belowSafe; }
    public void setBelowSafe(Boolean belowSafe) { this.belowSafe = belowSafe; }
}
