package com.huisong.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 租户应用安装记录。
 *
 * @author 技术线
 * @since 2026-12-12
 */
@TableName("yc_app_install")
public class SysAppInstall implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private String appKey;
    private String version;
    private Integer installed;
    private Long installBy;
    private LocalDateTime installTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public String getAppKey() { return appKey; }
    public void setAppKey(String appKey) { this.appKey = appKey; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public Integer getInstalled() { return installed; }
    public void setInstalled(Integer installed) { this.installed = installed; }
    public Long getInstallBy() { return installBy; }
    public void setInstallBy(Long installBy) { this.installBy = installBy; }
    public LocalDateTime getInstallTime() { return installTime; }
    public void setInstallTime(LocalDateTime installTime) { this.installTime = installTime; }
}
