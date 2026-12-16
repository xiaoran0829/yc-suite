package com.huisong.mes.dto;

/**
 * 生产工单列表查询条件（演示级：只读检索）。
 *
 * @author 阿强
 * @since 2026-10-07
 */
public class MesOrderQuery {

    /** 工单号模糊匹配 */
    private String keyword;

    /** 0待生产 1生产中 2完工 3关闭 */
    private Integer status;

    private String workshop;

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

    public String getWorkshop() {
        return workshop;
    }

    public void setWorkshop(String workshop) {
        this.workshop = workshop;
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
