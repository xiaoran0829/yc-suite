package com.huisong.framework.handler;

import com.huisong.common.core.R;
import com.huisong.common.exception.BizException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 全局异常处理器：错误语义（HTTP 状态码）单元测试。
 *
 * 缘起：运维实测 `GET /system/depts`（该控制器只有 `/tree`）被兜底处理器包成 `code=500`，
 * 路径不存在应是 404、方法不符应是 405——语义正确性纳入 M3。
 * 这里只钉住「状态码 + body code」的对应关系，避免以后有人往兜底里塞。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    @DisplayName("未匹配到 HandlerMapping（NoHandlerFoundException）→ 404")
    void noHandlerFound() {
        ResponseEntity<R<Void>> resp = handler.handleNotFound(
                new NoHandlerFoundException("GET", "/api/v1/system/depts", null));
        assertEquals(HttpStatus.NOT_FOUND, resp.getStatusCode());
        assertNotNull(resp.getBody());
        assertEquals(404, resp.getBody().getCode());
    }

    @Test
    @DisplayName("静态资源兜底后仍未命中（NoResourceFoundException，Boot 3.2+）→ 404")
    void noResourceFound() {
        ResponseEntity<R<Void>> resp = handler.handleNotFound(
                new NoResourceFoundException(org.springframework.http.HttpMethod.GET, "/api/v1/no/such/path"));
        assertEquals(HttpStatus.NOT_FOUND, resp.getStatusCode());
        assertNotNull(resp.getBody());
        assertEquals(404, resp.getBody().getCode());
    }

    @Test
    @DisplayName("请求方法不符 → 405（不是 500）")
    void methodNotSupported() {
        ResponseEntity<R<Void>> resp = handler.handleMethodNotSupported(
                new HttpRequestMethodNotSupportedException("GET"));
        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, resp.getStatusCode());
        assertNotNull(resp.getBody());
        assertEquals(405, resp.getBody().getCode());
    }

    @Test
    @DisplayName("405 必须带 Allow 头（RFC 7231），声明资源支持的方法")
    void methodNotSupportedCarriesAllowHeader() {
        ResponseEntity<R<Void>> resp = handler.handleMethodNotSupported(
                new HttpRequestMethodNotSupportedException("GET", java.util.List.of("POST")));
        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, resp.getStatusCode());
        assertEquals(405, resp.getBody().getCode());
        assertEquals(java.util.Set.of(HttpMethod.POST), resp.getHeaders().getAllow());
    }

    @Test
    @DisplayName("回归：越权仍 403")
    void accessDeniedStill403() {
        ResponseEntity<R<Void>> resp = handler.handleAccessDenied(
                new org.springframework.security.access.AccessDeniedException("denied"));
        assertEquals(HttpStatus.FORBIDDEN, resp.getStatusCode());
        assertEquals(403, resp.getBody().getCode());
    }

    @Test
    @DisplayName("回归：未认证仍 401")
    void authStill401() {
        ResponseEntity<R<Void>> resp = handler.handleAuth(
                new org.springframework.security.authentication.BadCredentialsException("no token"));
        assertEquals(HttpStatus.UNAUTHORIZED, resp.getStatusCode());
        assertEquals(401, resp.getBody().getCode());
    }

    @Test
    @DisplayName("业务异常：HTTP 200 + body.code（前端约定不变，归属越权口径不变）")
    void bizStaysHttp200WithBodyCode() {
        R<Object> r = handler.handleBiz(new BizException(404, "商机不存在或已删除"));
        assertEquals(404, r.getCode());
        assertEquals("商机不存在或已删除", r.getMsg());
        assertNull(r.getData(), "无 data 的业务失败应保持 data=null");
    }

    @Test
    @DisplayName("429 业务异常：HTTP 200 + body.code=429，且 data.retryAfter 透传（YC 传输口径）")
    void bizLockedCarriesRetryAfterInData() {
        R<Object> r = handler.handleBiz(
                new BizException(429, "请求过于频繁，请稍后再试", java.util.Map.of("retryAfter", 899L)));
        assertEquals(429, r.getCode());
        assertTrue(r.getData() instanceof java.util.Map, "data 应为对象");
        assertEquals(899L, ((java.util.Map<?, ?>) r.getData()).get("retryAfter"));
    }

    @Test
    @DisplayName("未预期异常 → 真 HTTP 500（不是 HTTP 200 + body.code=500），且不外泄堆栈/SQL")
    void unexpectedIsReal500() {
        ResponseEntity<R<Void>> resp = handler.handleOther(
                new RuntimeException("boom: select * from yc_sys_user where password=..."));
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, resp.getStatusCode());
        assertNotNull(resp.getBody());
        assertEquals(500, resp.getBody().getCode());
        String msg = resp.getBody().getMsg();
        assertFalse(msg.contains("select"), "body 不得带 SQL");
        assertFalse(msg.contains("boom"), "body 不得带原始异常信息");
        assertFalse(msg.contains("Exception"), "body 不得带堆栈/类名");
    }

    @Test
    @DisplayName("@Valid 校验失败 → 真 HTTP 400 + body.code=400（聚合字段消息）")
    void validIsReal400() throws Exception {
        BeanPropertyBindingResult br = new BeanPropertyBindingResult(new Object(), "form");
        br.addError(new FieldError("form", "name", "客户名称不能为空"));
        MethodParameter mp = new MethodParameter(
                GlobalExceptionHandlerTest.class.getDeclaredMethod("dummy", String.class), 0);
        ResponseEntity<R<Void>> resp = handler.handleValid(new MethodArgumentNotValidException(mp, br));
        assertEquals(HttpStatus.BAD_REQUEST, resp.getStatusCode());
        assertEquals(400, resp.getBody().getCode());
        assertEquals("客户名称不能为空", resp.getBody().getMsg());
    }

    @SuppressWarnings("unused")
    private void dummy(String name) {
    }
}
