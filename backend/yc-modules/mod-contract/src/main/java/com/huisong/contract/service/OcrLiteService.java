package com.huisong.contract.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 合同 OCR-lite（演示级）。
 *
 * 只用本机 tesseract（离线、零密钥、不计费），不落库、不联网、无迁移。
 * 输出：原文文本 + 规则抽取字段 + 模板简述 + 规则风险清单。
 * 识别准确率有限，定位为演示/辅助，正式版另案（PaddleOCR 服务化）。
 *
 * @since 2026-10-07
 */
@Service
public class OcrLiteService {

    private static final Logger log = LoggerFactory.getLogger(OcrLiteService.class);

    @Value("${yc.ocr.tesseract-bin:tesseract}")
    private String tesseractBin = "tesseract";

    @Value("${yc.ocr.lang:chi_sim+eng}")
    private String lang = "chi_sim+eng";

    @Value("${yc.ocr.timeout-sec:60}")
    private int timeoutSec = 60;

    @Value("${yc.ocr.pdf-dpi:200}")
    private int pdfDpi = 200;

    @Value("${yc.ocr.pdf-max-pages:3}")
    private int pdfMaxPages = 3;

    /** OCR + 抽取 + 简述 + 风险。 */
    public Map<String, Object> analyze(File file) {
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        String text;
        try {
            text = runOcr(file);
        } catch (Exception e) {
            log.warn("OCR-lite 识别失败: {}", e.toString());
            out.put("engine", "tesseract");
            out.put("ok", false);
            out.put("error", e.getMessage());
            return out;
        }
        out.put("engine", "tesseract");out.put("lang", lang);out.put("ok", true);
        out.put("text", text);
        Map<String, String> fields = extractFields(text);
        out.put("fields", fields);
        out.put("summary", summarize(fields));
        out.put("risks", assessRisk(fields, text));
        return out;
    }

    /** 统一入口：图片直识；PDF 先光栅化（pdftoppm）再逐页识别。 */
    protected String runOcr(File file) throws Exception {
        String name = file.getName().toLowerCase();
        if (name.endsWith(".pdf")) {
            return runPdf(file);
        }
        return runTesseract(file);
    }

    /** PDF → 前 N 页 PNG → 逐页 tesseract（离线，零密钥）。 */
    protected String runPdf(File pdf) throws Exception {
        File dir = Files.createTempDirectory("ct-ocr-pdf").toFile();
        try {
            ProcessBuilder pb = new ProcessBuilder("pdftoppm", "-r", String.valueOf(pdfDpi), "-png",
                    "-f", "1", "-l", String.valueOf(pdfMaxPages), pdf.getAbsolutePath(), new File(dir, "p").getAbsolutePath());
            pb.redirectErrorStream(true);
            Process p = pb.start();
            StringBuilder err = new StringBuilder();
            try (java.io.BufferedReader r = new java.io.BufferedReader(
                    new java.io.InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String l; while ((l = r.readLine()) != null) { err.append(l).append('\n'); }
            }
            if (!p.waitFor(timeoutSec, TimeUnit.SECONDS)) { p.destroyForcibly(); throw new IllegalStateException("PDF 光栅化超时"); }
            if (p.exitValue() != 0) { throw new IllegalStateException("pdftoppm 失败(" + p.exitValue() + "): " + err); }
            File[] pngs = dir.listFiles((d, f) -> f.toLowerCase().endsWith(".png"));
            if (pngs == null || pngs.length == 0) { throw new IllegalStateException("PDF 未产出页面图"); }
            Arrays.sort(pngs);
            StringBuilder all = new StringBuilder();
            for (File png : pngs) { all.append(runTesseract(png)).append('\n'); }
            return all.toString();
        } finally {
            File[] fs = dir.listFiles();
            if (fs != null) { for (File f : fs) { f.delete(); } }
            dir.delete();
        }
    }

    /** 调用本机 tesseract，图片 → 文本（stdout）。 */
    protected String runTesseract(File file) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(tesseractBin, file.getAbsolutePath(), "stdout", "-l", lang);
        pb.redirectErrorStream(false);
        Process p = pb.start();
        StringBuilder sb = new StringBuilder();
        StringBuilder err = new StringBuilder();
        Thread to = new Thread(() -> {
            try (java.io.BufferedReader r = new java.io.BufferedReader(
                    new java.io.InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String l; while ((l = r.readLine()) != null) { sb.append(l).append('\n'); }
            } catch (Exception ignore) { /* noop */ }
        });
        Thread te = new Thread(() -> {
            try (java.io.BufferedReader r = new java.io.BufferedReader(
                    new java.io.InputStreamReader(p.getErrorStream(), StandardCharsets.UTF_8))) {
                String l; while ((l = r.readLine()) != null) { err.append(l).append('\n'); }
            } catch (Exception ignore) { /* noop */ }
        });
        to.start(); te.start();
        boolean done = p.waitFor(timeoutSec, TimeUnit.SECONDS);
        if (!done) { p.destroyForcibly(); to.join(1000); te.join(1000); throw new IllegalStateException("OCR 超时(" + timeoutSec + "s)"); }
        to.join(3000); te.join(3000);
        if (err.length() > 0) { log.debug("tesseract stderr: {}", err); }
        return sb.toString();
    }

    /** 规则抽取（中英标签兼容）。 */
    public Map<String, String> extractFields(String text) {
        Map<String, String> f = new LinkedHashMap<String, String>();
        put(f, "partyA", find(text, "(?:甲方|委托方|Party\\s*A)\\s*[:：]?\\s*([^\\n，,;；]{2,40})"));
        put(f, "partyB", find(text, "(?:乙方|受托方|Party\\s*B)\\s*[:：]?\\s*([^\\n，,;；]{2,40})"));
        put(f, "contractNo", find(text, "(?:合同编号|编号|Contract\\s*No\\.?)\\s*[:：]?\\s*([A-Za-z0-9\\-_/]{4,40})"));
        put(f, "amount", find(text, "(?:合同金额|金额|总价|价款|Amount)\\s*[:：]?\\s*([0-9][0-9,，\\.]{0,18})"));
        put(f, "signDate", find(text, "(?:签署日期|签订日期|签署日|签订日|Date)\\s*[:：]?\\s*([0-9]{4}\\s*[-/年.]\\s*[0-9]{1,2}(?:\\s*[-/月.]\\s*[0-9]{1,2})?)"));
        put(f, "period", find(text, "(?:合同期限|服务期限|有效期|期限|Period)\\s*[:：]?\\s*([^\\n]{1,40})"));
        return f;
    }

    private static void put(Map<String, String> m, String k, String v) { if (v != null && !v.isBlank()) { m.put(k, v.trim()); } }

    private String find(String text, String re) {
        Matcher m = Pattern.compile(re, Pattern.CASE_INSENSITIVE | Pattern.MULTILINE).matcher(text);
        return m.find() ? m.group(1).trim() : null;
    }

    /** 模板简述。 */
    public String summarize(Map<String, String> f) {
        StringBuilder sb = new StringBuilder();
        sb.append("本合同");
        if (f.containsKey("partyA")) { sb.append("由「").append(f.get("partyA")).append("」"); }
        if (f.containsKey("partyB")) { sb.append(f.containsKey("partyA") ? "与「" : "由「").append(f.get("partyB")).append("」"); }
        if (f.containsKey("partyA") || f.containsKey("partyB")) { sb.append("签订"); }
        if (f.containsKey("contractNo")) { sb.append("，编号 ").append(f.get("contractNo")); }
        if (f.containsKey("amount")) { sb.append("，金额 ").append(f.get("amount")); }
        if (f.containsKey("period")) { sb.append("，期限 ").append(f.get("period")); }
        if (f.containsKey("signDate")) { sb.append("，签署日 ").append(f.get("signDate")); }
        sb.append("。");
        if (!f.containsKey("amount") && !f.containsKey("period")) { sb.append("（关键要素识别不足，建议人工核对并修正。）"); }
        return sb.toString();
    }

    /** 规则风险打分（命中即提示，不阻断）。 */
    public List<Map<String, Object>> assessRisk(Map<String, String> f, String text) {
        List<Map<String, Object>> risks = new ArrayList<Map<String, Object>>();
        String[] mustHave = {"付款方式", "违约责任", "争议解决", "保密", "期限", "金额"};
        for (String kw : mustHave) {
            if (text == null || !text.contains(kw)) { risks.add(risk("MISSING_CLAUSE", "中", "缺少关键条款：" + kw)); }
        }
        String amt = f.get("amount");
        if (amt == null) { risks.add(risk("AMOUNT_MISSING", "中", "未识别到合同金额")); }
        else {
            String digits = amt.replaceAll("[^0-9]", "");
            if (digits.isEmpty() || "0".equals(digits)) { risks.add(risk("AMOUNT_ZERO", "高", "金额为 0 或异常：" + amt)); }
        }
        String period = f.get("period");
        if (period == null) { risks.add(risk("PERIOD_MISSING", "中", "未识别到合同期限")); }
        if (f.get("partyA") == null || f.get("partyB") == null) { risks.add(risk("PARTY_MISSING", "高", "甲乙方主体信息缺失")); }
        return risks;
    }

    private static Map<String, Object> risk(String code, String level, String message) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("code", code); m.put("level", level); m.put("message", message);
        return m;
    }
}
