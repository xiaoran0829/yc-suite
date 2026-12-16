package com.huisong.erp.dto;

/**
 * 物料列表查询条件（演示级：只读检索）。
 *
 * @author 阿强
 * @since 2026-10-07
 */
public class ErpItemQuery {

    /** 物料编码/名称模糊匹配 */
    private String keyword;

    private Long categoryId;

    /** 0停用 1启用 */
    private Integer status;

    private Integer pageNum = 1;

    private Integer pageSize = 10;

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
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
