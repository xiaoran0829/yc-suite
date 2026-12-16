package com.huisong.oa.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * OA 电子签章（演示级）。
 *
 * 对应 oa_seal。承载「发起签章 → 记录签署状态 → 按 sha256 验签」的最小闭环：
 * 发起时落一条待签署记录，签署时写入签署方与签章文件 sha256 摘要，
 * 验签时用同一摘要做比对。合同附件只存 id（不跨模块 join，避免引 mod-system）。
 *
 * @author 小林
 * @since 2026-10-07
 */
@TableName("oa_seal")
public class OaSeal implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 业务单号 */
    private String bizNo;

    /** 合同附件ID => yc_sys_attachment.id */
    private Long contractAttachmentId;

    /** 发起人用户ID */
    private Long initiatorId;

    /** 签署方（名称或用户标识） */
    private String signer;

    /** 0待签署 1已签署 */
    private Integer status;

    /** 签章文件 sha256 摘要（验签基准） */
    private String sealSha256;

    /** 签署时间戳 */
    private LocalDateTime signTime;

    private Long tenantId;

    @TableField(fill = FieldFill.INSERT)
    private Long createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer delFlag;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getBizNo() {
        return bizNo;
    }

    public void setBizNo(String bizNo) {
        this.bizNo = bizNo;
    }

    public Long getContractAttachmentId() {
        return contractAttachmentId;
    }

    public void setContractAttachmentId(Long contractAttachmentId) {
        this.contractAttachmentId = contractAttachmentId;
    }

    public Long getInitiatorId() {
        return initiatorId;
    }

    public void setInitiatorId(Long initiatorId) {
        this.initiatorId = initiatorId;
    }

    public String getSigner() {
        return signer;
    }

    public void setSigner(String signer) {
        this.signer = signer;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public String getSealSha256() {
        return sealSha256;
    }

    public void setSealSha256(String sealSha256) {
        this.sealSha256 = sealSha256;
    }

    public LocalDateTime getSignTime() {
        return signTime;
    }

    public void setSignTime(LocalDateTime signTime) {
        this.signTime = signTime;
    }

    public Long getTenantId() {
        return tenantId;
    }

    public void setTenantId(Long tenantId) {
        this.tenantId = tenantId;
    }

    public Long getCreateBy() {
        return createBy;
    }

    public void setCreateBy(Long createBy) {
        this.createBy = createBy;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public Long getUpdateBy() {
        return updateBy;
    }

    public void setUpdateBy(Long updateBy) {
        this.updateBy = updateBy;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    public Integer getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(Integer delFlag) {
        this.delFlag = delFlag;
    }
}
