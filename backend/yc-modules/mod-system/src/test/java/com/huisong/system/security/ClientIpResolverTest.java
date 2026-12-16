package com.huisong.system.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 真实 IP 解析（信任边界）单测。
 *
 * @author 老周
 * @since 2026-10-06
 */
class ClientIpResolverTest {

    private final ClientIpResolver resolver = new ClientIpResolver();

    private void bind(MockHttpServletRequest req) {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(req));
    }

    @AfterEach
    void clear() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void 优先取XRealIp_nginx覆写不可伪造() {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("X-Real-IP", "1.2.3.4");
        req.addHeader("X-Forwarded-For", "9.9.9.9, 1.2.3.4");
        bind(req);
        assertEquals("1.2.3.4", resolver.resolve());
    }

    @Test
    void 无XRealIp时取XFF最右跳_防客户端伪造左侧() {
        MockHttpServletRequest req = new MockHttpServletRequest();
        // 左侧为客户端伪造值，最右为 nginx 追加的真实地址
        req.addHeader("X-Forwarded-For", "6.6.6.6, 7.7.7.7");
        req.setRemoteAddr("172.16.0.9");
        bind(req);
        assertEquals("7.7.7.7", resolver.resolve());
    }

    @Test
    void 无头时回落remoteAddr() {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setRemoteAddr("172.16.0.9");
        bind(req);
        assertEquals("172.16.0.9", resolver.resolve());
    }

    @Test
    void 忽略unknown占位() {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("X-Real-IP", "unknown");
        req.addHeader("X-Forwarded-For", " 8.8.8.8 ");
        bind(req);
        assertEquals("8.8.8.8", resolver.resolve());
    }

    @Test
    void 无请求上下文回unknown() {
        assertEquals("unknown", resolver.resolve());
    }

    @Test
    void 生产实测_XRealIp为隧道源时取XFF真实IP() {
        MockHttpServletRequest req = new MockHttpServletRequest();
        // 202 nginx 把 X-Real-IP 改写成隧道源 127.0.0.1（实测）
        req.addHeader("X-Real-IP", "127.0.0.1");
        req.addHeader("X-Forwarded-For", "203.0.113.10, 127.0.0.1");
        req.setRemoteAddr("127.0.0.1");
        bind(req);
        assertEquals("203.0.113.10", resolver.resolve());
    }

    @Test
    void 防伪造_跳过左侧客户端自带值() {
        MockHttpServletRequest req = new MockHttpServletRequest();
        // 左侧 1.2.3.4 为客户端伪造；真实客户端 = 倒数第二跳
        req.addHeader("X-Forwarded-For", "1.2.3.4, 203.0.113.10, 127.0.0.1");
        req.setRemoteAddr("127.0.0.1");
        bind(req);
        assertEquals("203.0.113.10", resolver.resolve());
    }

    @Test
    void 全内网XFF时取最右() {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("X-Forwarded-For", "10.0.0.5");
        bind(req);
        assertEquals("10.0.0.5", resolver.resolve());
    }
}
