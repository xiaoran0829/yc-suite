package com.huisong.system.controller;

import com.huisong.common.core.R;
import com.huisong.system.entity.SysAttachment;
import com.huisong.system.service.AttachmentService;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 附件接口（附件能力补齐，B1 用章签章前置）。
 *
 * 契约见 API-CONTRACT.md §4.5：{@code /api/v1/sys/attachments/upload}、{@code .../{id}/download}。
 * 全部需登录（SecurityConfig 默认 authenticated）；下载只做登录态校验，不匿名公开。
 *
 * @author 老周
 * @since 2026-10-07
 */
@RestController
@RequestMapping("/api/v1/sys/attachments")
public class AttachmentController {

    private final AttachmentService attachmentService;
    /** 仅用于判断「是否超管」（超管可读他人附件） */
    private final com.huisong.framework.security.PermissionProvider permissionProvider;

    public AttachmentController(AttachmentService attachmentService,
                                com.huisong.framework.security.PermissionProvider permissionProvider) {
        this.attachmentService = attachmentService;
        this.permissionProvider = permissionProvider;
    }

    /** 上传附件（multipart）。bizType/bizId 可空（先传后挂）。 */
    @PostMapping("/upload")
    public R<SysAttachment> upload(@RequestParam("file") MultipartFile file,
                                   @RequestParam(value = "bizType", required = false) String bizType,
                                   @RequestParam(value = "bizId", required = false) Long bizId) {
        return R.ok(attachmentService.upload(file, bizType, bizId));
    }

    /**
     * 按业务挂件列出附件（同样做归属过滤：只返回自己的，超管返回全部）。
     *
     * <p>列表也要过滤——否则能枚举出别人的附件元数据（文件名、大小、业务归属）。</p>
     */
    /**
     * 按业务列附件（POST 版）。
     *
     * <p>为什么不用 GET：GET /attachments?bizType&bizId 经过 nginx → frp → Tomcat
     * 这一串转发后会被 301 到带斜杠的绝对地址（http://yc.huisong.local/...），
     * 前端在 https 下直接被 mixed-content 拦掉。改成 POST + JSON 彻底绕开 URL 重写。</p>
     */
    @PostMapping("/query")
    public R<List<SysAttachment>> query(@RequestBody java.util.Map<String, Object> body) {
        String bizType = body.get("bizType") == null ? null : String.valueOf(body.get("bizType"));
        Long bizId = body.get("bizId") == null ? null : Long.valueOf(String.valueOf(body.get("bizId")));
        return list(bizType, bizId);
    }

    @GetMapping("/list")
    public R<List<SysAttachment>> list(@RequestParam(value = "bizType", required = false) String bizType,
                                       @RequestParam(value = "bizId", required = false) Long bizId) {
        Long uid = com.huisong.framework.security.SecurityUtils.currentUserId();
        boolean admin = uid != null && permissionProvider.isAdmin(uid);
        List<SysAttachment> all = attachmentService.listByBiz(bizType, bizId);
        if (admin) {
            return R.ok(all);
        }
        List<SysAttachment> mine = all.stream()
                .filter(a -> uid != null && uid.equals(a.getCreateBy()))
                .toList();
        return R.ok(mine);
    }

    /** 下载/预览附件（仅上传人本人或管理员，越权按 404 处理）。 */
    @GetMapping("/{id}/download")
    public ResponseEntity<Resource> download(@PathVariable Long id) {
        Long uid = com.huisong.framework.security.SecurityUtils.currentUserId();
        boolean admin = uid != null && permissionProvider.isAdmin(uid);
        SysAttachment attachment = attachmentService.requireReadable(id, uid, admin);
        Resource resource = attachmentService.loadResource(attachment);
        String filename = StringUtils.hasText(attachment.getFileName())
                ? attachment.getFileName() : ("attachment-" + id);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(filename, StandardCharsets.UTF_8).build());
        MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
        if (StringUtils.hasText(attachment.getMimeType())) {
            try {
                mediaType = MediaType.parseMediaType(attachment.getMimeType());
            } catch (Exception ignored) {
                // 非法 mime 落回 octet-stream，不阻断下载
            }
        }
        return ResponseEntity.ok()
                .headers(headers)
                .contentType(mediaType)
                .body(resource);
    }

    /**
     * 在线预览：图片、PDF、纯文本走 inline 直接在浏览器打开，其余仍强制下载。
     *
     * <p>为什么只放白名单 inline：HTML/SVG 内联渲染等于把附件当页面执行，
     * 上传者可以借此在本站域名下跑脚本（存储型 XSS）。所以只放这几种，
     * 其余一律 attachment，并统一加 nosniff。</p>
     */
    @GetMapping("/{id}/preview")
    public ResponseEntity<Resource> preview(@PathVariable Long id) {
        Long uid = com.huisong.framework.security.SecurityUtils.currentUserId();
        boolean admin = uid != null && permissionProvider.isAdmin(uid);
        SysAttachment attachment = attachmentService.requireReadable(id, uid, admin);
        Resource resource = attachmentService.loadResource(attachment);
        String filename = StringUtils.hasText(attachment.getFileName())
                ? attachment.getFileName() : ("attachment-" + id);

        MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
        if (StringUtils.hasText(attachment.getMimeType())) {
            try {
                mediaType = MediaType.parseMediaType(attachment.getMimeType());
            } catch (Exception ignored) {
                // 非法 mime 落回 octet-stream
            }
        }
        boolean inlineSafe = isInlineSafe(mediaType);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDisposition(inlineSafe
                ? ContentDisposition.inline().filename(filename, StandardCharsets.UTF_8).build()
                : ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build());
        headers.add("X-Content-Type-Options", "nosniff");
        return ResponseEntity.ok().headers(headers)
                .contentType(inlineSafe ? mediaType : MediaType.APPLICATION_OCTET_STREAM)
                .body(resource);
    }

    /** 可安全内联的类型：图片（不含 svg）、PDF、纯文本 */
    private boolean isInlineSafe(MediaType mt) {
        if (mt == null) {
            return false;
        }
        String type = mt.getType();
        String sub = mt.getSubtype() == null ? "" : mt.getSubtype().toLowerCase();
        if ("image".equals(type)) {
            return !sub.contains("svg");
        }
        return "application/pdf".equals(type + "/" + sub) || "text/plain".equals(type + "/" + sub);
    }
}
