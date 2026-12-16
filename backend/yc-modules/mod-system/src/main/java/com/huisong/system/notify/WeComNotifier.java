package com.huisong.system.notify;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

/**
 * 企业微信应用消息推送（通道，不是消息本体）。
 *
 * <p>设计：
 * <ul>
 *   <li>配置走环境变量（YC_WECOM_CORPID / YC_WECOM_AGENTID / YC_WECOM_SECRET），<b>不进数据库</b>；</li>
 *   <li>未配置时 {@link #enabled()} 为 false，调用方直接跳过，不报错；</li>
 *   <li>token 进程内缓存（有效期 7200s，提前 5 分钟刷新）；</li>
 *   <li>发送失败只记日志 —— 站内信已经落库，企微只是"锦上添花"。</li>
 * </ul>
 * </p>
 *
 * @author 技术线
 * @since 2026-12-10
 */
@Component
public class WeComNotifier {

    private static final Logger log = LoggerFactory.getLogger(WeComNotifier.class);

    private static final String TOKEN_URL = "https://qyapi.weixin.qq.com/cgi-bin/gettoken?corpid=%s&corpsecret=%s";
    private static final String SEND_URL = "https://qyapi.weixin.qq.com/cgi-bin/message/send?access_token=%s";

    @Value("${yc.wecom.corp-id:}")
    private String corpId;

    @Value("${yc.wecom.agent-id:}")
    private String agentId;

    @Value("${yc.wecom.secret:}")
    private String secret;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private String token;
    private Instant tokenExpireAt = Instant.EPOCH;

    public boolean enabled() {
        return StringUtils.hasText(corpId) && StringUtils.hasText(agentId) && StringUtils.hasText(secret);
    }

    /**
     * 发一张文本卡片。
     *
     * @param wecomUserId 企微成员 UserID
     * @param title       卡片标题
     * @param desc        卡片描述（换行用 \n）
     * @param url         点击跳转地址（可空）
     */
    public void sendCard(String wecomUserId, String title, String desc, String url) {
        if (!enabled() || !StringUtils.hasText(wecomUserId)) {
            return;
        }
        try {
            String tk = accessToken();
            if (tk == null) {
                return;
            }
            String body = objectMapper.writeValueAsString(java.util.Map.of(
                    "touser", wecomUserId,
                    "msgtype", "textcard",
                    "agentid", Integer.parseInt(agentId.trim()),
                    "textcard", java.util.Map.of(
                            "title", title,
                            "description", desc == null ? "" : desc,
                            "url", StringUtils.hasText(url) ? url : "http://localhost:8080",
                            "btntxt", "查看"
                    )
            ));
            HttpRequest req = HttpRequest.newBuilder(URI.create(String.format(SEND_URL, tk)))
                    .timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/json;charset=UTF-8")
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            JsonNode json = objectMapper.readTree(resp.body());
            if (json.path("errcode").asInt(-1) != 0) {
                log.warn("企微消息发送失败 touser={} errcode={} errmsg={}",
                        wecomUserId, json.path("errcode").asInt(), json.path("errmsg").asText());
            }
        } catch (Exception e) {
            log.warn("企微消息异常 touser={}：{}", wecomUserId, e.getMessage());
        }
    }

    private synchronized String accessToken() {
        if (token != null && Instant.now().isBefore(tokenExpireAt)) {
            return token;
        }
        try {
            HttpRequest req = HttpRequest.newBuilder(
                            URI.create(String.format(TOKEN_URL, corpId.trim(), secret.trim())))
                    .timeout(Duration.ofSeconds(8))
                    .GET()
                    .build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            JsonNode json = objectMapper.readTree(resp.body());
            if (json.path("errcode").asInt(-1) != 0) {
                log.warn("企微 gettoken 失败 errcode={} errmsg={}",
                        json.path("errcode").asInt(), json.path("errmsg").asText());
                return null;
            }
            token = json.path("access_token").asText();
            tokenExpireAt = Instant.now().plusSeconds(Math.max(60, json.path("expires_in").asLong(7200) - 300));
            return token;
        } catch (Exception e) {
            log.warn("企微 gettoken 异常：{}", e.getMessage());
            return null;
        }
    }
}
