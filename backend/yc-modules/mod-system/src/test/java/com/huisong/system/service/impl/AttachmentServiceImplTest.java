package com.huisong.system.service.impl;

import com.huisong.common.exception.BizException;
import com.huisong.system.config.UploadProperties;
import com.huisong.system.entity.SysAttachment;
import com.huisong.system.mapper.SysAttachmentMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 附件业务单测：白名单/大小/路径穿越/入库字段。
 *
 * @author 老周
 * @since 2026-10-07
 */
class AttachmentServiceImplTest {

    @TempDir
    Path tempDir;

    private SysAttachmentMapper mapper;
    private UploadProperties props;
    private AttachmentServiceImpl service;

    @BeforeEach
    void setUp() {
        mapper = mock(SysAttachmentMapper.class);
        props = new UploadProperties();
        props.setStorage("local");
        props.setLocalPath(tempDir.toString());
        props.setMaxSize(DataSize.ofKilobytes(1));
        service = new AttachmentServiceImpl(mapper, props);
    }

    @Test
    void upload_ok_writesFile_andStripsPathFromName() {
        when(mapper.insert(any(SysAttachment.class))).thenReturn(1);
        // 伪造带目录成分的文件名：应只保留 basename，且落盘名用 UUID
        MockMultipartFile file = new MockMultipartFile(
                "file", "../../evil/合同.pdf", "application/pdf", "hello".getBytes(StandardCharsets.UTF_8));

        SysAttachment saved = service.upload(file, "oa_apply", 100L);

        assertEquals("合同.pdf", saved.getFileName());
        assertTrue(saved.getFilePath().endsWith(".pdf"));
        assertTrue(saved.getFilePath().matches("\\d{4}/\\d{2}/\\d{2}/[0-9a-f\\-]{36}\\.pdf"),
                "落盘路径应为 yyyy/MM/dd/uuid.pdf，实际=" + saved.getFilePath());
        assertEquals(5L, saved.getFileSize());
        assertEquals("oa_apply", saved.getBizType());
        assertEquals(100L, saved.getBizId());
        assertNotNull(saved.getFilePath());
        assertTrue(Files.exists(tempDir.resolve(saved.getFilePath())), "文件应已落盘");
    }

    @Test
    void upload_rejectsDisallowedExtension() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "run.exe", "application/octet-stream", "x".getBytes(StandardCharsets.UTF_8));
        BizException ex = assertThrows(BizException.class, () -> service.upload(file, null, null));
        assertTrue(ex.getMessage().contains("不支持的文件类型"));
    }

    @Test
    void upload_rejectsOversize() {
        byte[] big = new byte[2048];
        MockMultipartFile file = new MockMultipartFile("file", "a.pdf", "application/pdf", big);
        BizException ex = assertThrows(BizException.class, () -> service.upload(file, null, null));
        assertTrue(ex.getMessage().contains("超过大小上限"));
    }

    @Test
    void upload_rejectsEmpty() {
        MockMultipartFile file = new MockMultipartFile("file", "a.pdf", "application/pdf", new byte[0]);
        assertThrows(BizException.class, () -> service.upload(file, null, null));
    }

    @Test
    void requireById_404WhenMissing() {
        when(mapper.selectById(999L)).thenReturn(null);
        BizException ex = assertThrows(BizException.class, () -> service.requireById(999L));
        assertEquals(404, ex.getCode());
    }

    @Test
    void loadResource_blocksPathTraversal() {
        SysAttachment a = new SysAttachment();
        a.setId(1L);
        a.setFilePath("../../etc/passwd");
        assertThrows(BizException.class, () -> service.loadResource(a));
    }
}
