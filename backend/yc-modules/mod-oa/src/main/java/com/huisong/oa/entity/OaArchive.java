package com.huisong.oa.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 档案案卷。
 *
 * @author 技术线
 * @since 2026-12-12
 */
@TableName("yc_archive")
public class OaArchive implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;
    private String archiveNo;
    private String title;
    /** WS 文书 / KJ 科技 / CW 财务 / RS 人事 / GC 工程 / QT 其他 */
    private String category;
    private Integer year;
    /** PERM 永久 / D30 30年 / D10 10年 */
    private String keepPeriod;
    /** PUBLIC / INTERNAL / SECRET */
    private String secrecy;
    private Long deptId;
    private Long keeperId;
    private Integer itemCount;
    private String location;
    private String remark;
    private Integer status;
    private Long tenantId;
    private Long createBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    @TableLogic
    private Integer delFlag;

    /** 非表字段 */
    private transient Integer borrowed;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getArchiveNo() { return archiveNo; }
    public void setArchiveNo(String archiveNo) { this.archiveNo = archiveNo; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public Integer getYear() { return year; }
    public void setYear(Integer year) { this.year = year; }
    public String getKeepPeriod() { return keepPeriod; }
    public void setKeepPeriod(String keepPeriod) { this.keepPeriod = keepPeriod; }
    public String getSecrecy() { return secrecy; }
    public void setSecrecy(String secrecy) { this.secrecy = secrecy; }
    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public Long getKeeperId() { return keeperId; }
    public void setKeeperId(Long keeperId) { this.keeperId = keeperId; }
    public Integer getItemCount() { return itemCount; }
    public void setItemCount(Integer itemCount) { this.itemCount = itemCount; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getCreateBy() { return createBy; }
    public void setCreateBy(Long createBy) { this.createBy = createBy; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    public Integer getDelFlag() { return delFlag; }
    public void setDelFlag(Integer delFlag) { this.delFlag = delFlag; }
    public Integer getBorrowed() { return borrowed; }
    public void setBorrowed(Integer borrowed) { this.borrowed = borrowed; }
}
