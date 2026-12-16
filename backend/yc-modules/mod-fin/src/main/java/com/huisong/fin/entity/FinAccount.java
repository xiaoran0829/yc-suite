package com.huisong.fin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 会计科目。
 *
 * @author 技术线
 * @since 2026-12-11
 */
@TableName("yc_fin_account")
public class FinAccount implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;
    private String accountCode;
    private String accountName;
    private String parentCode;
    private Integer level;
    /** ASSET / LIABILITY / EQUITY / COST / PROFIT */
    private String category;
    /** DEBIT 借方余额 / CREDIT 贷方余额 */
    private String direction;
    /** 1 末级可记账 */
    private Integer isDetail;
    private Integer isCash;
    private Integer isBank;
    private String auxTypes;
    private Integer status;
    private Long tenantId;
    private LocalDateTime createTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getAccountCode() { return accountCode; }
    public void setAccountCode(String accountCode) { this.accountCode = accountCode; }
    public String getAccountName() { return accountName; }
    public void setAccountName(String accountName) { this.accountName = accountName; }
    public String getParentCode() { return parentCode; }
    public void setParentCode(String parentCode) { this.parentCode = parentCode; }
    public Integer getLevel() { return level; }
    public void setLevel(Integer level) { this.level = level; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }
    public Integer getIsDetail() { return isDetail; }
    public void setIsDetail(Integer isDetail) { this.isDetail = isDetail; }
    public Integer getIsCash() { return isCash; }
    public void setIsCash(Integer isCash) { this.isCash = isCash; }
    public Integer getIsBank() { return isBank; }
    public void setIsBank(Integer isBank) { this.isBank = isBank; }
    public String getAuxTypes() { return auxTypes; }
    public void setAuxTypes(String auxTypes) { this.auxTypes = auxTypes; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
}
