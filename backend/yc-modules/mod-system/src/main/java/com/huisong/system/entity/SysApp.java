package com.huisong.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 应用注册表。
 *
 * <p>模块即应用：INTERNAL 内置模块通过菜单装载/卸载，EXTERNAL 外部系统走 entry_url 跳转。</p>
 *
 * @author 技术线
 * @since 2026-12-12
 */
@TableName("yc_app")
public class SysApp implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;
    private String appKey;
    private String appName;
    private String appDesc;
    private String icon;
    private String color;
    /** office 协同 / biz 业务 / ops 运维 / sys 系统 */
    private String category;
    /** INTERNAL 内置 / EXTERNAL 外部 */
    private String appType;
    private String network;
    private String price;
    private String version;
    private String author;
    private String entryUrl;
    private Long menuRootId;
    private String permCodes;
    private Integer required;
    private Integer installCount;
    private Integer viewCount;
    private Integer sort;
    private Integer status;
    private LocalDateTime createTime;

    /** 非表字段：当前租户是否已安装 */
    private transient Boolean installed;
    /** 非表字段：入口地址（内部应用由前端按 appKey 路由） */
    private transient String route;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getAppKey() { return appKey; }
    public void setAppKey(String appKey) { this.appKey = appKey; }
    public String getAppName() { return appName; }
    public void setAppName(String appName) { this.appName = appName; }
    public String getAppDesc() { return appDesc; }
    public void setAppDesc(String appDesc) { this.appDesc = appDesc; }
    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = icon; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getAppType() { return appType; }
    public void setAppType(String appType) { this.appType = appType; }
    public String getNetwork() { return network; }
    public void setNetwork(String network) { this.network = network; }
    public String getPrice() { return price; }
    public void setPrice(String price) { this.price = price; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }
    public String getEntryUrl() { return entryUrl; }
    public void setEntryUrl(String entryUrl) { this.entryUrl = entryUrl; }
    public Long getMenuRootId() { return menuRootId; }
    public void setMenuRootId(Long menuRootId) { this.menuRootId = menuRootId; }
    public String getPermCodes() { return permCodes; }
    public void setPermCodes(String permCodes) { this.permCodes = permCodes; }
    public Integer getRequired() { return required; }
    public void setRequired(Integer required) { this.required = required; }
    public Integer getInstallCount() { return installCount; }
    public void setInstallCount(Integer installCount) { this.installCount = installCount; }
    public Integer getViewCount() { return viewCount; }
    public void setViewCount(Integer viewCount) { this.viewCount = viewCount; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public Boolean getInstalled() { return installed; }
    public void setInstalled(Boolean installed) { this.installed = installed; }
    public String getRoute() { return route; }
    public void setRoute(String route) { this.route = route; }
}
