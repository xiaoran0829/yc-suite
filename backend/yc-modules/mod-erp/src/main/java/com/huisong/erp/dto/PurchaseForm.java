package com.huisong.erp.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 采购单提交表单（单头 + 明细行）。
 *
 * @author 技术线
 * @since 2026-12-10
 */
public class PurchaseForm {

    private Long supplierId;
    private LocalDate orderDate;
    private LocalDate expectDate;
    /** 是否直接下达（true=待收货，false=草稿） */
    private Boolean submit;
    private List<Item> items;

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public LocalDate getOrderDate() { return orderDate; }
    public void setOrderDate(LocalDate orderDate) { this.orderDate = orderDate; }
    public LocalDate getExpectDate() { return expectDate; }
    public void setExpectDate(LocalDate expectDate) { this.expectDate = expectDate; }
    public Boolean getSubmit() { return submit; }
    public void setSubmit(Boolean submit) { this.submit = submit; }
    public List<Item> getItems() { return items; }
    public void setItems(List<Item> items) { this.items = items; }

    /** 明细行 */
    public static class Item {
        private Long materialId;
        private BigDecimal qty;
        private BigDecimal price;

        public Long getMaterialId() { return materialId; }
        public void setMaterialId(Long materialId) { this.materialId = materialId; }
        public BigDecimal getQty() { return qty; }
        public void setQty(BigDecimal qty) { this.qty = qty; }
        public BigDecimal getPrice() { return price; }
        public void setPrice(BigDecimal price) { this.price = price; }
    }
}
