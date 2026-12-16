package com.huisong.mes.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 生产工单。
 *
 * done_qty 是累计报工数（含不良由 ng_qty 单独记），别把良品数写进 done_qty。
 *
 * @author 阿强
 * @since 2026-11-06
 */
@TableName("yc_mes_workorder")
public class MesWorkorder implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private String woNo;

    private Long materialId;

    private BigDecimal planQty;

    private BigDecimal doneQty;

    private BigDecimal ngQty;

    /** 已入库数量（完工入库后累加，防重复入库） */
    private BigDecimal stockInQty;

    /** 0待生产 1生产中 2完工 3关闭 */
    private Integer status;

    private LocalDateTime planStart;

    private LocalDateTime planEnd;

    private String workshop;

    private LocalDateTime createTime;

    @TableLogic
    private Integer delFlag;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getWoNo() {
        return woNo;
    }

    public void setWoNo(String woNo) {
        this.woNo = woNo;
    }

    public Long getMaterialId() {
        return materialId;
    }

    public void setMaterialId(Long materialId) {
        this.materialId = materialId;
    }

    public BigDecimal getPlanQty() {
        return planQty;
    }

    public void setPlanQty(BigDecimal planQty) {
        this.planQty = planQty;
    }

    public BigDecimal getDoneQty() {
        return doneQty;
    }

    public void setDoneQty(BigDecimal doneQty) {
        this.doneQty = doneQty;
    }

    public BigDecimal getNgQty() {
        return ngQty;
    }

    public void setNgQty(BigDecimal ngQty) {
        this.ngQty = ngQty;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public LocalDateTime getPlanStart() {
        return planStart;
    }

    public void setPlanStart(LocalDateTime planStart) {
        this.planStart = planStart;
    }

    public LocalDateTime getPlanEnd() {
        return planEnd;
    }

    public void setPlanEnd(LocalDateTime planEnd) {
        this.planEnd = planEnd;
    }

    public String getWorkshop() {
        return workshop;
    }

    public void setWorkshop(String workshop) {
        this.workshop = workshop;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public Integer getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(Integer delFlag) {
        this.delFlag = delFlag;
    }

    public BigDecimal getStockInQty() { return stockInQty; }
    public void setStockInQty(BigDecimal stockInQty) { this.stockInQty = stockInQty; }
}
