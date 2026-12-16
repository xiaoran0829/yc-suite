package com.huisong.oa.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 车辆台账。
 *
 * @author 技术线
 * @since 2026-12-12
 */
@TableName("yc_vehicle")
public class OaVehicle implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;
    private String plateNo;
    private String model;
    private Integer seats;
    private Long driverId;
    private Long deptId;
    private BigDecimal currentMileage;
    private LocalDate insuranceDue;
    private LocalDate inspectionDue;
    /** 0 空闲 1 出车 2 维修 3 停用 */
    private Integer status;
    private String remark;
    private Long tenantId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    @TableLogic
    private Integer delFlag;

    /** 非表字段 */
    private transient Boolean insuranceSoon;
    private transient Boolean inspectionSoon;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getPlateNo() { return plateNo; }
    public void setPlateNo(String plateNo) { this.plateNo = plateNo; }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
    public Integer getSeats() { return seats; }
    public void setSeats(Integer seats) { this.seats = seats; }
    public Long getDriverId() { return driverId; }
    public void setDriverId(Long driverId) { this.driverId = driverId; }
    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public BigDecimal getCurrentMileage() { return currentMileage; }
    public void setCurrentMileage(BigDecimal currentMileage) { this.currentMileage = currentMileage; }
    public LocalDate getInsuranceDue() { return insuranceDue; }
    public void setInsuranceDue(LocalDate insuranceDue) { this.insuranceDue = insuranceDue; }
    public LocalDate getInspectionDue() { return inspectionDue; }
    public void setInspectionDue(LocalDate inspectionDue) { this.inspectionDue = inspectionDue; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    public Integer getDelFlag() { return delFlag; }
    public void setDelFlag(Integer delFlag) { this.delFlag = delFlag; }
    public Boolean getInsuranceSoon() { return insuranceSoon; }
    public void setInsuranceSoon(Boolean insuranceSoon) { this.insuranceSoon = insuranceSoon; }
    public Boolean getInspectionSoon() { return inspectionSoon; }
    public void setInspectionSoon(Boolean inspectionSoon) { this.inspectionSoon = inspectionSoon; }
}
