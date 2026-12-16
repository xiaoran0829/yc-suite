package com.huisong.system.service.impl;

import com.huisong.system.service.MessagePushService;
import com.huisong.system.service.SysConfigService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/**
 * 外部消息推送实现（企业微信群机器人）。
 *
 * <p>推送不在主链路上：站内信先落库，外部推送失败只记日志，
 * 不影响审批/合同等业务。</p>
 *
 * @author 技术线
 * @since 2026-12-15
 */
@Service
public class MessagePushServiceImpl implements MessagePushService {

    private static final Logger log = LoggerFactory.getLogger(MessagePushServiceImpl.class);

    private final SysConfigService configService;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    public MessagePushServiceImpl(SysConfigService configService) {
        this.configService = configService;
    }

    @Override
    public void push(Long userId, String title, String content) {
        try {
            if (!configService.getBool("msg.push.enabled")) {
                return;
            }
            String webhook = configService.get("msg.push.wecom.webhook", "");
            if (!StringUtils.hasText(webhook)) {
                return;
            }
            String text = (title == null ? "" : title)
                    + (StringUtils.hasText(content) ? "\n" + content : "");
            // 异步发送，不阻塞业务线程
            CompletableFuture.runAsync(() -> sendWecomText(webhook, text));
        } catch (Exception e) {
            log.warn("消息推送失败：{}", e.getMessage());
        }
    }

    @Override
    public String test(String webhook) {
        if (!StringUtils.hasText(webhook)) {
            return "未填写 Webhook 地址";
        }
        boolean ok = sendWecomText(webhook, "【慧淞协同】推送测试成功，这是一条来自系统设置页的测试消息。");
        return ok ? "推送成功，请到企微群查看" : "推送失败，请检查 Webhook 地址是否正确";
    }

    @Override
    public boolean sendWecomText(String webhook, String content) {
        try {
            String body = "{\"msgtype\":\"text\",\"text\":{\"content\":\""
                    + escape(content) + "\"}}";
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(webhook))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            boolean ok = resp.statusCode() == 200;
            if (!ok) {
                log.warn("企微推送返回 {}：{}", resp.statusCode(), resp.body());
            }
            return ok;
        } catch (Exception e) {
            log.warn("企微推送异常：{}", e.getMessage());
            return false;
        }
    }

    private String escape(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "");
    }
}
