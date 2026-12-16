package com.huisong.system.service.impl;

import com.huisong.common.exception.BizException;
import com.huisong.common.security.JwtUtil;
import com.huisong.system.mapper.SysUserMapper;
import com.huisong.system.security.LoginAttemptLimiter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 登录口径单测：锁定期 → 429 + Retry-After（既有安全基线）；凭据错误 → 401 统一文案（防账号枚举）。
 *
 * @author 老周
 * @since 2026-10-06
 */
class AuthServiceImplLoginTest {

    private final SysUserMapper userMapper = mock(SysUserMapper.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final JwtUtil jwtUtil = mock(JwtUtil.class);
    private final LoginAttemptLimiter limiter = mock(LoginAttemptLimiter.class);

    private AuthServiceImpl service() {
        return new AuthServiceImpl(userMapper, encoder, jwtUtil, limiter, mock(com.huisong.framework.security.TokenStore.class), mock(com.huisong.framework.security.PermissionProvider.class));
    }

    @AfterEach
    void cleanup() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void 锁定时_返回429且带RetryAfter头() {
        when(limiter.isLocked("admin")).thenReturn(true);
        when(limiter.lockRemainingSeconds("admin")).thenReturn(600L);
        MockHttpServletResponse resp = new MockHttpServletResponse();
        RequestContextHolder.setRequestAttributes(
                new ServletRequestAttributes(new MockHttpServletRequest(), resp));

        BizException ex = assertThrows(BizException.class, () -> service().login("admin", "whatever"));
        assertEquals(429, ex.getCode());
        assertEquals("请求过于频繁，请稍后再试", ex.getMessage());
        // 传输口径（产品负责人约定）：剩余秒落 body.data.retryAfter（为准）；响应头可选保留
        assertTrue(ex.getData() instanceof java.util.Map, "data 应为对象");
        assertEquals(600L, ((java.util.Map<?, ?>) ex.getData()).get("retryAfter"));
        assertEquals("600", resp.getHeader("Retry-After"));
        verifyNoInteractions(userMapper);   // 锁定直接拒，不查库/不比密码
    }

    @Test
    void 账号不存在_与密码错同码同体401() {
        when(limiter.isLocked(anyString())).thenReturn(false);
        when(userMapper.selectOne(any())).thenReturn(null);
        when(encoder.matches(anyString(), anyString())).thenReturn(false);

        BizException ex = assertThrows(BizException.class, () -> service().login("nobody", "x"));
        assertEquals(401, ex.getCode());
        assertEquals("账号或密码错误", ex.getMessage());   // 不泄露"账号不存在"
        verify(limiter).onFailure("nobody");
    }

    /**
     * 哑比对等时（抗时间侧信道）：**账号不存在**时也照走一次 BCrypt `matches`（用哑哈希），
     * 使存在/不存在账号的处理耗时对齐，不构成枚举 oracle。
     */
    @Test
    void 账号不存在_也走一次哑比对等时() {
        when(limiter.isLocked(anyString())).thenReturn(false);
        when(userMapper.selectOne(any())).thenReturn(null);
        when(encoder.matches(anyString(), anyString())).thenReturn(false);

        assertThrows(BizException.class, () -> service().login("nobody", "x"));

        ArgumentCaptor<String> hash = ArgumentCaptor.forClass(String.class);
        verify(encoder).matches(eq("x"), hash.capture());   // 不存在账号也执行且仅执行一次 BCrypt
        assertTrue(hash.getValue().startsWith("$2a$"),
                "不存在账号应比对哑哈希（BCrypt），与真账号等时");
    }
}
