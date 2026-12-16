package com.huisong.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huisong.common.exception.BizException;
import com.huisong.system.config.UploadProperties;
import com.huisong.system.entity.SysAttachment;
import com.huisong.system.mapper.SysAttachmentMapper;
import com.huisong.system.service.AttachmentService;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * 附件业务实现（本地存储）。
 *
 * 安全要点：① 扩展名白名单；② 单文件大小上限；③ 落盘名用 UUID，绝不采用用户文件名做路径
 * （防路径穿越/覆盖）；④ 原始名仅入库展示。
 *
 * @author 老周
 * @since 2026-10-07
 */
@Service
public class AttachmentServiceImpl implements AttachmentService {

    private static final DateTimeFormatter DATE_DIR = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    private final SysAttachmentMapper attachmentMapper;
    private final UploadProperties uploadProperties;

    public AttachmentServiceImpl(SysAttachmentMapper attachmentMapper, UploadProperties uploadProperties) {
        this.attachmentMapper = attachmentMapper;
        this.uploadProperties = uploadProperties;
    }

    @Override
    public SysAttachment requireReadable(Long id, Long userId, boolean admin) {
        SysAttachment attachment = requireById(id);
        if (admin) {
            return attachment;
        }
        if (userId != null && userId.equals(attachment.getCreateBy())) {
            return attachment;
        }
        // 越权一律按「不存在」处理，避免枚举
        throw new BizException(404, "附件不存在或无权访问");
    }

    @Override
    public SysAttachment upload(MultipartFile file, String bizType, Long bizId) {
        if (file == null || file.isEmpty()) {
            throw new BizException(400, "上传文件为空");
        }
        if (!"local".equalsIgnoreCase(uploadProperties.getStorage())) {
            throw new BizException(500, "暂不支持的存储方式：" + uploadProperties.getStorage());
        }
        long maxBytes = uploadProperties.getMaxSize().toBytes();
        if (file.getSize() > maxBytes) {
            throw new BizException(400, "文件超过大小上限 " + uploadProperties.getMaxSize());
        }

        String originalName = StringUtils.hasText(file.getOriginalFilename())
                ? StringUtils.cleanPath(file.getOriginalFilename()) : "attachment";
        // 只保留文件名部分，剥离任何目录成分
        int slash = Math.max(originalName.lastIndexOf('/'), originalName.lastIndexOf('\\'));
        if (slash >= 0) {
            originalName = originalName.substring(slash + 1);
        }
        String ext = extensionOf(originalName);
        if (ext.isEmpty() || !uploadProperties.getAllowedExtensions().contains(ext)) {
            throw new BizException(400, "不支持的文件类型：" + (ext.isEmpty() ? "(无扩展名)" : ext));
        }

        String relativePath = LocalDate.now().format(DATE_DIR) + "/" + UUID.randomUUID() + "." + ext;
        Path base = Paths.get(uploadProperties.getLocalPath()).toAbsolutePath().normalize();
        Path target = base.resolve(relativePath).normalize();
        if (!target.startsWith(base)) {
            throw new BizException(400, "非法存储路径");
        }
        try {
            Files.createDirectories(target.getParent());
            try (var in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new BizException(500, "文件写入失败：" + e.getMessage());
        }

        SysAttachment attachment = new SysAttachment();
        attachment.setFileName(originalName);
        attachment.setFilePath(relativePath);
        attachment.setFileSize(file.getSize());
        attachment.setMimeType(file.getContentType());
        attachment.setBizType(StringUtils.hasText(bizType) ? bizType : null);
        attachment.setBizId(bizId);
        attachmentMapper.insert(attachment);
        return attachment;
    }

    @Override
    public SysAttachment requireById(Long id) {
        if (id == null) {
            throw new BizException(400, "附件 id 不能为空");
        }
        SysAttachment attachment = attachmentMapper.selectById(id);
        if (attachment == null) {
            throw new BizException(404, "附件不存在");
        }
        return attachment;
    }

    @Override
    public List<SysAttachment> listByBiz(String bizType, Long bizId) {
        return attachmentMapper.selectList(new LambdaQueryWrapper<SysAttachment>()
                .eq(StringUtils.hasText(bizType), SysAttachment::getBizType, bizType)
                .eq(bizId != null, SysAttachment::getBizId, bizId)
                .orderByAsc(SysAttachment::getId));
    }

    @Override
    public Resource loadResource(SysAttachment attachment) {
        Path base = Paths.get(uploadProperties.getLocalPath()).toAbsolutePath().normalize();
        Path target = base.resolve(attachment.getFilePath()).normalize();
        if (!target.startsWith(base) || !Files.isReadable(target)) {
            throw new BizException(404, "附件文件不存在");
        }
        return new PathResource(target);
    }

    private static String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            return "";
        }
        return name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
