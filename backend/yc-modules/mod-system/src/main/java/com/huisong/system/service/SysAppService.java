package com.huisong.system.service;

import com.huisong.system.entity.SysApp;

import java.util.List;
import java.util.Map;

/**
 * 应用市场服务。
 *
 * @author 技术线
 * @since 2026-12-12
 */
public interface SysAppService {

    /** 应用列表（带安装状态），可按分类/关键词筛选 */
    List<SysApp> list(String category, String keyword, Boolean installedOnly);

    /** 已安装应用（工作台宫格数据源） */
    List<SysApp> installed();

    /** 应用详情 */
    SysApp detail(String appKey);

    /** 安装：写安装记录 + 启用关联菜单 */
    void install(String appKey, Long operatorId);

    /** 卸载：标记已卸 + 隐藏关联菜单（数据保留） */
    void uninstall(String appKey, Long operatorId);

    /**
     * 工作台应用库：已安装应用 + 每个应用下当前可见的功能入口。
     *
     * <p>之前工作台的图标是前端硬编码的 13 个常量，与应用市场完全脱节 ——
     * 客户装了应用在工作台看不到，卸了也还在。这里改成以
     * {@code yc_app}（安装状态）× {@code yc_sys_menu}（应用根节点下的可见菜单）
     * 为唯一数据源，装/卸立即反映到工作台。</p>
     *
     * @return 每个元素：appKey/appName/icon/color/category/appType/entryUrl/menus[{id,name,path,component,perms}]
     */
    List<Map<String, Object>> mine();
}
