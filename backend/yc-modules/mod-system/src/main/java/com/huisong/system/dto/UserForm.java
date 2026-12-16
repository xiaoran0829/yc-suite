package com.huisong.system.dto;

import java.util.List;

/**
 * 用户新增/修改表单。
 *
 * 与实体分开：password 只在新增时明文进来（服务端 BCrypt 后落库），
 * 修改接口忽略该字段（改密走专门的 resetPwd 接口），避免越权改密。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
public class UserForm {

    private Long deptId;

    private String username;

    private String nickname;

    /** 新增必填：明文密码，落库前 BCrypt */
    private String password;

    private String mobile;

    private String email;

    /** 企业微信成员 UserID（推送用，可空） */
    private String wecomUserId;

    /** 0停用 1正常 */
    private Integer status;

    private String remark;

    /** 角色 id 列表，空表示不绑角色 */
    private List<Long> roleIds;

    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public List<Long> getRoleIds() { return roleIds; }
    public void setRoleIds(List<Long> roleIds) { this.roleIds = roleIds; }

    public String getWecomUserId() { return wecomUserId; }
    public void setWecomUserId(String wecomUserId) { this.wecomUserId = wecomUserId; }
}
