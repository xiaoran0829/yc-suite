package com.huisong.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;

/**
 * 角色-自定义数据权限部门。
 *
 * 对应 yc_sys_role_dept（联合主键 role_id + dept_id），只服务档位 5「自定义」。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
@TableName("yc_sys_role_dept")
public class SysRoleDept implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long roleId;

    private Long deptId;

    public Long getRoleId() { return roleId; }
    public void setRoleId(Long roleId) { this.roleId = roleId; }
    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
}
