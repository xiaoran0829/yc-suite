package com.huisong.system.log;

import com.huisong.framework.log.OperLog;
import com.huisong.framework.security.SecurityUtils;
import com.huisong.system.entity.SysOperLog;
import com.huisong.system.mapper.SysOperLogMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 操作日志切面。
 *
 * <p>设计取舍：
 * <ul>
 *   <li><b>不异步</b>：一条 insert 通常 &lt;1ms，异步反而要引入线程池与丢失风险；</li>
 *   <li><b>不阻断业务</b>：写日志失败只 warn，绝不因日志把业务打回；</li>
 *   <li><b>参数截断</b>：入参 JSON 截 500 字，文件类参数不序列化（只记文件名）。</li>
 * </ul>
 * </p>
 *
 * @author 技术线
 * @since 2026-12-10
 */
@Aspect
@Component
public class OperLogAspect {

    private static final Logger log = LoggerFactory.getLogger(OperLogAspect.class);

    private static final int PARAMS_MAX = 500;

    private static final com.fasterxml.jackson.databind.ObjectMapper JSON =
            new com.fasterxml.jackson.databind.ObjectMapper();

    private final SysOperLogMapper operLogMapper;

    private final com.huisong.system.mapper.SysUserMapper userMapper;

    public OperLogAspect(SysOperLogMapper operLogMapper,
                         com.huisong.system.mapper.SysUserMapper userMapper) {
        this.operLogMapper = operLogMapper;
        this.userMapper = userMapper;
    }

    @Around("@annotation(annotation)")
    public Object around(ProceedingJoinPoint pjp, OperLog annotation) throws Throwable {
        long start = System.currentTimeMillis();
        int status = 1;
        try {
            return pjp.proceed();
        } catch (Throwable e) {
            status = 0;
            throw e;
        } finally {
            try {
                save(pjp, annotation, status, System.currentTimeMillis() - start);
            } catch (Exception e) {
                log.warn("操作日志写入失败（不影响业务）：{}", e.getMessage());
            }
        }
    }

    private void save(ProceedingJoinPoint pjp, OperLog annotation, int status, long cost) {
        SysOperLog row = new SysOperLog();
        row.setTitle(annotation.title());
        row.setBusinessType(annotation.businessType());
        row.setMethod(pjp.getSignature().getDeclaringType().getSimpleName() + "." + pjp.getSignature().getName());
        Long uid = SecurityUtils.currentUserId();
        row.setOperId(uid);
        row.setOperName(resolveOperName(uid));
        row.setRequestUrl(currentUrl());
        row.setParams(argsToString(pjp.getArgs()));
        row.setStatus(status);
        row.setCostMs(cost);
        row.setOperTime(LocalDateTime.now());
        operLogMapper.insert(row);
    }

    /** 审计要能看懂是谁做的：存姓名，查不到才退回 ID */
    private String resolveOperName(Long uid) {
        if (uid == null) {
            return "匿名";
        }
        try {
            com.huisong.system.entity.SysUser u = userMapper.selectById(uid);
            if (u != null) {
                return u.getNickname() != null && !u.getNickname().isBlank()
                        ? u.getNickname() : u.getUsername();
            }
        } catch (Exception ignored) {
            // 查不到就退回 ID
        }
        return "ID:" + uid;
    }

    private String currentUrl() {
        ServletRequestAttributes attrs =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            return "";
        }
        HttpServletRequest req = attrs.getRequest();
        return req.getMethod() + " " + req.getRequestURI();
    }

    private String argsToString(Object[] args) {
        if (args == null || args.length == 0) {
            return "";
        }
        String s = Arrays.stream(args).map(this::one).collect(Collectors.joining(", "));
        return s.length() > PARAMS_MAX ? s.substring(0, PARAMS_MAX) + "…" : s;
    }

    private String one(Object a) {
        if (a == null) {
            return "null";
        }
        if (a instanceof MultipartFile f) {
            return "file(" + f.getOriginalFilename() + "," + f.getSize() + "B)";
        }
        if (a instanceof CharSequence || a instanceof Number || a instanceof Boolean) {
            return String.valueOf(a);
        }
        if (a instanceof java.util.Collection<?> c) {
            return "list[" + c.size() + "]";
        }
        // record 与普通 Bean：用 Jackson 输出字段值，
        // 否则审计日志里只能看到类名（StockInForm），等于没记参数
        try {
            String json = JSON.writeValueAsString(a);
            return json.length() > 300 ? json.substring(0, 300) + "…" : json;
        } catch (Exception e) {
            return a.getClass().getSimpleName();
        }
    }
}
