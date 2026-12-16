package com.huisong.system.license;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 授权（license）校验。
 *
 * <p>三件事：<b>验签</b>（Ed25519，公钥内嵌）、<b>校验</b>（机器码 + 到期）、<b>降级</b>
 * （没有或无效时按社区版运行，不阻断启动）。</p>
 *
 * <p>文件格式（license.lic）：
 * <pre>{"payload":{...}, "sig":"base64(ed25519(canonical))"}</pre>
 * 签名串是 payload 的固定顺序拼接，不含 JSON 格式，故换序列化库不影响验签。</p>
 *
 * @author 技术线
 * @since 2026-12-10
 */
@Service
public class LicenseService {

    private static final Logger log = LoggerFactory.getLogger(LicenseService.class);

    /** 社区版上限（未授权时的可用人数） */
    public static final int COMMUNITY_MAX_USERS = 20;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** 公钥（与签发私钥成对；私钥只在签发方本地，不入库不入仓） */
    @Value("${yc.license.public-key:MCowBQYDK2VwAyEAz0IS+hApcu9Nf3hR+5smsDU0iQTUVKrB0EQ+W3jBN+k=}")
    private String publicKeyBase64;

    @Value("${yc.license.path:./license.lic}")
    private String licensePath;

    private volatile LicensePayload payload;
    /** 是否由 evaluate()（上传/内存授权）设置过；用于避免 refresh 因文件不存在把它清掉 */
    private volatile boolean manualLoaded;
    private volatile String invalidReason = "未安装授权文件";
    private volatile long lastModified;
    private volatile long lastChecked;

    @PostConstruct
    public void load() {
        refresh(true);
    }

    /** 读文件并校验；文件未变则用缓存（60s 内不重复读盘） */
    public synchronized void refresh(boolean force) {
        if (!force && System.currentTimeMillis() - lastChecked < 60_000) {
            return;
        }
        lastChecked = System.currentTimeMillis();
        Path path = Path.of(licensePath);
        if (!Files.exists(path)) {
            // 通过接口校验过的授权（内存态）不被"文件不存在"覆盖
            if (!manualLoaded) {
                payload = null;
                invalidReason = "未安装授权文件（社区版）";
            }
            return;
        }
        try {
            long mtime = Files.getLastModifiedTime(path).toMillis();
            if (!force && payload != null && mtime == lastModified) {
                return;
            }
            lastModified = mtime;
            String text = Files.readString(path, StandardCharsets.UTF_8);
            evaluate(text);
        } catch (Exception e) {
            payload = null;
            invalidReason = "授权文件读取失败：" + e.getMessage();
            log.warn("license 读取失败：{}", e.getMessage());
        }
    }

    /**
     * 校验一段 license 文本（供上传接口与本地读取共用）。
     *
     * @throws IllegalArgumentException 校验失败时带原因
     */
    public LicensePayload evaluate(String text) {
        try {
            JsonNode root = MAPPER.readTree(text);
            JsonNode node = root.path("payload");
            String sig = root.path("sig").asText("");
            if (node.isMissingNode() || sig.isBlank()) {
                throw new IllegalArgumentException("授权文件格式不正确");
            }
            LicensePayload p = MAPPER.treeToValue(node, LicensePayload.class);

            // 1) 验签
            if (!verify(p.canonical(), sig)) {
                throw new IllegalArgumentException("授权签名无效（文件被修改或来自其他渠道）");
            }
            // 2) 机器绑定
            String machine = MachineCode.current();
            if (p.getFingerprint() != null && !p.getFingerprint().isBlank()
                    && !p.getFingerprint().equals(machine)) {
                throw new IllegalArgumentException("授权绑定机器码不匹配：本机 " + machine);
            }
            // 3) 到期
            if (p.getExpireAt() != null && !p.getExpireAt().isBlank()) {
                LocalDate expire = LocalDate.parse(p.getExpireAt());
                if (expire.isBefore(LocalDate.now())) {
                    throw new IllegalArgumentException("授权已于 " + expire + " 到期");
                }
            }
            payload = p;
            manualLoaded = true;
            invalidReason = null;
            log.info("license 校验通过：客户={} 版本={} 到期={} 用户上限={}",
                    p.getCustomerName(), p.getEdition(), p.getExpireAt(), p.getMaxUsers());
            return p;
        } catch (IllegalArgumentException e) {
            payload = null;
            invalidReason = e.getMessage();
            throw e;
        } catch (Exception e) {
            payload = null;
            invalidReason = "授权解析失败：" + e.getMessage();
            throw new IllegalArgumentException(invalidReason);
        }
    }

    private boolean verify(String data, String sigBase64) {
        try {
            byte[] keyBytes = Base64.getDecoder().decode(publicKeyBase64.replaceAll("\\s", ""));
            PublicKey key = KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(keyBytes));
            Signature verifier = Signature.getInstance("Ed25519");
            verifier.initVerify(key);
            verifier.update(data.getBytes(StandardCharsets.UTF_8));
            return verifier.verify(Base64.getDecoder().decode(sigBase64));
        } catch (Exception e) {
            log.warn("验签异常：{}", e.getMessage());
            return false;
        }
    }

    // ---------- 对外查询 ----------

    public boolean isLicensed() {
        refresh(false);
        return payload != null;
    }

    public String edition() {
        refresh(false);
        return payload == null ? "community" : payload.getEdition();
    }

    /** 当前允许的最大用户数（0 视为不限） */
    public int maxUsers() {
        refresh(false);
        return payload == null ? COMMUNITY_MAX_USERS : payload.getMaxUsers();
    }

    /** 是否具备某功能位（社区版一律没有） */
    public boolean hasFeature(String feature) {
        refresh(false);
        return payload != null && payload.getFeatures() != null
                && payload.getFeatures().contains(feature);
    }

    /** 状态（管理页与前端展示用） */
    public Map<String, Object> status() {
        refresh(false);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("machineCode", MachineCode.current());
        m.put("licensed", payload != null);
        m.put("edition", edition());
        m.put("valid", payload != null);
        m.put("reason", payload == null ? invalidReason : "授权有效");
        m.put("maxUsers", maxUsers());
        List<String> features = new ArrayList<>();
        if (payload != null && payload.getFeatures() != null) {
            features.addAll(payload.getFeatures());
        }
        m.put("features", features);
        if (payload != null) {
            m.put("customerId", payload.getCustomerId());
            m.put("customerName", payload.getCustomerName());
            m.put("expireAt", payload.getExpireAt());
        }
        return m;
    }
}
