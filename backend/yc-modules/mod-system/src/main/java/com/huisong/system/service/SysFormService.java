package com.huisong.system.service;

import com.huisong.common.core.PageResult;
import com.huisong.system.entity.SysFormData;
import com.huisong.system.entity.SysFormDef;

import java.util.List;
import java.util.Map;

/**
 * 表单设计器服务。
 *
 * @author 技术线
 * @since 2026-12-12
 */
public interface SysFormService {

    /** 表单定义列表 */
    PageResult<SysFormDef> defPage(String keyword, Integer status, int pageNum, int pageSize);

    /** 全部启用的表单（供选择） */
    List<SysFormDef> enabledDefs();

    SysFormDef defDetail(Long id);

    SysFormDef defByKey(String formKey);

    /** 新建/更新表单定义 */
    Long saveDef(SysFormDef def, Long operatorId);

    void removeDef(Long id);

    /** 提交表单数据（按 schema 校验必填与类型） */
    Long submitData(String formKey, Map<String, Object> values, Long creatorId, Long deptId);

    /** 数据分页 */
    PageResult<SysFormData> dataPage(String formKey, Long creatorId, Integer status,
                                     int pageNum, int pageSize);

    SysFormData dataDetail(Long id);

    void removeData(Long id);
}
