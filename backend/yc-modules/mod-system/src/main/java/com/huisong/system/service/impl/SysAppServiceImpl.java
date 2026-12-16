package com.huisong.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huisong.common.exception.BizException;
import com.huisong.system.entity.SysApp;
import com.huisong.system.entity.SysAppInstall;
import com.huisong.system.entity.SysMenu;
import com.huisong.system.mapper.SysAppInstallMapper;
import com.huisong.system.mapper.SysAppMapper;
import com.huisong.system.mapper.SysMenuMapper;
import com.huisong.system.service.SysAppService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 应用市场实现。
 *
 * <p>装/卸不是真的拷贝代码，而是**开关菜单可见性**：
 * 装 = 关联菜单 visible=1（并写安装记录），卸 = visible=0（数据保留，可重装）。
 * 这样同一套代码可被不同客户按需展开，不用为每家客户打不同包。</p>
 *
 * @author 技术线
 * @since 2026-12-12
 */
@Service
public class SysAppServiceImpl implements SysAppService {

    /** 租户开关：关闭（离线单租户版）时不展示「多租户平台」应用 */
    @Value("${yc.tenant.enabled:true}")
    private boolean tenantEnabled;

    /** 内置应用的默认路由（前端宫格点击跳转） */
    private static final Map<String, String> ROUTES = new HashMap<>();
    static {
        ROUTES.put("oa", "/oa/notice");
        ROUTES.put("wf", "/wf/todo");
        ROUTES.put("contract", "/ct/contract");
        ROUTES.put("crm", "/crm/customer");
        ROUTES.put("erp", "/erp/material");
        ROUTES.put("mes", "/mes/workorder");
        ROUTES.put("fin", "/fin/voucher");
    }

    private final SysAppMapper appMapper;
    private final SysAppInstallMapper installMapper;
    private final SysMenuMapper menuMapper;

    public SysAppServiceImpl(SysAppMapper appMapper, SysAppInstallMapper installMapper,
                             SysMenuMapper menuMapper) {
        this.appMapper = appMapper;
        this.installMapper = installMapper;
        this.menuMapper = menuMapper;
    }

    @Override
    public List<SysApp> list(String category, String keyword, Boolean installedOnly) {
        LambdaQueryWrapper<SysApp> w = new LambdaQueryWrapper<SysApp>()
                .eq(SysApp::getStatus, 1);
        if (StringUtils.hasText(category)) {
            w.eq(SysApp::getCategory, category);
        }
        if (StringUtils.hasText(keyword)) {
            w.and(x -> x.like(SysApp::getAppName, keyword)
                    .or().like(SysApp::getAppDesc, keyword)
                    .or().like(SysApp::getAppKey, keyword));
        }
        w.orderByAsc(SysApp::getSort);
        List<SysApp> apps = appMapper.selectList(w);

        Map<String, Boolean> installedMap = installedMap();
        List<SysApp> out = new ArrayList<>();
        for (SysApp a : apps) {
            if (!tenantEnabled && "tenant".equals(a.getAppKey())) {
                continue;
            }
            a.setInstalled(installedMap.getOrDefault(a.getAppKey(), false));
            a.setRoute(ROUTES.getOrDefault(a.getAppKey(), a.getEntryUrl()));
            if (Boolean.TRUE.equals(installedOnly) && !a.getInstalled()) {
                continue;
            }
            out.add(a);
        }
        return out;
    }

    @Override
    public List<SysApp> installed() {
        return list(null, null, true);
    }

    @Override
    public SysApp detail(String appKey) {
        SysApp a = mustGet(appKey);
        a.setInstalled(installedMap().getOrDefault(appKey, false));
        a.setRoute(ROUTES.getOrDefault(appKey, a.getEntryUrl()));
        return a;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void install(String appKey, Long operatorId) {
        SysApp app = mustGet(appKey);
        SysAppInstall rec = installMapper.selectOne(new LambdaQueryWrapper<SysAppInstall>()
                .eq(SysAppInstall::getTenantId, 0L)
                .eq(SysAppInstall::getAppKey, appKey).last("LIMIT 1"));
        if (rec == null) {
            rec = new SysAppInstall();
            rec.setTenantId(0L);
            rec.setAppKey(appKey);
            rec.setVersion(app.getVersion());
            rec.setInstalled(1);
            rec.setInstallBy(operatorId);
            rec.setInstallTime(LocalDateTime.now());
            installMapper.insert(rec);
        } else if (Integer.valueOf(1).equals(rec.getInstalled())) {
            throw new BizException(409, "该应用已安装");
        } else {
            SysAppInstall upd = new SysAppInstall();
            upd.setId(rec.getId());
            upd.setInstalled(1);
            upd.setInstallBy(operatorId);
            upd.setInstallTime(LocalDateTime.now());
            installMapper.updateById(upd);
        }
        // 外部应用没有本地菜单，跳过
        if (app.getMenuRootId() != null && "INTERNAL".equals(app.getAppType())) {
            setMenuVisible(app.getMenuRootId(), 1);
        }
        // 安装数 +1（展示用）
        SysApp updApp = new SysApp();
        updApp.setId(app.getId());
        updApp.setInstallCount((app.getInstallCount() == null ? 0 : app.getInstallCount()) + 1);
        appMapper.updateById(updApp);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void uninstall(String appKey, Long operatorId) {
        SysApp app = mustGet(appKey);
        if (Integer.valueOf(1).equals(app.getRequired())) {
            throw new BizException(409, "该应用是基础模块，不能卸载");
        }
        SysAppInstall rec = installMapper.selectOne(new LambdaQueryWrapper<SysAppInstall>()
                .eq(SysAppInstall::getTenantId, 0L)
                .eq(SysAppInstall::getAppKey, appKey).last("LIMIT 1"));
        if (rec == null || !Integer.valueOf(1).equals(rec.getInstalled())) {
            throw new BizException(409, "该应用未安装");
        }
        SysAppInstall upd = new SysAppInstall();
        upd.setId(rec.getId());
        upd.setInstalled(0);
        upd.setInstallBy(operatorId);
        upd.setInstallTime(LocalDateTime.now());
        installMapper.updateById(upd);
        if (app.getMenuRootId() != null && "INTERNAL".equals(app.getAppType())) {
            setMenuVisible(app.getMenuRootId(), 0);
        }
    }

    // ---------- 内部 ----------

    /** 根菜单及其所有子菜单一起显示/隐藏 */
    private void setMenuVisible(Long rootId, int visible) {
        SysMenu root = new SysMenu();
        root.setId(rootId);
        root.setVisible(visible);
        menuMapper.updateById(root);
        List<SysMenu> children = menuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                .eq(SysMenu::getParentId, rootId));
        for (SysMenu c : children) {
            SysMenu upd = new SysMenu();
            upd.setId(c.getId());
            upd.setVisible(visible);
            menuMapper.updateById(upd);
            // 二级子项
            setMenuVisible(c.getId(), visible);
        }
    }

    private Map<String, Boolean> installedMap() {
        List<SysAppInstall> list = installMapper.selectList(new LambdaQueryWrapper<SysAppInstall>()
                .eq(SysAppInstall::getTenantId, 0L));
        Map<String, Boolean> m = new HashMap<>();
        for (SysAppInstall r : list) {
            m.put(r.getAppKey(), Integer.valueOf(1).equals(r.getInstalled()));
        }
        return m;
    }

    private SysApp mustGet(String appKey) {
        SysApp a = appMapper.selectOne(new LambdaQueryWrapper<SysApp>()
                .eq(SysApp::getAppKey, appKey).last("LIMIT 1"));
        if (a == null) {
            throw new BizException(404, "应用不存在：" + appKey);
        }
        return a;
    }

    @Override
    public List<Map<String, Object>> mine() {
        Map<String, Boolean> installedMap = installedMap();
        List<SysApp> all = appMapper.selectList(new LambdaQueryWrapper<SysApp>()
                .eq(SysApp::getStatus, 1)
                .orderByAsc(SysApp::getSort));
        List<Map<String, Object>> result = new ArrayList<>();
        for (SysApp app : all) {
            if (!tenantEnabled && "tenant".equals(app.getAppKey())) {
                continue;
            }
            if (!Boolean.TRUE.equals(installedMap.get(app.getAppKey()))) {
                continue;
            }
            Map<String, Object> row = new HashMap<>(12);
            row.put("appKey", app.getAppKey());
            row.put("appName", app.getAppName());
            row.put("appDesc", app.getAppDesc());
            row.put("icon", app.getIcon());
            row.put("color", app.getColor());
            row.put("category", app.getCategory());
            row.put("appType", app.getAppType());
            row.put("entryUrl", app.getEntryUrl());
            row.put("sort", app.getSort());

            List<Map<String, Object>> menus = new ArrayList<>();
            if (app.getMenuRootId() != null) {
                // 该应用根节点下的可见页面菜单（C 型）；应用卸载时 install/uninstall
                // 已把根节点 visible 置 0，这里再加一层 visible 判定做双保险
                SysMenu root = menuMapper.selectById(app.getMenuRootId());
                row.put("basePath", root == null ? null : root.getPath());
                if (root != null && Integer.valueOf(1).equals(root.getVisible())) {
                    List<SysMenu> children = menuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                            .eq(SysMenu::getParentId, app.getMenuRootId())
                            .eq(SysMenu::getMenuType, "C")
                            .eq(SysMenu::getVisible, 1)
                            .orderByAsc(SysMenu::getSort));
                    for (SysMenu m : children) {
                        Map<String, Object> mm = new HashMap<>(6);
                        mm.put("id", m.getId());
                        mm.put("name", m.getMenuName());
                        mm.put("path", m.getPath());
                        mm.put("component", m.getComponent());
                        mm.put("perms", m.getPerms());
                        menus.add(mm);
                    }
                }
            }
            row.put("menus", menus);
            result.add(row);
        }
        return result;
    }
}
