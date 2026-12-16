package com.huisong.system.controller;

import com.huisong.common.core.R;
import com.huisong.framework.security.SecurityUtils;
import com.huisong.system.entity.SysUserPref;
import com.huisong.system.mapper.SysUserPrefMapper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 用户偏好接口（桌面布局、主题）。
 *
 * <p>只读写"当前登录用户"自己的偏好，不接受跨用户访问 —— 天然不存在越权。</p>
 *
 * @author 技术线
 * @since 2026-12-10
 */
@RestController
@RequestMapping("/api/v1/sys/prefs")
public class UserPrefController {

    private static final int MAX_VALUE_LENGTH = 20000;

    private final SysUserPrefMapper prefMapper;

    public UserPrefController(SysUserPrefMapper prefMapper) {
        this.prefMapper = prefMapper;
    }

    /** 读取偏好；没有则返回空对象，前端回退默认布局 */
    @GetMapping("/{key}")
    public R<Map<String, Object>> get(@PathVariable String key) {
        Long uid = SecurityUtils.currentUserId();
        if (uid == null) {
            return R.ok(Map.of());
        }
        SysUserPref row = prefMapper.selectOne(uid, key);
        return R.ok(Map.of("key", key, "value", row == null || row.getPrefValue() == null ? "" : row.getPrefValue()));
    }

    /** 保存偏好（整体覆盖，前端传 JSON 字符串） */
    @PutMapping("/{key}")
    public R<Void> save(@PathVariable String key, @RequestBody Map<String, String> body) {
        Long uid = SecurityUtils.currentUserId();
        if (uid == null) {
            return R.fail(401, "未登录");
        }
        String value = body == null ? null : body.get("value");
        if (value != null && value.length() > MAX_VALUE_LENGTH) {
            return R.fail(400, "偏好内容过长");
        }
        prefMapper.upsert(uid, key, value);
        return R.ok();
    }
}
