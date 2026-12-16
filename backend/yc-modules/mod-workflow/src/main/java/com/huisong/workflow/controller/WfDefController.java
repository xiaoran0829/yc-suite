package com.huisong.workflow.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.workflow.dto.WfDefPublishCmd;
import com.huisong.workflow.dto.WfDefQuery;
import com.huisong.workflow.dto.WfDefSaveCmd;
import com.huisong.workflow.dto.WfDefValidateResult;
import com.huisong.workflow.entity.WfDef;
import com.huisong.workflow.service.WfDefService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 流程定义管理接口（P1 CRUD + 版本锁）。PC 端流程设计器用。
 *
 * 权限：wf:def:view / wf:def:edit / wf:def:publish，与迁移
 * {@code V20261015093000__wf_def_menu_perms.sql} 里的菜单权限逐个对齐。
 *
 * 接口不接收 defKey 的请求体覆盖（编辑以路径为准），防止前端串 key 改错定义。
 *
 * @author 老周
 * @since 2026-10-14
 */
@RestController
@RequestMapping("/api/v1/wf/defs")
public class WfDefController {

    private final WfDefService wfDefService;

    public WfDefController(WfDefService wfDefService) {
        this.wfDefService = wfDefService;
    }

    /** 定义列表：每个 def_key 一行（最高版本），支持 defKey/bizType/status/keyword 过滤。 */
    @GetMapping
    @PreAuthorize("@ss.hasPermi('wf:def:view')")
    public R<PageResult<WfDef>> page(WfDefQuery query) {
        return R.ok(wfDefService.page(query));
    }

    /** 定义详情：?version= 指定版本，缺省取最高版本。 */
    @GetMapping("/{defKey}")
    @PreAuthorize("@ss.hasPermi('wf:def:view')")
    public R<WfDef> detail(@PathVariable String defKey,
                           @RequestParam(required = false) Integer version) {
        return R.ok(wfDefService.detail(defKey, version));
    }

    /** 版本历史（含草稿/停用），按版本倒序。 */
    @GetMapping("/{defKey}/versions")
    @PreAuthorize("@ss.hasPermi('wf:def:view')")
    public R<List<WfDef>> versions(@PathVariable String defKey) {
        return R.ok(wfDefService.versions(defKey));
    }

    /** 新建定义（版本 1，草稿）。 */
    @PostMapping
    @PreAuthorize("@ss.hasPermi('wf:def:edit')")
    public R<WfDef> create(@RequestBody WfDefSaveCmd cmd) {
        return R.ok(wfDefService.create(cmd));
    }

    /** 编辑草稿；没有草稿时自动新开一版草稿。已发布版本不可改。 */
    @PutMapping("/{defKey}")
    @PreAuthorize("@ss.hasPermi('wf:def:edit')")
    public R<WfDef> update(@PathVariable String defKey, @RequestBody WfDefSaveCmd cmd) {
        return R.ok(wfDefService.update(defKey, cmd));
    }

    /** 发布：产生新版本并锁定为「当前已发布版本」。请求体 {version} 可指定草稿版本，省略取最高草稿。 */
    @PostMapping("/{defKey}/publish")
    @PreAuthorize("@ss.hasPermi('wf:def:publish')")
    public R<WfDef> publish(@PathVariable String defKey,
                            @RequestBody(required = false) WfDefPublishCmd cmd) {
        return R.ok(wfDefService.publish(defKey, cmd == null ? null : cmd.getVersion()));
    }

    /** 预检：不写库，返回行级错误列表。请求体可带 nodeJson/graphJson 覆盖库内最新内容。 */
    @PostMapping("/{defKey}/validate")
    @PreAuthorize("@ss.hasPermi('wf:def:view')")
    public R<WfDefValidateResult> validate(@PathVariable String defKey,
                                           @RequestBody(required = false) WfDefSaveCmd override) {
        return R.ok(wfDefService.validate(defKey, override));
    }
}
