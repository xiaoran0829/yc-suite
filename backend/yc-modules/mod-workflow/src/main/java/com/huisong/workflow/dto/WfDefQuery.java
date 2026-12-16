package com.huisong.workflow.dto;

import java.io.Serializable;

/**
 * 流程定义列表查询条件。
 *
 * 列表按「每个 def_key 只出一行（最高版本）」返回，避免同一流程的多版本把列表刷屏；
 * 历史版本走 {@code GET /api/v1/wf/defs/{defKey}/versions}。
 *
 * @author 老周
 * @since 2026-10-14
 */
public class WfDefQuery implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer pageNum = 1;

    private Integer pageSize = 10;

    /** 流程标识（模糊） */
    private String defKey;

    /** 绑定业务类型（精确） */
    private String bizType;

    /** 状态：0草稿 1启用 2停用（精确） */
    private Integer status;

    /** 流程名称关键词（模糊） */
    private String keyword;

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

    public String getDefKey() {
        return defKey;
    }

    public void setDefKey(String defKey) {
        this.defKey = defKey;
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

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }
}
