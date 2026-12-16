package com.huisong.oa.dto;

/**
 * 申请单分页查询条件。
 *
 * @author 小林
 * @since 2026-10-19
 */
public class ApplyQuery {

    /** 关键字：单号/标题 */
    private String keyword;

    /** 审批类型：leave/expense/seal/purchase */
    private String bizType;

    /** 0草稿 1审批中 2已通过 3已驳回 4已撤销 */
    private Integer status;

    /** 只看某申请人（"我的申请"用） */
    private Long applicantId;

    private Integer pageNum = 1;

    private Integer pageSize = 10;

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public String getBizType() {
        return bizType;
    }

    public void setBizType(String bizType) {
        this.bizType = bizType;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public Long getApplicantId() {
        return applicantId;
    }

    public void setApplicantId(Long applicantId) {
        this.applicantId = applicantId;
    }

    public Integer getPageNum() {
        return pageNum;
    }

    public void setPageNum(Integer pageNum) {
        this.pageNum = pageNum;
    }

    public Integer getPageSize() {
        return pageSize;
    }

    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
    }
}
