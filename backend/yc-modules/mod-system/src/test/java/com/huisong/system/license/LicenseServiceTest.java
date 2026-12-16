package com.huisong.system.license;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 授权校验单测：签发自洽，不依赖外部文件。
 *
 * <p>覆盖：验签通过 / 篡改失败 / 过期失败 / 机器码不匹配失败 / 无文件降级社区版。</p>
 *
 * @author 技术线
 * @since 2026-12-10
 */
class LicenseServiceTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private KeyPair newKeyPair() throws Exception {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("Ed25519");
        return gen.generateKeyPair();
    }

    private LicenseService serviceBoundTo(KeyPair pair, String path) {
        LicenseService svc = new LicenseService();
        ReflectionTestUtils.setField(svc, "publicKeyBase64",
                Base64.getEncoder().encodeToString(pair.getPublic().getEncoded()));
        ReflectionTestUtils.setField(svc, "licensePath", path);
        return svc;
    }

    private String licenseText(KeyPair pair, LicensePayload p) throws Exception {
        Signature signer = Signature.getInstance("Ed25519");
        signer.initSign(pair.getPrivate());
        signer.update(p.canonical().getBytes(StandardCharsets.UTF_8));
        String sig = Base64.getEncoder().encodeToString(signer.sign());
        return MAPPER.writeValueAsString(Map.of("payload", p, "sig", sig));
    }

    private LicensePayload payload(String fingerprint, String expireAt) {
        LicensePayload p = new LicensePayload();
        p.setCustomerId("C-1");
        p.setCustomerName("测试客户");
        p.setEdition("enterprise");
        p.setExpireAt(expireAt);
        p.setMaxUsers(50);
        p.setFeatures(List.of("msg", "export"));
        p.setFingerprint(fingerprint);
        return p;
    }

    @Test
    void verifyOk() throws Exception {
        KeyPair pair = newKeyPair();
        LicenseService svc = serviceBoundTo(pair, "/tmp/nonexistent-yc.lic");
        String text = licenseText(pair, payload(MachineCode.current(), LocalDate.now().plusYears(1).toString()));
        LicensePayload p = svc.evaluate(text);
        assertEquals("测试客户", p.getCustomerName());
        assertEquals(50, svc.maxUsers());
        assertTrue(svc.hasFeature("msg"));
        assertFalse(svc.hasFeature("erp"));
    }

    @Test
    void tamperedFails() throws Exception {
        KeyPair pair = newKeyPair();
        LicenseService svc = serviceBoundTo(pair, "/tmp/nonexistent-yc.lic");
        String text = licenseText(pair, payload(MachineCode.current(), LocalDate.now().plusYears(1).toString()))
                .replace("测试客户", "别人家");
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> svc.evaluate(text));
        assertTrue(e.getMessage().contains("签名"));
    }

    @Test
    void expiredFails() throws Exception {
        KeyPair pair = newKeyPair();
        LicenseService svc = serviceBoundTo(pair, "/tmp/nonexistent-yc.lic");
        String text = licenseText(pair, payload(MachineCode.current(), "2020-01-01"));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> svc.evaluate(text));
        assertTrue(e.getMessage().contains("到期"));
    }

    @Test
    void fingerprintMismatchFails() throws Exception {
        KeyPair pair = newKeyPair();
        LicenseService svc = serviceBoundTo(pair, "/tmp/nonexistent-yc.lic");
        String text = licenseText(pair, payload("0000-0000-0000-0000", LocalDate.now().plusYears(1).toString()));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> svc.evaluate(text));
        assertTrue(e.getMessage().contains("机器码"));
    }

    @Test
    void missingFileFallsBackToCommunity() {
        KeyPair pair;
        try {
            pair = newKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        LicenseService svc = serviceBoundTo(pair, "/tmp/definitely-not-here.lic");
        svc.load();
        assertFalse(svc.isLicensed());
        assertEquals("community", svc.edition());
        assertEquals(LicenseService.COMMUNITY_MAX_USERS, svc.maxUsers());
    }

    @Test
    void machineCodeFormat() {
        String code = MachineCode.current();
        assertTrue(code.matches("[0-9A-F]{4}(-[0-9A-F]{4}){3}"), "机器码格式：" + code);
    }
}
