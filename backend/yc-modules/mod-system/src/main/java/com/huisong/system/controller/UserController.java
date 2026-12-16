package com.huisong.system.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.system.dto.UserForm;
import com.huisong.system.dto.UserQuery;
import com.huisong.system.entity.SysUser;
import com.huisong.system.service.UserService;
import org.springframework.security.access.prepost.PreAuthorize;
import com.huisong.framework.log.OperLog;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 用户接口。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
@RestController
@RequestMapping("/api/v1/system/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('sys:user:list')")
    public R<PageResult<SysUser>> page(UserQuery query) {
        return R.ok(userService.page(query));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('sys:user:list')")
    public R<SysUser> detail(@PathVariable Long id) {
        return R.ok(userService.getDetail(id));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('sys:user:add')")
    @OperLog(title = "用户管理", businessType = "新增")
    public R<Long> create(@RequestBody UserForm form) {
        return R.ok(userService.create(form));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('sys:user:edit')")
    @OperLog(title = "用户管理", businessType = "修改")
    public R<Void> update(@PathVariable Long id, @RequestBody UserForm form) {
        userService.update(id, form);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('sys:user:remove')")
    @OperLog(title = "用户管理", businessType = "删除")
    public R<Void> delete(@PathVariable Long id) {
        userService.delete(id);
        return R.ok();
    }

    @PutMapping("/{id}/password")
    @PreAuthorize("@ss.hasPermi('sys:user:resetPwd')")
    @OperLog(title = "用户管理", businessType = "重置密码")
    public R<Void> resetPassword(@PathVariable Long id, @RequestBody Map<String, String> body) {
        userService.resetPassword(id, body == null ? null : body.get("password"));
        return R.ok();
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("@ss.hasPermi('sys:user:edit')")
    public R<Void> changeStatus(@PathVariable Long id, @RequestBody Map<String, Integer> body) {
        userService.changeStatus(id, body == null ? null : body.get("status"));
        return R.ok();
    }

    @GetMapping("/{id}/roles")
    @PreAuthorize("@ss.hasPermi('sys:user:list')")
    public R<List<Long>> roleIds(@PathVariable Long id) {
        return R.ok(userService.roleIdsOf(id));
    }
}
