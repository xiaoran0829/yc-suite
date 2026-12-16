package com.huisong.fin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 会计凭证（头）。
 *
 * <p>状态：0草稿 → 1已审核 → 2已记账 → 3已作废（红冲）。</p>
 *
 * @author 技术线
 * @since 2026-12-11
 */
@TableName("yc_fin_voucher")
public class FinVoucher implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;
    private String voucherNo;
    private String period;
    private LocalDate voucherDate;
    private String voucherType;
    /** MANUAL 手工 / AUTO 自动生成 */
    private String source;
    private String bizType;
    private Long bizId;
    private String bizNo;
    private String summary;
    private BigDecimal totalDebit;
    private BigDecimal totalCredit;
    private Integer attachCount;
    private Integer status;
    private Long auditBy;
    private LocalDateTime auditTime;
    private Long postBy;
    private LocalDateTime postTime;
    private Long createdBy;
    private LocalDateTime createTime;
    private Long tenantId;

    /** 分录（非表字段，接口传输用） */
    private transient List<FinVoucherItem> items;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getVoucherNo() { return voucherNo; }
    public void setVoucherNo(String voucherNo) { this.voucherNo = voucherNo; }
    public String getPeriod() { return period; }
    public void setPeriod(String period) { this.period = period; }
    public LocalDate getVoucherDate() { return voucherDate; }
    public void setVoucherDate(LocalDate voucherDate) { this.voucherDate = voucherDate; }
    public String getVoucherType() { return voucherType; }
    public void setVoucherType(String voucherType) { this.voucherType = voucherType; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getBizType() { return bizType; }
    public void setBizType(String bizType) { this.bizType = bizType; }
    public Long getBizId() { return bizId; }
    public void setBizId(Long bizId) { this.bizId = bizId; }
    public String getBizNo() { return bizNo; }
    public void setBizNo(String bizNo) { this.bizNo = bizNo; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public BigDecimal getTotalDebit() { return totalDebit; }
    public void setTotalDebit(BigDecimal totalDebit) { this.totalDebit = totalDebit; }
    public BigDecimal getTotalCredit() { return totalCredit; }
    public void setTotalCredit(BigDecimal totalCredit) { this.totalCredit = totalCredit; }
    public Integer getAttachCount() { return attachCount; }
    public void setAttachCount(Integer attachCount) { this.attachCount = attachCount; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public Long getAuditBy() { return auditBy; }
    public void setAuditBy(Long auditBy) { this.auditBy = auditBy; }
    public LocalDateTime getAuditTime() { return auditTime; }
    public void setAuditTime(LocalDateTime auditTime) { this.auditTime = auditTime; }
    public Long getPostBy() { return postBy; }
    public void setPostBy(Long postBy) { this.postBy = postBy; }
    public LocalDateTime getPostTime() { return postTime; }
    public void setPostTime(LocalDateTime postTime) { this.postTime = postTime; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public List<FinVoucherItem> getItems() { return items; }
    public void setItems(List<FinVoucherItem> items) { this.items = items; }
}
