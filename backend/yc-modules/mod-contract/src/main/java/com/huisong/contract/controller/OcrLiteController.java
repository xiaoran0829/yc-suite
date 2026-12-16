package com.huisong.contract.controller;

import com.huisong.common.core.R;
import com.huisong.contract.service.OcrLiteService;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.util.Map;

/**
 * 合同 OCR-lite（演示级）接口。
 *
 * 上传合同图片 → 本机离线识别 → 返回 {text, fields, summary, risks}。
 * 只读：不落库、无迁移；正式版（PaddleOCR 服务化）另案。
 *
 * @since 2026-10-07
 */
@RestController
@RequestMapping("/api/v1/ct/contracts")
public class OcrLiteController {

    private final OcrLiteService ocrLiteService;

    public OcrLiteController(OcrLiteService ocrLiteService) {
        this.ocrLiteService = ocrLiteService;
    }

    @PostMapping(value = "/ocr-lite", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("@ss.hasPermi('ct:contract:add')")
    public R<Map<String, Object>> ocrLite(@RequestParam("file") MultipartFile file) throws Exception {
        if (file == null || file.isEmpty()) {
            return R.fail("文件为空");
        }
        String name = file.getOriginalFilename() == null ? "upload" : file.getOriginalFilename();
        String ext = name.contains(".") ? name.substring(name.lastIndexOf('.')) : ".png";
        File tmp = File.createTempFile("ct-ocr-", ext);
        try {
            file.transferTo(tmp);
            return R.ok(ocrLiteService.analyze(tmp));
        } finally {
            if (tmp.exists() && !tmp.delete()) { tmp.deleteOnExit(); }
        }
    }
}
