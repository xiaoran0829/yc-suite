package com.huisong.system.entity;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 密码回显防线：SysUser 序列化给前端时**不得**带 password。
 *
 * Service 层已经把 password 置空了，这里是纵深防御——万一以后有人漏置空，
 * 或直接在 Controller 里 `return R.ok(user)`，也不会把 BCrypt 密文吐出去。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
class SysUserJsonTest {

    @Test
    @DisplayName("@JsonIgnore：序列化不含 password")
    void passwordNeverSerialized() throws Exception {
        SysUser user = new SysUser();
        user.setId(1L);
        user.setUsername("admin");
        user.setPassword("$2a$10$secret-hash");
        String json = new ObjectMapper().writeValueAsString(user);
        assertFalse(json.contains("password"), "序列化结果不应含 password：" + json);
        assertTrue(json.contains("admin"));
    }
}
