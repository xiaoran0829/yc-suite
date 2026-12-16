package com.huisong.erp.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 销售出库单：按明细行发货，可部分。
 *
 * @author 技术线
 * @since 2026-12-10
 */
public class SalesShipForm {

    private Long warehouseId;
    private List<Line> lines;

    public Long getWarehouseId() { return warehouseId; }
    public void setWarehouseId(Long warehouseId) { this.warehouseId = warehouseId; }
    public List<Line> getLines() { return lines; }
    public void setLines(List<Line> lines) { this.lines = lines; }

    /** 发货行 */
    public static class Line {
        private Long itemId;
        private BigDecimal qty;
        private String batchNo;

        public Long getItemId() { return itemId; }
        public void setItemId(Long itemId) { this.itemId = itemId; }
        public BigDecimal getQty() { return qty; }
        public void setQty(BigDecimal qty) { this.qty = qty; }
        public String getBatchNo() { return batchNo; }
        public void setBatchNo(String batchNo) { this.batchNo = batchNo; }
    }
}
