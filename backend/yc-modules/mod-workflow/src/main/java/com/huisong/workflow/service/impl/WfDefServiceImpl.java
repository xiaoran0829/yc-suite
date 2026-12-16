package com.huisong.workflow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.workflow.dto.WfDefQuery;
import com.huisong.workflow.dto.WfDefSaveCmd;
import com.huisong.workflow.dto.WfDefValidateResult;
import com.huisong.workflow.entity.WfDef;
import com.huisong.workflow.engine.WfGraphV2Gate;
import com.huisong.workflow.entity.WfInstance;
import com.huisong.workflow.mapper.WfDefMapper;
import com.huisong.workflow.mapper.WfInstanceMapper;
import com.huisong.workflow.service.WfDefService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 流程定义管理实现（P1）。
 *
 * 版本模型见 {@link WfDefService} 接口注释。这里只碰 yc_wf_def / yc_wf_instance 两张表，
 * 不触发流程推进，与 P2 图引擎解耦。
 *
 * @author 老周
 * @since 2026-10-14
 */
@Service
public class WfDefServiceImpl implements WfDefService {

    private static final Logger log = LoggerFactory.getLogger(WfDefServiceImpl.class);

    /** 0草稿 1已发布 2已停用（与 yc_wf_def.status 对齐） */
    private static final int STATUS_DRAFT = 0;
    private static final int STATUS_PUBLISHED = 1;
    private static final int STATUS_RETIRED = 2;

    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int MAX_PAGE_SIZE = 100;

    private final WfDefMapper defMapper;
    private final WfInstanceMapper instanceMapper;

    public WfDefServiceImpl(WfDefMapper defMapper, WfInstanceMapper instanceMapper) {
        this.defMapper = defMapper;
        this.instanceMapper = instanceMapper;
    }

    @Override
    public PageResult<WfDef> page(WfDefQuery query) {
        int pageNum = (query.getPageNum() == null || query.getPageNum() < 1) ? 1 : query.getPageNum();
        int pageSize = (query.getPageSize() == null || query.getPageSize() < 1)
                ? DEFAULT_PAGE_SIZE : Math.min(query.getPageSize(), MAX_PAGE_SIZE);

        LambdaQueryWrapper<WfDef> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(query.getDefKey())) {
            wrapper.like(WfDef::getDefKey, query.getDefKey());
        }
        if (StringUtils.hasText(query.getBizType())) {
            wrapper.eq(WfDef::getBizType, query.getBizType());
        }
        if (query.getStatus() != null) {
            wrapper.eq(WfDef::getStatus, query.getStatus());
        }
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            // 输入框文案是「定义键 / 名称」，两个都要能搜到
            wrapper.and(w -> w.like(WfDef::getDefKey, kw).or().like(WfDef::getDefName, kw));
        }
        wrapper.orderByAsc(WfDef::getDefKey).orderByDesc(WfDef::getVersion);

        List<WfDef> matched = defMapper.selectList(wrapper);
        // 每个 def_key 只保留最高版本：定义表体量极小（数十行），内存归并即可，
        // 免去 group-by-max 的自定义 SQL，单测也好打桩。
        Map<String, WfDef> latest = new LinkedHashMap<>();
        for (WfDef def : safe(matched)) {
            WfDef cur = latest.get(def.getDefKey());
            if (cur == null || versionOf(def) > versionOf(cur)) {
                latest.put(def.getDefKey(), def);
            }
        }
        List<WfDef> all = new ArrayList<>(latest.values());
        int from = Math.min((pageNum - 1) * pageSize, all.size());
        int to = Math.min(from + pageSize, all.size());
        return PageResult.of(all.size(), pageNum, pageSize, new ArrayList<>(all.subList(from, to)));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public WfDef create(WfDefSaveCmd cmd) {
        if (cmd == null) {
            throw new BizException(400, "请求体不能为空");
        }
        throwIfInvalid(cmd.getDefKey(), cmd.getDefName(), cmd.getNodeJson(), cmd.getGraphJson(), cmd.getRemark());
        if (!StringUtils.hasText(cmd.getDefKey())) {
            throw new BizException(400, "流程标识不能为空");
        }
        if (existsKey(cmd.getDefKey())) {
            throw new BizException(409, "流程标识已存在：" + cmd.getDefKey());
        }
        WfDef def = new WfDef();
        def.setDefKey(cmd.getDefKey());
        def.setDefName(cmd.getDefName());
        def.setBizType(cmd.getBizType());
        def.setVersion(1);
        def.setStatus(STATUS_DRAFT);
        def.setNodeJson(cmd.getNodeJson());
        def.setGraphJson(cmd.getGraphJson());
        def.setRemark(cmd.getRemark());
        fillCreateAudit(def);
        defMapper.insert(def);
        log.info("新建流程定义 key={} version=1 name={}", def.getDefKey(), def.getDefName());
        return def;
    }

    @Override
    public WfDef detail(String defKey, Integer version) {
        if (!StringUtils.hasText(defKey)) {
            throw new BizException(400, "流程标识不能为空");
        }
        WfDef def = (version == null) ? findLatest(defKey) : findVersion(defKey, version);
        if (def == null) {
            throw new BizException(404, "流程定义不存在");
        }
        return def;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public WfDef update(String defKey, WfDefSaveCmd cmd) {
        if (!StringUtils.hasText(defKey)) {
            throw new BizException(400, "流程标识不能为空");
        }
        if (cmd == null) {
            throw new BizException(400, "请求体不能为空");
        }
        // defKey 以路径为准，内容校验时不再重复校验 key 的格式
        List<String> errors = WfGraphV2Gate.validate(null, cmd.getDefName(), cmd.getNodeJson(),
                cmd.getGraphJson(), cmd.getRemark());
        if (!errors.isEmpty()) {
            throw new BizException(400, String.join("；", errors));
        }
        List<WfDef> rows = listByKey(defKey);
        if (rows.isEmpty()) {
            throw new BizException(404, "流程定义不存在");
        }
        WfDef draft = highestDraft(rows);
        if (draft != null) {
            draft.setDefName(cmd.getDefName());
            draft.setBizType(cmd.getBizType());
            draft.setNodeJson(cmd.getNodeJson());
            draft.setGraphJson(cmd.getGraphJson());
            draft.setRemark(cmd.getRemark());
            fillUpdateAudit(draft);
            defMapper.updateById(draft);
            log.info("编辑流程定义草稿 key={} version={}", defKey, draft.getVersion());
            return draft;
        }
        // 已发布版本不可变：没有草稿时新开一版草稿
        WfDef created = new WfDef();
        created.setDefKey(defKey);
        created.setDefName(cmd.getDefName());
        created.setBizType(cmd.getBizType());
        created.setVersion(maxVersion(rows) + 1);
        created.setStatus(STATUS_DRAFT);
        created.setNodeJson(cmd.getNodeJson());
        created.setGraphJson(cmd.getGraphJson());
        created.setRemark(cmd.getRemark());
        fillCreateAudit(created);
        defMapper.insert(created);
        log.info("流程定义无草稿，新开草稿 key={} version={}", defKey, created.getVersion());
        return created;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public WfDef publish(String defKey, Integer version) {
        if (!StringUtils.hasText(defKey)) {
            throw new BizException(400, "流程标识不能为空");
        }
        List<WfDef> rows = listByKey(defKey);
        if (rows.isEmpty()) {
            throw new BizException(404, "流程定义不存在");
        }
        WfDef source;
        if (version != null) {
            source = rows.stream().filter(r -> version.equals(r.getVersion())).findFirst().orElse(null);
            if (source == null) {
                throw new BizException(404, "指定版本不存在：" + version);
            }
            if (statusOf(source) != STATUS_DRAFT) {
                throw new BizException(409, "只有草稿版本可发布（版本 " + version + " 状态=" + source.getStatus() + "）");
            }
        } else {
            source = highestDraft(rows);
            if (source == null) {
                throw new BizException(409, "没有待发布的草稿，请先保存");
            }
        }
        List<String> errors = WfGraphV2Gate.validate(null, source.getDefName(), source.getNodeJson(),
                source.getGraphJson(), source.getRemark());
        if (!errors.isEmpty()) {
            throw new BizException(400, "流程定义校验不通过，不能发布：" + String.join("；", errors));
        }

        int newVersion = maxVersion(rows) + 1;
        // 先降级旧的已发布版本，再插新版本，避免把刚插入的版本一起降级
        WfDef demote = new WfDef();
        demote.setStatus(STATUS_RETIRED);
        defMapper.update(demote, new LambdaUpdateWrapper<WfDef>()
                .eq(WfDef::getDefKey, defKey)
                .eq(WfDef::getStatus, STATUS_PUBLISHED));

        WfDef published = new WfDef();
        published.setDefKey(defKey);
        published.setDefName(source.getDefName());
        published.setBizType(source.getBizType());
        published.setVersion(newVersion);
        published.setStatus(STATUS_PUBLISHED);
        published.setNodeJson(source.getNodeJson());
        published.setGraphJson(source.getGraphJson());
        published.setRemark(source.getRemark());
        published.setPublishBy(currentUserId());
        published.setPublishTime(LocalDateTime.now());
        fillCreateAudit(published);
        defMapper.insert(published);
        log.info("发布流程定义 key={} 新版本={}（源版本 {}）", defKey, newVersion, source.getVersion());
        return published;
    }

    @Override
    public List<WfDef> versions(String defKey) {
        if (!StringUtils.hasText(defKey)) {
            throw new BizException(400, "流程标识不能为空");
        }
        List<WfDef> rows = listByKey(defKey);
        if (rows.isEmpty()) {
            throw new BizException(404, "流程定义不存在");
        }
        rows.sort(Comparator.comparingInt(WfDefServiceImpl::versionOf).reversed());
        return rows;
    }

    @Override
    public WfDefValidateResult validate(String defKey, WfDefSaveCmd override) {
        String defName;
        String nodeJson;
        String graphJson;
        String remark;
        if (override != null && StringUtils.hasText(override.getNodeJson())) {
            defName = override.getDefName();
            nodeJson = override.getNodeJson();
            graphJson = override.getGraphJson();
            remark = override.getRemark();
        } else {
            if (!StringUtils.hasText(defKey)) {
                throw new BizException(400, "流程标识不能为空");
            }
            WfDef def = findLatest(defKey);
            if (def == null) {
                throw new BizException(404, "流程定义不存在");
            }
            defName = def.getDefName();
            nodeJson = def.getNodeJson();
            graphJson = def.getGraphJson();
            remark = def.getRemark();
        }
        return WfDefValidateResult.of(WfGraphV2Gate.validate(null, defName, nodeJson, graphJson, remark));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int backfillInstanceDefVersion() {
        List<WfInstance> pending = instanceMapper.selectList(
                new LambdaQueryWrapper<WfInstance>().isNull(WfInstance::getDefVersion));
        if (pending == null || pending.isEmpty()) {
            return 0;
        }
        int updated = 0;
        for (WfInstance instance : pending) {
            WfDef def = findLatestPublished(instance.getDefKey());
            if (def == null || def.getVersion() == null) {
                continue;
            }
            WfInstance patch = new WfInstance();
            patch.setId(instance.getId());
            patch.setDefVersion(def.getVersion());
            updated += instanceMapper.updateById(patch);
        }
        log.info("流程实例 def_version 回填完成，更新 {} 行（仅处理 def_version 为空的行）", updated);
        return updated;
    }

    // ---------- 内部方法 ----------

    private void throwIfInvalid(String defKey, String defName, String nodeJson, String graphJson, String remark) {
        List<String> errors = WfGraphV2Gate.validate(defKey, defName, nodeJson, graphJson, remark);
        if (!errors.isEmpty()) {
            throw new BizException(400, String.join("；", errors));
        }
    }

    private boolean existsKey(String defKey) {
        Long count = defMapper.selectCount(new LambdaQueryWrapper<WfDef>().eq(WfDef::getDefKey, defKey));
        return count != null && count > 0;
    }

    private List<WfDef> listByKey(String defKey) {
        List<WfDef> rows = defMapper.selectList(new LambdaQueryWrapper<WfDef>()
                .eq(WfDef::getDefKey, defKey)
                .orderByDesc(WfDef::getVersion));
        return safe(rows);
    }

    private WfDef findLatest(String defKey) {
        return defMapper.selectOne(new LambdaQueryWrapper<WfDef>()
                .eq(WfDef::getDefKey, defKey)
                .orderByDesc(WfDef::getVersion)
                .last("limit 1"));
    }

    private WfDef findVersion(String defKey, Integer version) {
        return defMapper.selectOne(new LambdaQueryWrapper<WfDef>()
                .eq(WfDef::getDefKey, defKey)
                .eq(WfDef::getVersion, version));
    }

    private WfDef findLatestPublished(String defKey) {
        if (!StringUtils.hasText(defKey)) {
            return null;
        }
        return defMapper.selectOne(new LambdaQueryWrapper<WfDef>()
                .eq(WfDef::getDefKey, defKey)
                .eq(WfDef::getStatus, STATUS_PUBLISHED)
                .orderByDesc(WfDef::getVersion)
                .last("limit 1"));
    }

    private WfDef highestDraft(List<WfDef> rows) {
        return rows.stream()
                .filter(r -> statusOf(r) == STATUS_DRAFT)
                .max(Comparator.comparingInt(WfDefServiceImpl::versionOf))
                .orElse(null);
    }

    private static int maxVersion(List<WfDef> rows) {
        return rows.stream().mapToInt(WfDefServiceImpl::versionOf).max().orElse(0);
    }

    private static int versionOf(WfDef def) {
        return def.getVersion() == null ? 0 : def.getVersion();
    }

    private static int statusOf(WfDef def) {
        return def.getStatus() == null ? STATUS_DRAFT : def.getStatus();
    }

    private static <T> List<T> safe(List<T> list) {
        return list == null ? Collections.emptyList() : list;
    }

    private void fillCreateAudit(WfDef def) {
        Long uid = currentUserId();
        LocalDateTime now = LocalDateTime.now();
        def.setCreateBy(uid);
        def.setCreateTime(now);
        def.setUpdateBy(uid);
        def.setUpdateTime(now);
    }

    private void fillUpdateAudit(WfDef def) {
        def.setUpdateBy(currentUserId());
        def.setUpdateTime(LocalDateTime.now());
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (auth == null || !(auth.getPrincipal() instanceof Long)) ? null : (Long) auth.getPrincipal();
    }
}
