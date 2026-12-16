package com.huisong.fin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 凭证分录。
 *
 * @author 技术线
 * @since 2026-12-11
 */
@TableName("yc_fin_voucher_item")
public class FinVoucherItem implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long voucherId;
    private Integer lineNo;
    private String summary;
    private String subjectCode;
    private String subjectName;
    /** D 借 / C 贷 */
    private String direction;
    private BigDecimal amount;
    private Long auxDeptId;
    private Long auxCustomerId;
    private Long auxSupplierId;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getVoucherId() { return voucherId; }
    public void setVoucherId(Long voucherId) { this.voucherId = voucherId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public String getSubjectCode() { return subjectCode; }
    public void setSubjectCode(String subjectCode) { this.subjectCode = subjectCode; }
    public String getSubjectName() { return subjectName; }
    public void setSubjectName(String subjectName) { this.subjectName = subjectName; }
    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public Long getAuxDeptId() { return auxDeptId; }
    public void setAuxDeptId(Long auxDeptId) { this.auxDeptId = auxDeptId; }
    public Long getAuxCustomerId() { return auxCustomerId; }
    public void setAuxCustomerId(Long auxCustomerId) { this.auxCustomerId = auxCustomerId; }
    public Long getAuxSupplierId() { return auxSupplierId; }
    public void setAuxSupplierId(Long auxSupplierId) { this.auxSupplierId = auxSupplierId; }
}
