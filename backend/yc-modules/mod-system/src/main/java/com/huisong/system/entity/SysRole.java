package com.huisong.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 角色。
 *
 * 对应 yc_sys_role。data_scope 驱动数据行级权限（1全部 2本部门 3本部门及以下 4本人 5自定义），
 * 其判定在 P03 数据权限落地，本类先承载配置。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
@TableName("yc_sys_role")
public class SysRole implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 超管角色 key：直通全部权限，禁止改权限/删除 */
    public static final String ADMIN_KEY = "admin";

    /** 数据范围：全部 */
    public static final int SCOPE_ALL = 1;
    /** 数据范围：本部门 */
    public static final int SCOPE_DEPT = 2;
    /** 数据范围：本部门及以下 */
    public static final int SCOPE_DEPT_AND_CHILD = 3;
    /** 数据范围：本人 */
    public static final int SCOPE_SELF = 4;
    /** 数据范围：自定义 */
    public static final int SCOPE_CUSTOM = 5;

    @TableId(type = IdType.AUTO)
    private Long id;

    private String roleName;

    private String roleKey;

    private Integer dataScope;

    private Integer sort;

    private Integer status;

    private Long tenantId;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    @TableLogic
    private Integer delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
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
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getCreateBy() { return createBy; }
    public void setCreateBy(Long createBy) { this.createBy = createBy; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public Long getUpdateBy() { return updateBy; }
    public void setUpdateBy(Long updateBy) { this.updateBy = updateBy; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    public Integer getDelFlag() { return delFlag; }
    public void setDelFlag(Integer delFlag) { this.delFlag = delFlag; }
}
