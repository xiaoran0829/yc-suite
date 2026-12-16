package com.huisong.framework.handler;

import com.huisong.common.core.R;
import com.huisong.common.exception.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * 全局异常处理。
 *
 * 原则：业务异常按 BizException 的 code 返回、HTTP 仍 200（前端约定）；参数校验 400；
 * 未登录 401、越权 403、路由不存在 404、方法不符 405（都回真状态码 + JSON 体）；
 * 其余未预期异常回**真 HTTP 500**（body.code=500），并且**只在服务端记堆栈**，不回传给前端（安全要求）。
 *
 * @author 老周
 * @since 2026-10-06
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BizException.class)
    public R<Object> handleBiz(BizException e) {
        // 业务异常属于预期内，warn 级别就够，别打堆栈
        log.warn("业务异常 code={} msg={}", e.getCode(), e.getMessage());
        // 带 data 的业务失败（如 429 的 retryAfter）透传到 body.data，其余保持 data=null
        return e.getData() == null
                ? R.<Object>fail(e.getCode(), e.getMessage())
                : R.fail(e.getCode(), e.getMessage(), e.getData());
    }

    /**
     * 鉴权失败（@PreAuthorize 不通过）必须回 HTTP 403。
     *
     * 注意：这类异常是方法调用时抛的 RuntimeException，会被下面 Exception 的兜底处理器接住
     * 而返回 HTTP 200 + body code=500——联调时实测过“越权接口返回 200”，前端按状态码判断会误判成功。
     * 所以必须在这里显式拦下并给回真状态码。
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<R<Void>> handleAccessDenied(AccessDeniedException e) {
        log.warn("越权访问：{}", e.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(R.fail(403, "无权限访问"));
    }

    /** 认证失败（未登录 / token 无效）：回 HTTP 401 */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<R<Void>> handleAuth(AuthenticationException e) {
        log.warn("认证失败：{}", e.getMessage());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(R.fail(401, "未登录或登录已过期"));
    }

    /**
     * 路由不存在：必须回 HTTP 404。
     *
     * 注意：这类异常是框架在分发阶段抛的，兜底 Exception 处理器会先接住包成 code=500，
     * 运维实测过“/system/depts 打成了 500”，语义不对——路径不存在就是 404。
     * 两种来源都拦：NoHandlerFoundException（未匹配到 HandlerMapping）
     * 与 NoResourceFoundException（静态资源处理器兜底后仍未命中，Boot 3.2 起）。
     */
    @ExceptionHandler({NoHandlerFoundException.class, NoResourceFoundException.class})
    public ResponseEntity<R<Void>> handleNotFound(Exception e) {
        log.warn("路由不存在：{}", e.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(R.fail(404, "接口不存在"));
    }

    /**
     * 请求方法不符（如 GET 打只支持 POST 的接口）：回 HTTP 405，别混进 500。
     *
     * nit（收口）：按 RFC 7231，405 响应**必须**带 `Allow` 头声明该资源支持的方法；
     * 之前只给状态码，探测端拿不到可用方法。这里从异常里取回 supportedHttpMethods 填上。
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<R<Void>> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        log.warn("请求方法不支持：{}", e.getMessage());
        HttpHeaders headers = new HttpHeaders();
        Set<HttpMethod> supported = e.getSupportedHttpMethods();
        if (supported != null && !supported.isEmpty()) {
            headers.setAllow(supported);
        }
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).headers(headers).body(R.fail(405, "请求方法不支持"));
    }

    /**
     * @Valid 校验失败（RequestBody 场景）：回真 HTTP 400（与参数绑定同为请求侧错误）。
     * 注意：仅"请求体校验"走这里；业务规则失败仍走 BizException（HTTP 200 + body.code）。
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<R<Void>> handleValid(MethodArgumentNotValidException e) {
        String msg = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("；"));
        log.warn("参数校验失败：{}", msg);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(R.fail(400, msg));
    }

    /** 表单/查询参数绑定失败 */
    @ExceptionHandler(BindException.class)
    public R<Void> handleBind(BindException e) {
        String msg = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("；"));
        return R.fail(400, msg);
    }

    /**
     * 未预期异常：回**真 HTTP 500**（此前是 HTTP 200 + body.code=500，前端按状态码判断会误判成功）。
     * body 仍为 `R.fail(500, …)`，且**只回通用文案**——堆栈/SQL/凭据只在服务端日志，不外泄。
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<R<Void>> handleOther(Exception e) {
        log.error("系统异常", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(R.fail(500, "系统繁忙，请稍后重试"));
    }
}
