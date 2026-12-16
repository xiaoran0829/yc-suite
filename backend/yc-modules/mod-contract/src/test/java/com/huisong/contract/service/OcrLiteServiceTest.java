package com.huisong.contract.service;

import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;
import java.util.Map;

import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * OCR-lite 自测：规则逻辑 + 本机 tesseract 端到端（离线）。
 *
 * @since 2026-10-07
 */
class OcrLiteServiceTest {

    private final OcrLiteService service = new OcrLiteService();

    @Test
    void extractFields_and_summary_and_risk_onFixedText() {
        String text = "Contract No: HT-2026-001\nParty A: Huisong Technology\nParty B: Acme Ltd\n"
                + "Amount: 120000 CNY\nPeriod: 2026-01-01 to 2026-12-31\nDate: 2026-01-01";
        Map<String, String> f = service.extractFields(text);
        assertNotNull(f.get("contractNo"), "编号应识别");
        assertNotNull(f.get("amount"), "金额应识别");
        assertNotNull(f.get("partyA"), "甲方应识别");
        String summary = service.summarize(f);
        assertTrue(summary.contains("HT-2026-001"), "简述应含编号");
        List<Map<String, Object>> risks = service.assessRisk(f, text);
        assertFalse(risks.isEmpty(), "风险清单非空");
        System.out.println("[OCR-lite][unit] fields=" + f);
        System.out.println("[OCR-lite][unit] summary=" + summary);
        System.out.println("[OCR-lite][unit] risks=" + risks);
    }

    @Test
    void ocrEndToEnd_onSyntheticImage() throws Exception {
        File img = File.createTempFile("ct-ocr-test-", ".png");
        BufferedImage bi = new BufferedImage(900, 260, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = bi.createGraphics();
        g.setColor(Color.WHITE); g.fillRect(0, 0, 900, 260);
        g.setColor(Color.BLACK);
        g.setFont(new Font("DejaVu Sans", Font.PLAIN, 28));
        g.drawString("Contract No: HT-2026-001", 20, 50);
        g.drawString("Party A: Huisong Technology", 20, 100);
        g.drawString("Party B: Acme Ltd", 20, 150);
        g.drawString("Amount: 120000 CNY   Date: 2026-01-01", 20, 200);
        g.dispose();
        ImageIO.write(bi, "png", img);

        Map<String, Object> out;
        try {
            out = service.analyze(img);
        } finally {
            img.delete();
        }
        System.out.println("[OCR-lite][e2e] result=" + out);
        Object ok = out.get("ok");
        if (Boolean.FALSE.equals(ok)) {
            // 本机无 tesseract 时跳过（CI 环境），仅保证逻辑层已测。
            System.out.println("[OCR-lite][e2e] tesseract 不可用，跳过端到端断言：" + out.get("error"));
            return;
        }
        String text = String.valueOf(out.get("text"));
        assertTrue(text.toUpperCase().contains("HT-2026-001"), "OCR 文本应含编号，实得=" + text);
        @SuppressWarnings("unchecked")
        Map<String, String> fields = (Map<String, String>) out.get("fields");
        assertNotNull(fields.get("contractNo"), "OCR 后编号抽取非空");
        assertTrue(String.valueOf(out.get("summary")).length() > 0, "简述非空");
    }
}
