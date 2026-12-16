package com.huisong.system.dto;

/**
 * 角色列表查询条件。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
public class RoleQuery {

    /** 角色名/权限字符模糊 */
    private String keyword;

    private Integer status;

    private Integer pageNum = 1;

    private Integer pageSize = 10;

    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public Integer getPageNum() { return pageNum; }
    public void setPageNum(Integer pageNum) { this.pageNum = pageNum; }
    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }
}
