package com.huisong.system.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;

import java.util.List;

/**
 * 附件上传配置，绑定 {@code yc.upload.*}。
 *
 * storage=local 时落 {@link #localPath}；maxSize / allowedExtensions 有安全默认值，
 * 生产可用环境变量或 yml 覆盖（如 {@code yc.upload.max-size: 20MB}）。
 *
 * @author 老周
 * @since 2026-10-07
 */
@Component
@ConfigurationProperties(prefix = "yc.upload")
public class UploadProperties {

    /** 存储方式：local / minio（一期仅 local） */
    private String storage = "local";

    /** 本地存储根目录 */
    private String localPath = "./uploads";

    /** 单文件大小上限，默认 20MB */
    private DataSize maxSize = DataSize.ofMegabytes(20);

    /** 允许的扩展名（小写，不含点），默认 PDF + 图片 */
    private List<String> allowedExtensions = List.of("pdf", "png", "jpg", "jpeg");

    public String getStorage() {
        return storage;
    }

    public void setStorage(String storage) {
        this.storage = storage;
    }

    public String getLocalPath() {
        return localPath;
    }

    public void setLocalPath(String localPath) {
        this.localPath = localPath;
    }

    public DataSize getMaxSize() {
        return maxSize;
    }

    public void setMaxSize(DataSize maxSize) {
        this.maxSize = maxSize;
    }

    public List<String> getAllowedExtensions() {
        return allowedExtensions;
    }

    public void setAllowedExtensions(List<String> allowedExtensions) {
        this.allowedExtensions = allowedExtensions;
    }
}
