package com.huisong.system.service;

import com.huisong.common.core.PageResult;
import com.huisong.system.dto.UserForm;
import com.huisong.system.dto.UserQuery;
import com.huisong.system.entity.SysUser;

import java.util.List;

/**
 * 用户业务。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
public interface UserService {

    PageResult<SysUser> page(UserQuery query);

    /** 详情：不回显密码 */
    SysUser getDetail(Long id);

    Long create(UserForm form);

    void update(Long id, UserForm form);

    void delete(Long id);

    /** 重置密码：明文进来，服务端加密 */
    void resetPassword(Long id, String rawPassword);

    void changeStatus(Long id, Integer status);

    List<Long> roleIdsOf(Long userId);
}
