package com.huisong.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.system.entity.SysFormData;
import com.huisong.system.entity.SysFormDef;
import com.huisong.system.mapper.SysFormDataMapper;
import com.huisong.system.mapper.SysFormDefMapper;
import com.huisong.system.service.SysFormService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 表单设计器实现。
 *
 * <p>schema 结构：`{"fields":[{"key","label","type","required","options","span",...}]}`。
 * 提交时按 schema 逐字段校验：required 不能为空、NUMBER 必须是数字、DATE 格式、SELECT 值必须在 options 内。</p>
 *
 * @author 技术线
 * @since 2026-12-12
 */
@Service
public class SysFormServiceImpl implements SysFormService {

    private final SysFormDefMapper defMapper;
    private final SysFormDataMapper dataMapper;
    private final ObjectMapper json = new ObjectMapper();

    public SysFormServiceImpl(SysFormDefMapper defMapper, SysFormDataMapper dataMapper) {
        this.defMapper = defMapper;
        this.dataMapper = dataMapper;
    }

    @Override
    public PageResult<SysFormDef> defPage(String keyword, Integer status, int pageNum, int pageSize) {
        LambdaQueryWrapper<SysFormDef> w = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            w.and(x -> x.like(SysFormDef::getFormName, keyword).or().like(SysFormDef::getFormKey, keyword));
        }
        if (status != null) {
            w.eq(SysFormDef::getStatus, status);
        }
        w.orderByDesc(SysFormDef::getUpdateTime).orderByDesc(SysFormDef::getId);
        Page<SysFormDef> p = defMapper.selectPage(new Page<>(pageNum, pageSize), w);
        for (SysFormDef d : p.getRecords()) {
            Long c = dataMapper.selectCount(new LambdaQueryWrapper<SysFormData>()
                    .eq(SysFormData::getFormKey, d.getFormKey()));
            d.setDataCount(c == null ? 0 : c);
        }
        return PageResult.of(p.getTotal(), pageNum, pageSize, p.getRecords());
    }

    @Override
    public List<SysFormDef> enabledDefs() {
        return defMapper.selectList(new LambdaQueryWrapper<SysFormDef>()
                .eq(SysFormDef::getStatus, 1)
                .orderByAsc(SysFormDef::getId));
    }

    @Override
    public SysFormDef defDetail(Long id) {
        SysFormDef d = defMapper.selectById(id);
        if (d == null) {
            throw new BizException(404, "表单不存在");
        }
        return d;
    }

    @Override
    public SysFormDef defByKey(String formKey) {
        SysFormDef d = defMapper.selectOne(new LambdaQueryWrapper<SysFormDef>()
                .eq(SysFormDef::getFormKey, formKey).last("LIMIT 1"));
        if (d == null) {
            throw new BizException(404, "表单不存在：" + formKey);
        }
        return d;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveDef(SysFormDef def, Long operatorId) {
        if (!StringUtils.hasText(def.getFormName())) {
            throw new BizException(400, "表单名称不能为空");
        }
        if (!StringUtils.hasText(def.getFormKey())) {
            // 没给 key 就用时间戳生成，保证唯一
            def.setFormKey("form_" + System.currentTimeMillis());
        }
        if (!StringUtils.hasText(def.getSchemaJson())) {
            throw new BizException(400, "表单至少要有一个字段");
        }
        // schema 必须是合法 JSON 且有 fields
        validateSchema(def.getSchemaJson());
        String key = def.getFormKey().trim().replaceAll("[^a-zA-Z0-9_]", "_");

        if (def.getId() == null) {
            Long dup = defMapper.selectCount(new LambdaQueryWrapper<SysFormDef>()
                    .eq(SysFormDef::getFormKey, key));
            if (dup != null && dup > 0) {
                throw new BizException(409, "表单标识已存在：" + key);
            }
            def.setFormKey(key);
            def.setVersion(1);
            def.setStatus(1);
            def.setTenantId(0L);
            def.setCreateBy(operatorId);
            def.setCreateTime(LocalDateTime.now());
            def.setUpdateTime(LocalDateTime.now());
            def.setDelFlag(0);
            defMapper.insert(def);
            return def.getId();
        }
        SysFormDef old = defDetail(def.getId());
        SysFormDef upd = new SysFormDef();
        upd.setId(old.getId());
        upd.setFormName(def.getFormName());
        upd.setFormDesc(def.getFormDesc());
        upd.setSchemaJson(def.getSchemaJson());
        upd.setLayout(def.getLayout());
        upd.setStatus(def.getStatus());
        upd.setVersion((old.getVersion() == null ? 1 : old.getVersion()) + 1);
        upd.setUpdateTime(LocalDateTime.now());
        defMapper.updateById(upd);
        return old.getId();
    }

    @Override
    public void removeDef(Long id) {
        SysFormDef d = defDetail(id);
        Long cnt = dataMapper.selectCount(new LambdaQueryWrapper<SysFormData>()
                .eq(SysFormData::getFormKey, d.getFormKey()));
        if (cnt != null && cnt > 0) {
            throw new BizException(409, "该表单已有 " + cnt + " 条数据，不能删除（可停用）");
        }
        defMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long submitData(String formKey, Map<String, Object> values, Long creatorId, Long deptId) {
        SysFormDef def = defByKey(formKey);
        if (!Integer.valueOf(1).equals(def.getStatus())) {
            throw new BizException(409, "该表单已停用");
        }
        List<Map<String, Object>> fields = parseFields(def.getSchemaJson());
        List<String> errors = new ArrayList<>();
        for (Map<String, Object> f : fields) {
            String key = str(f.get("key"));
            String label = str(f.get("label"));
            String type = str(f.get("type"));
            Object val = values.get(key);
            boolean required = Boolean.TRUE.equals(f.get("required"));
            boolean empty = val == null || (val instanceof String && !StringUtils.hasText((String) val))
                    || (val instanceof List && ((List<?>) val).isEmpty());

            if (required && empty) {
                errors.add(label + " 为必填");
                continue;
            }
            if (empty) {
                continue;
            }
            switch (type) {
                case "NUMBER": {
                    try {
                        new java.math.BigDecimal(val.toString());
                    } catch (NumberFormatException e) {
                        errors.add(label + " 必须是数字");
                    }
                    break;
                }
                case "DATE":
                case "DATETIME": {
                    String sv = val.toString().replace("T", " ");
                    if (!sv.matches("\\d{4}-\\d{2}-\\d{2}( \\d{2}:\\d{2}(:\\d{2})?)?")) {
                        errors.add(label + " 日期格式应为 yyyy-MM-dd");
                    }
                    break;
                }
                case "SELECT":
                case "RADIO": {
                    Object opts = f.get("options");
                    if (opts instanceof List && !((List<?>) opts).contains(val.toString())) {
                        errors.add(label + " 的值不在可选范围内");
                    }
                    break;
                }
                default:
                    break;
            }
        }
        if (!errors.isEmpty()) {
            throw new BizException(400, String.join("；", errors));
        }

        String dataJson;
        try {
            dataJson = json.writeValueAsString(values);
        } catch (Exception e) {
            throw new BizException(400, "表单数据序列化失败");
        }
        SysFormData d = new SysFormData();
        d.setFormKey(formKey);
        d.setFormVersion(def.getVersion() == null ? 1 : def.getVersion());
        d.setDataJson(dataJson);
        d.setCreatorId(creatorId);
        d.setDeptId(deptId);
        d.setStatus(1);
        d.setTenantId(0L);
        d.setCreateTime(LocalDateTime.now());
        d.setUpdateTime(LocalDateTime.now());
        d.setDelFlag(0);
        dataMapper.insert(d);
        return d.getId();
    }

    @Override
    public PageResult<SysFormData> dataPage(String formKey, Long creatorId, Integer status,
                                            int pageNum, int pageSize) {
        LambdaQueryWrapper<SysFormData> w = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(formKey)) {
            w.eq(SysFormData::getFormKey, formKey);
        }
        if (creatorId != null) {
            w.eq(SysFormData::getCreatorId, creatorId);
        }
        if (status != null) {
            w.eq(SysFormData::getStatus, status);
        }
        w.orderByDesc(SysFormData::getId);
        Page<SysFormData> p = dataMapper.selectPage(new Page<>(pageNum, pageSize), w);
        // 补表单名
        for (SysFormData d : p.getRecords()) {
            SysFormDef def = defMapper.selectOne(new LambdaQueryWrapper<SysFormDef>()
                    .eq(SysFormDef::getFormKey, d.getFormKey()).last("LIMIT 1"));
            d.setFormName(def == null ? d.getFormKey() : def.getFormName());
        }
        return PageResult.of(p.getTotal(), pageNum, pageSize, p.getRecords());
    }

    @Override
    public SysFormData dataDetail(Long id) {
        SysFormData d = dataMapper.selectById(id);
        if (d == null) {
            throw new BizException(404, "数据不存在");
        }
        return d;
    }

    @Override
    public void removeData(Long id) {
        dataDetail(id);
        dataMapper.deleteById(id);
    }

    // ---------- 内部 ----------

    private void validateSchema(String schemaJson) {
        try {
            Map<String, Object> root = json.readValue(schemaJson, new TypeReference<Map<String, Object>>() {});
            Object fields = root.get("fields");
            if (!(fields instanceof List) || ((List<?>) fields).isEmpty()) {
                throw new BizException(400, "表单至少要有一个字段");
            }
            for (Object o : (List<?>) fields) {
                if (!(o instanceof Map)) {
                    throw new BizException(400, "字段定义格式错误");
                }
                Map<?, ?> f = (Map<?, ?>) o;
                if (!StringUtils.hasText(str(f.get("key"))) || !StringUtils.hasText(str(f.get("label")))) {
                    throw new BizException(400, "字段的 key 与 label 不能为空");
                }
            }
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(400, "表单 schema 不是合法 JSON");
        }
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> parseFields(String schemaJson) {
        try {
            Map<String, Object> root = json.readValue(schemaJson, new TypeReference<Map<String, Object>>() {});
            Object fields = root.get("fields");
            return fields instanceof List ? (List<Map<String, Object>>) fields : List.of();
        } catch (Exception e) {
            return List.of();
        }
    }

    private String str(Object o) {
        return o == null ? "" : o.toString();
    }
}
