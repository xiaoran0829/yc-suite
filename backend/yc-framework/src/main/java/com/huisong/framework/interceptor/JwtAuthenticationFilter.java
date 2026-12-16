package com.huisong.framework.interceptor;

import com.huisong.common.constant.CommonConstants;
import com.huisong.common.security.JwtUtil;
import com.huisong.common.security.TenantContext;
import com.huisong.framework.security.TokenStore;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * JWT 认证过滤器。
 *
 * 从请求头取 token → 校验 → 塞进 SecurityContext。校验不过就放行到后续
 * 由 Security 拦成 401，这里不直接写响应，保持单一出口。
 *
 * <p>2026-12-14 补的三道校验（之前只验签名和过期，token 签出去就撤不回来）：</p>
 * <ol>
 *   <li>typ 必须是 access —— 否则可以拿 7 天有效期的 refresh token 当 access 调接口；</li>
 *   <li>jti 不在黑名单 —— 登出/改密后立刻失效；</li>
 *   <li>签发时间未被「按用户踢出」覆盖 —— 离职、手机丢失可强制下线。</li>
 * </ol>
 * <p>顺序上先做便宜的本地校验（typ），再查 Redis，避免每个请求都打缓存。</p>
 *
 * @author 老周
 * @since 2026-10-07
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final TokenStore tokenStore;

    public JwtAuthenticationFilter(JwtUtil jwtUtil, TokenStore tokenStore) {
        this.jwtUtil = jwtUtil;
        this.tokenStore = tokenStore;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        try {
            String header = request.getHeader(CommonConstants.HEADER_AUTHORIZATION);
            if (header != null && header.startsWith(CommonConstants.TOKEN_PREFIX)) {
                String token = header.substring(CommonConstants.TOKEN_PREFIX.length());
                Claims claims = jwtUtil.parse(token);
                if (claims != null && isUsable(claims)) {
                    Long userId = jwtUtil.getUserId(claims);
                    var authentication = new UsernamePasswordAuthenticationToken(
                            userId, null, AuthorityUtils.NO_AUTHORITIES);
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                    TenantContext.set(jwtUtil.getTenantId(claims));
                    TenantContext.setPlatformAdmin(jwtUtil.isPlatformAdmin(claims));
                }
            }
            chain.doFilter(request, response);
        } finally {
            // 线程池复用，必须清掉租户上下文，避免串租户
            TenantContext.clear();
        }
    }

    /** 令牌是否仍然可用（类型正确、未拉黑、未被踢出） */
    private boolean isUsable(Claims claims) {
        String typ = jwtUtil.getType(claims);
        if (typ != null && !JwtUtil.TYP_ACCESS.equals(typ)) {
            // 老 token 没有 typ，为兼容保留放行；新签发的 refresh 一定带 typ=refresh，会被挡在这里
            return false;
        }
        String jti = jwtUtil.getJti(claims);
        if (tokenStore.isRevoked(jti)) {
            return false;
        }
        Long userId = jwtUtil.getUserId(claims);
        return !tokenStore.kickedBefore(userId, jwtUtil.getIssuedAtSeconds(claims));
    }
}
