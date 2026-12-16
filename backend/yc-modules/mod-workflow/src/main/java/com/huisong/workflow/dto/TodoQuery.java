package com.huisong.workflow.dto;

import java.io.Serializable;

/**
 * 待办/已办查询条件。
 *
 * keyword 打的是流程实例标题，不是 task 上的字段，查的时候要先去实例表
 * 筛一遍 ID 再回捞任务，这一段在 Service 里做了。
 *
 * @author 老周
 * @since 2026-10-21
 */
public class TodoQuery implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer pageNum = 1;

    private Integer pageSize = 10;

    /** 流程标题关键字 */
    private String keyword;

    /** 业务类型：oa_apply / contract */
    private String bizType;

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
}
