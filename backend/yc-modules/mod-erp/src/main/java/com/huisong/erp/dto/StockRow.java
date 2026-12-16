package com.huisong.erp.dto;

import java.math.BigDecimal;

/**
 * 库存列表行（库存 + 物料 + 仓库 的联合视图）。
 *
 * @author 技术线
 * @since 2026-12-10
 */
public class StockRow {

    private Long id;
    private Long materialId;
    private String materialNo;
    private String materialName;
    private String spec;
    private String unit;
    private Long warehouseId;
    private String warehouseName;
    private String batchNo;
    private BigDecimal qty;
    private BigDecimal safeStock;
    /** 是否低于安全库存 */
    private Boolean belowSafe;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }
    public String getMaterialNo() { return materialNo; }
    public void setMaterialNo(String materialNo) { this.materialNo = materialNo; }
    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }
    public String getSpec() { return spec; }
    public void setSpec(String spec) { this.spec = spec; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public Long getWarehouseId() { return warehouseId; }
    public void setWarehouseId(Long warehouseId) { this.warehouseId = warehouseId; }
    public String getWarehouseName() { return warehouseName; }
    public void setWarehouseName(String warehouseName) { this.warehouseName = warehouseName; }
    public String getBatchNo() { return batchNo; }
    public void setBatchNo(String batchNo) { this.batchNo = batchNo; }
    public BigDecimal getQty() { return qty; }
    public void setQty(BigDecimal qty) { this.qty = qty; }
    public BigDecimal getSafeStock() { return safeStock; }
    public void setSafeStock(BigDecimal safeStock) { this.safeStock = safeStock; }
    public Boolean getBelowSafe() { return belowSafe; }
    public void setBelowSafe(Boolean belowSafe) { this.belowSafe = belowSafe; }
}
