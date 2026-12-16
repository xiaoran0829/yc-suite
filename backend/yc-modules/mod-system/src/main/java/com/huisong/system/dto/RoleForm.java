package com.huisong.system.dto;

import java.util.List;

/**
 * 角色新增/修改表单（含菜单授权）。
 *
 * menuIds 为空表示本次不动授权；传空数组表示清空授权（前端"全不选保存"要能表达）。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
public class RoleForm {

    private String roleName;

    private String roleKey;

    /** 1全部 2本部门 3本部门及以下 4本人 5自定义 */
    private Integer dataScope;

    private Integer sort;

    private Integer status;

    private List<Long> menuIds;

    public String getRoleName() { return roleName; }
    public void setRoleName(String roleName) { this.roleName = roleName; }
    public String getRoleKey() { return roleKey; }
    public void setRoleKey(String roleKey) { this.roleKey = roleKey; }
    public Integer getDataScope() { return dataScope; }
    public void setDataScope(Integer dataScope) { this.dataScope = dataScope; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public List<Long> getMenuIds() { return menuIds; }
    public void setMenuIds(List<Long> menuIds) { this.menuIds = menuIds; }
}
