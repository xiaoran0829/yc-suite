package com.huisong.oa.dto;

/**
 * 电子签章分页查询条件。
 *
 * @author 小林
 * @since 2026-10-07
 */
public class SealQuery {

    /** 关键字：业务单号 / 签署方 */
    private String keyword;

    /** 0待签署 1已签署；不传=全部 */
    private Integer status;

    private Integer pageNum = 1;

    private Integer pageSize = 10;

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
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
