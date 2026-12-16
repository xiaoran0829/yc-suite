package com.huisong.system.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.framework.security.SecurityUtils;
import com.huisong.system.entity.SysFormData;
import com.huisong.system.entity.SysFormDef;
import com.huisong.system.service.SysFormService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 表单设计器接口。
 *
 * @author 技术线
 * @since 2026-12-12
 */
@RestController
@RequestMapping("/api/v1/sys/forms")
public class SysFormController {

    private final SysFormService formService;

    public SysFormController(SysFormService formService) {
        this.formService = formService;
    }

    // ---------- 表单定义 ----------

    @GetMapping
    @PreAuthorize("@ss.hasPermi('sys:form:list')")
    public R<PageResult<SysFormDef>> page(@RequestParam(required = false) String keyword,
                                          @RequestParam(required = false) Integer status,
                                          @RequestParam(defaultValue = "1") int pageNum,
                                          @RequestParam(defaultValue = "10") int pageSize) {
        return R.ok(formService.defPage(keyword, status, pageNum, pageSize));
    }

    @GetMapping("/enabled")
    public R<List<SysFormDef>> enabled() {
        return R.ok(formService.enabledDefs());
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('sys:form:list')")
    public R<SysFormDef> detail(@PathVariable Long id) {
        return R.ok(formService.defDetail(id));
    }

    @GetMapping("/key/{formKey}")
    public R<SysFormDef> byKey(@PathVariable String formKey) {
        return R.ok(formService.defByKey(formKey));
    }

    @PostMapping
    // 新建(form id 为空)看 add；编辑已有表单看 edit
    @PreAuthorize("@ss.hasPermi('sys:form:add') or (#def.id != null and @ss.hasPermi('sys:form:edit'))")
    public R<Long> saveDef(@RequestBody SysFormDef def) {
        return R.ok(formService.saveDef(def, SecurityUtils.currentUserId()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('sys:form:del')")
    public R<Void> removeDef(@PathVariable Long id) {
        formService.removeDef(id);
        return R.ok();
    }

    // ---------- 表单数据 ----------

    @GetMapping("/data")
    @PreAuthorize("@ss.hasPermi('sys:form:fill')")
    public R<PageResult<SysFormData>> dataPage(@RequestParam(required = false) String formKey,
                                               @RequestParam(required = false) Long creatorId,
                                               @RequestParam(required = false) Integer status,
                                               @RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "10") int pageSize) {
        return R.ok(formService.dataPage(formKey, creatorId, status, pageNum, pageSize));
    }

    @GetMapping("/data/{id}")
    @PreAuthorize("@ss.hasPermi('sys:form:fill')")
    public R<SysFormData> dataDetail(@PathVariable Long id) {
        return R.ok(formService.dataDetail(id));
    }

    @PostMapping("/data/{formKey}")
    @PreAuthorize("@ss.hasPermi('sys:form:fill')")
    public R<Long> submitData(@PathVariable String formKey, @RequestBody Map<String, Object> values) {
        return R.ok(formService.submitData(formKey, values, SecurityUtils.currentUserId(), null));
    }

    @DeleteMapping("/data/{id}")
    @PreAuthorize("@ss.hasPermi('sys:form:fill')")
    public R<Void> removeData(@PathVariable Long id) {
        formService.removeData(id);
        return R.ok();
    }
}
