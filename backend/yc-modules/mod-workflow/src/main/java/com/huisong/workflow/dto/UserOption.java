package com.huisong.workflow.dto;

import java.io.Serializable;

/**
 * 转办选人下拉项（只读）。
 *
 * 给「转办」弹窗做远程模糊搜索用，字段刻意收窄：不返回手机号/邮箱等敏感信息，
 * 也不返回密码相关列。deptId/deptName 允许为空（用户未挂部门时）。
 *
 * @author 老周
 * @since 2026-10-07
 */
public class UserOption implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    /** 姓名 */
    private String nickname;

    /** 登录账号 */
    private String username;

    /** 部门ID，可为空 */
    private Long deptId;

    /** 部门名称，可为空 */
    private String deptName;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public Long getDeptId() {
        return deptId;
    }

    public void setDeptId(Long deptId) {
        this.deptId = deptId;
    }

    public String getDeptName() {
        return deptName;
    }

    public void setDeptName(String deptName) {
        this.deptName = deptName;
    }
}
