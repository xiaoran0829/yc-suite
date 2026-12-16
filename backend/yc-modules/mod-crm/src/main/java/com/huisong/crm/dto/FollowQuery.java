package com.huisong.crm.dto;

/**
 * 跟进记录查询条件。
 *
 * @author 小林
 * @since 2026-10-24
 */
public class FollowQuery {

    private String bizType;

    private Long bizId;

    private Integer pageNum = 1;

    private Integer pageSize = 20;

    public String getBizType() {
        return bizType;
    }

    public void setBizType(String bizType) {
        this.bizType = bizType;
    }

    public Long getBizId() {
        return bizId;
    }

    public void setBizId(Long bizId) {
        this.bizId = bizId;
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
