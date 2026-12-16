package com.huisong.workflow.dto;

import java.io.Serializable;

/**
 * 部门下拉项（只读，扁平列表）。
 *
 * 仅暴露 id/name/parentId 三个字段，前端按 parentId 自行组树（本轮 MVP 不做服务端建树）。
 *
 * @author 老周
 * @since 2026-10-07
 */
public class DeptOption implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    /** 部门名称 */
    private String name;

    /** 上级部门ID，顶层为 0 */
    private Long parentId;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Long getParentId() {
        return parentId;
    }

    public void setParentId(Long parentId) {
        this.parentId = parentId;
    }
}
