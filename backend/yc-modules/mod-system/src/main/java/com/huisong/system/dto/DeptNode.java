package com.huisong.system.dto;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 部门树节点。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
public class DeptNode implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private Long parentId;

    private String deptName;

    private Long leaderId;

    private Integer sort;

    private Integer status;

    private List<DeptNode> children = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public String getDeptName() { return deptName; }
    public void setDeptName(String deptName) { this.deptName = deptName; }
    public Long getLeaderId() { return leaderId; }
    public void setLeaderId(Long leaderId) { this.leaderId = leaderId; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public List<DeptNode> getChildren() { return children; }
    public void setChildren(List<DeptNode> children) { this.children = children; }
}
