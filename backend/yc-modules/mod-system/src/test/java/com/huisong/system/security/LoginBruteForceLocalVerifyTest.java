package com.huisong.system.security;

import com.huisong.common.exception.BizException;
import com.huisong.common.security.JwtUtil;
import com.huisong.system.entity.SysUser;
import com.huisong.system.mapper.SysUserMapper;
import com.huisong.system.service.impl.AuthServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 本地实测（无 DB，纯进程内）：连打 6 次错口令 → 第 6 次 `429` + `Retry-After`；解锁后恢复。
 *
 * 走**真实** {@link AuthServiceImpl} + 真实 BCrypt + {@link InMemoryLoginAttemptStore}，仅 mock 持久层/JWT。
 *
 * @author 老周
 * @since 2026-10-06
 */
class LoginBruteForceLocalVerifyTest {

    @AfterEach
    void cleanup() {
        RequestContextHolder.resetRequestAttributes();
    }

    private LoginAttemptLimiter limiter(ClientIpResolver resolver) {
        LoginLimitProperties props = new LoginLimitProperties(true, 5, "15m", "15m", 30, "5m", "5m", "");
        return new LoginAttemptLimiter(new InMemoryLoginAttemptStore(), props, resolver);
    }

    @Test
    void 六次错口令第6次429_解锁后恢复() {
        PasswordEncoder encoder = new BCryptPasswordEncoder();
        SysUserMapper mapper = mock(SysUserMapper.class);
        JwtUtil jwt = mock(JwtUtil.class);
        ClientIpResolver resolver = mock(ClientIpResolver.class);
        when(resolver.resolve()).thenReturn("10.0.0.1");
        when(jwt.createAccessToken(any(), any(), any())).thenReturn("AT");
        when(jwt.createRefreshToken(any(), any(), any())).thenReturn("RT");

        SysUser user = mock(SysUser.class);
        when(user.getId()).thenReturn(1L);
        when(user.getUsername()).thenReturn("admin");
        when(user.getPassword()).thenReturn(encoder.encode("correct"));
        when(user.getStatus()).thenReturn(1);      // STATUS_ENABLED
        when(user.getTenantId()).thenReturn(1L);
        when(user.getNickname()).thenReturn("管理员");
        when(mapper.selectOne(any())).thenReturn(user);

        LoginAttemptLimiter limiter = limiter(resolver);
        AuthServiceImpl svc = new AuthServiceImpl(mapper, encoder, jwt, limiter, mock(com.huisong.framework.security.TokenStore.class), mock(com.huisong.framework.security.PermissionProvider.class));

        System.out.println("== 本地实测：账号 admin，IP 10.0.0.1，连打 6 次错口令 ==");
        for (int i = 1; i <= 6; i++) {
            MockHttpServletResponse resp = new MockHttpServletResponse();
            RequestContextHolder.setRequestAttributes(
                    new ServletRequestAttributes(new MockHttpServletRequest(), resp));
            final int n = i;
            BizException e = assertThrows(BizException.class, () -> svc.login("admin", "wrong-" + n));
            System.out.printf("  第%d次 错口令 -> code=%d, msg=%s, Retry-After=%s%n",
                    i, e.getCode(), e.getMessage(), resp.getHeader("Retry-After"));
            if (i <= 5) {
                assertEquals(401, e.getCode());
            } else {
                assertEquals(429, e.getCode());
                assertNotNull(resp.getHeader("Retry-After"));
                // 传输口径：剩余秒同时落 body.data.retryAfter（为准）
                Object d = e.getData();
                assertTrue(d instanceof java.util.Map, "429 应带 data");
                long ra = ((Number) ((java.util.Map<?, ?>) d).get("retryAfter")).longValue();
                assertTrue(ra > 0 && ra <= 900, "body.data.retryAfter 应为锁定剩余秒，实测=" + ra);
            }
        }

        // 锁定期内：正确口令也被拒（429 + Retry-After）
        MockHttpServletResponse resp7 = new MockHttpServletResponse();
        RequestContextHolder.setRequestAttributes(
                new ServletRequestAttributes(new MockHttpServletRequest(), resp7));
        BizException locked = assertThrows(BizException.class, () -> svc.login("admin", "correct"));
        System.out.printf("  锁定期内用正确口令 -> code=%d, Retry-After=%s%n",
                locked.getCode(), resp7.getHeader("Retry-After"));
        assertEquals(429, locked.getCode());

        // 人工解锁 → 正确口令成功
        limiter.unlockUser("admin");
        RequestContextHolder.setRequestAttributes(
                new ServletRequestAttributes(new MockHttpServletRequest(), new MockHttpServletResponse()));
        Map<String, Object> ok = svc.login("admin", "correct");
        System.out.println("  人工解锁后正确口令 -> 成功, accessToken=" + ok.get("accessToken"));
        assertEquals("AT", ok.get("accessToken"));
        System.out.println("== 实测结论：第 1–5 次 401、第 6 次 429(+Retry-After)；锁定态拒正确口令；解锁后恢复 ==");
    }

    @Test
    void 未知账号连打五次也会锁_防枚举() {
        PasswordEncoder encoder = new BCryptPasswordEncoder();
        SysUserMapper mapper = mock(SysUserMapper.class);
        JwtUtil jwt = mock(JwtUtil.class);
        ClientIpResolver resolver = mock(ClientIpResolver.class);
        when(resolver.resolve()).thenReturn("10.0.0.1");
        when(mapper.selectOne(any())).thenReturn(null);   // 账号不存在

        LoginAttemptLimiter limiter = limiter(resolver);
        AuthServiceImpl svc = new AuthServiceImpl(mapper, encoder, jwt, limiter, mock(com.huisong.framework.security.TokenStore.class), mock(com.huisong.framework.security.PermissionProvider.class));

        for (int i = 0; i < 5; i++) {
            RequestContextHolder.setRequestAttributes(
                    new ServletRequestAttributes(new MockHttpServletRequest(), new MockHttpServletResponse()));
            assertThrows(BizException.class, () -> svc.login("ghost", "x"));
        }
        System.out.println("== 防枚举实测：不存在的账号 ghost 连打 5 次 -> isLocked="
                + limiter.isLocked("ghost") + "（与真账号表现一致）==");
        assertTrue(limiter.isLocked("ghost"));
    }

    /**
     * 产品负责人 口径（既有安全基线 锁定策略 + phantom lock）：**存在账号与不存在账号**连打 5 次后，第 6 次**同为 `429`**，
     * 且均带 `Retry-After` —— 即 429 不构成账号存在性 oracle（防枚举）。
     */
    @Test
    void 存在与不存在账号_五连错后同样429_RetryAfter在() {
        PasswordEncoder encoder = new BCryptPasswordEncoder();
        JwtUtil jwt = mock(JwtUtil.class);
        ClientIpResolver resolver = mock(ClientIpResolver.class);
        when(resolver.resolve()).thenReturn("10.0.0.1");

        // 存在账号：mapper 返回真实用户（口令错）
        SysUserMapper mapperReal = mock(SysUserMapper.class);
        SysUser user = mock(SysUser.class);
        when(user.getPassword()).thenReturn(encoder.encode("right-pwd"));
        when(user.getStatus()).thenReturn(1);
        when(mapperReal.selectOne(any())).thenReturn(user);

        // 不存在账号：mapper 返回 null
        SysUserMapper mapperGhost = mock(SysUserMapper.class);
        when(mapperGhost.selectOne(any())).thenReturn(null);

        int[] real = burstThenLock(mapperReal, encoder, jwt, resolver, "realuser");
        int[] ghost = burstThenLock(mapperGhost, encoder, jwt, resolver, "ghost");

        System.out.printf("== 同日口径：存在账号 realuser 第6次 code=%d（Retry-After=%d）；"
                + "不存在账号 ghost 第6次 code=%d（Retry-After=%d）==%n",
                real[0], real[1], ghost[0], ghost[1]);

        assertEquals(429, real[0], "存在账号 5 次后应 429");
        assertEquals(429, ghost[0], "不存在账号 5 次后应 429");
        assertTrue(real[1] > 0, "存在账号 Retry-After 应存在");
        assertTrue(ghost[1] > 0, "不存在账号 Retry-After 应存在");
        assertEquals(real[0], ghost[0], "存在/不存在账号表现应一致（429 非存在性 oracle）");
    }

    /** 连打 5 次（期望 401），返回第 6 次（锁定）的 [code, Retry-After 秒]。 */
    private int[] burstThenLock(SysUserMapper mapper, PasswordEncoder enc, JwtUtil jwt,
                                ClientIpResolver resolver, String uname) {
        LoginAttemptLimiter limiter = limiter(resolver);
        AuthServiceImpl svc = new AuthServiceImpl(mapper, enc, jwt, limiter, mock(com.huisong.framework.security.TokenStore.class), mock(com.huisong.framework.security.PermissionProvider.class));
        for (int i = 0; i < 5; i++) {
            MockHttpServletResponse resp = new MockHttpServletResponse();
            RequestContextHolder.setRequestAttributes(
                    new ServletRequestAttributes(new MockHttpServletRequest(), resp));
            final int n = i;
            BizException e = assertThrows(BizException.class, () -> svc.login(uname, "wrong-" + n));
            assertEquals(401, e.getCode(), "第 " + (i + 1) + " 次应 401");
        }
        MockHttpServletResponse resp6 = new MockHttpServletResponse();
        RequestContextHolder.setRequestAttributes(
                new ServletRequestAttributes(new MockHttpServletRequest(), resp6));
        BizException e6 = assertThrows(BizException.class, () -> svc.login(uname, "wrong-6"));
        String ra = resp6.getHeader("Retry-After");
        return new int[]{e6.getCode(), ra == null ? -1 : Integer.parseInt(ra)};
    }
}
