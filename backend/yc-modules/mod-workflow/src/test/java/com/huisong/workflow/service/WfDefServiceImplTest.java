package com.huisong.workflow.service;

import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.workflow.dto.WfDefQuery;
import com.huisong.workflow.dto.WfDefSaveCmd;
import com.huisong.workflow.dto.WfDefValidateResult;
import com.huisong.workflow.entity.WfDef;
import com.huisong.workflow.entity.WfInstance;
import com.huisong.workflow.mapper.WfDefMapper;
import com.huisong.workflow.mapper.WfInstanceMapper;
import com.huisong.workflow.service.impl.WfDefServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 流程定义管理（WfDefService）单元测试。
 *
 * 覆盖：CRUD 正常/异常、发布产生新版本 + 旧版本降级、(def_key,version) 唯一口径、
 *       版本历史、预检、端到端「回填幂等」。全部 mock 跑，不连库。
 *
 * @author 老周
 * @since 2026-10-14
 */
class WfDefServiceImplTest {

    private WfDefMapper defMapper;
    private WfInstanceMapper instanceMapper;
    private WfDefServiceImpl service;

    private static final String VALID_NODE = "[{\"nodeName\":\"部门负责人审批\",\"assigneeType\":\"dept_leader\"}]";

    @BeforeEach
    void setUp() {
        defMapper = Mockito.mock(WfDefMapper.class);
        instanceMapper = Mockito.mock(WfInstanceMapper.class);
        service = new WfDefServiceImpl(defMapper, instanceMapper);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // ---------- create ----------

    @Test
    @DisplayName("新建定义：版本 1、草稿、按登录人记审计")
    void create_ok() {
        loginAs(7L);
        when(defMapper.selectCount(any())).thenReturn(0L);

        WfDefSaveCmd cmd = cmd("oa_apply_common", "通用请假", VALID_NODE);
        WfDef created = service.create(cmd);

        assertEquals("oa_apply_common", created.getDefKey());
        assertEquals(1, created.getVersion());
        assertEquals(0, created.getStatus());
        assertEquals(7L, created.getCreateBy());
        assertNotNull(created.getCreateTime());
        verify(defMapper).insert(created);
    }

    @Test
    @DisplayName("新建定义：def_key 已存在 → 409，且不落库")
    void create_duplicateKey() {
        when(defMapper.selectCount(any())).thenReturn(1L);

        BizException ex = assertThrows(BizException.class,
                () -> service.create(cmd("oa_apply_common", "通用请假", VALID_NODE)));
        assertEquals(409, ex.getCode());
        verify(defMapper, never()).insert(any(WfDef.class));
    }

    @Test
    @DisplayName("新建定义：nodeJson 非法 → 400，且不落库")
    void create_invalidNodeJson() {
        BizException ex = assertThrows(BizException.class,
                () -> service.create(cmd("bad_key_x", "坏配置", "not-a-json")));
        assertEquals(400, ex.getCode());
        verify(defMapper, never()).insert(any(WfDef.class));
    }

    // ---------- detail ----------

    @Test
    @DisplayName("查看定义：不传版本取最高版本")
    void detail_defaultLatest() {
        when(defMapper.selectOne(any())).thenReturn(def("oa_apply_common", 2, 1));

        WfDef got = service.detail("oa_apply_common", null);

        assertEquals(2, got.getVersion());
    }

    @Test
    @DisplayName("查看定义：不存在 → 404")
    void detail_missing() {
        when(defMapper.selectOne(any())).thenReturn(null);

        BizException ex = assertThrows(BizException.class, () -> service.detail("nope", null));
        assertEquals(404, ex.getCode());
    }

    // ---------- update ----------

    @Test
    @DisplayName("编辑定义：有草稿则原地改草稿，版本不变")
    void update_editsExistingDraft() {
        when(defMapper.selectList(any())).thenReturn(Collections.singletonList(def("k", 1, 0)));

        WfDef updated = service.update("k", cmd(null, "改名", VALID_NODE));

        assertEquals(1, updated.getVersion());
        assertEquals("改名", updated.getDefName());
        verify(defMapper).updateById(updated);
        verify(defMapper, never()).insert(any(WfDef.class));
    }

    @Test
    @DisplayName("编辑定义：无草稿（都已发布）则新开一版草稿")
    void update_opensNewDraftWhenNone() {
        when(defMapper.selectList(any())).thenReturn(Collections.singletonList(def("k", 2, 1)));

        WfDef created = service.update("k", cmd(null, "改名", VALID_NODE));

        assertEquals(3, created.getVersion());
        assertEquals(0, created.getStatus());
        verify(defMapper).insert(created);
    }

    @Test
    @DisplayName("编辑定义：def_key 不存在 → 404")
    void update_missingKey() {
        when(defMapper.selectList(any())).thenReturn(Collections.emptyList());

        BizException ex = assertThrows(BizException.class,
                () -> service.update("nope", cmd(null, "改名", VALID_NODE)));
        assertEquals(404, ex.getCode());
    }

    // ---------- publish ----------

    @Test
    @DisplayName("发布：产生新版本(max+1、启用) 且旧的已发布版本降为停用")
    void publish_createsNewVersionAndDemotesOld() {
        loginAs(7L);
        // 版本 2 已发布（当前生效），版本 1 是草稿（工作副本）
        when(defMapper.selectList(any())).thenReturn(Arrays.asList(def("k", 2, 1), def("k", 1, 0)));
        when(defMapper.update(any(WfDef.class), any())).thenReturn(1);

        WfDef published = service.publish("k", null);

        assertEquals(3, published.getVersion(), "发布版本必须是 max+1");
        assertEquals(1, published.getStatus());
        assertEquals(7L, published.getPublishBy());
        assertNotNull(published.getPublishTime());
        assertEquals(VALID_NODE, published.getNodeJson());

        // 先把旧发布降为停用，再插新版本
        ArgumentCaptor<WfDef> demoteCaptor = ArgumentCaptor.forClass(WfDef.class);
        verify(defMapper).update(demoteCaptor.capture(), any());
        assertEquals(2, demoteCaptor.getValue().getStatus());
        verify(defMapper).insert(published);
    }

    @Test
    @DisplayName("发布：指定版本不是草稿 → 409")
    void publish_publishedVersionIs409() {
        when(defMapper.selectList(any())).thenReturn(Collections.singletonList(def("k", 2, 1)));

        BizException ex = assertThrows(BizException.class, () -> service.publish("k", 2));
        assertEquals(409, ex.getCode());
        verify(defMapper, never()).insert(any(WfDef.class));
    }

    @Test
    @DisplayName("发布：没有草稿 → 409")
    void publish_noDraftIs409() {
        when(defMapper.selectList(any())).thenReturn(Collections.singletonList(def("k", 2, 1)));

        BizException ex = assertThrows(BizException.class, () -> service.publish("k", null));
        assertEquals(409, ex.getCode());
    }

    @Test
    @DisplayName("发布：内容校验不过 → 400，不产生版本")
    void publish_invalidContentIs400() {
        WfDef bad = def("k", 1, 0);
        bad.setNodeJson("[]"); // 空节点数组
        when(defMapper.selectList(any())).thenReturn(Collections.singletonList(bad));

        BizException ex = assertThrows(BizException.class, () -> service.publish("k", null));
        assertEquals(400, ex.getCode());
        verify(defMapper, never()).insert(any(WfDef.class));
    }

    // ---------- versions ----------

    @Test
    @DisplayName("版本历史：按版本倒序返回")
    void versions_desc() {
        when(defMapper.selectList(any())).thenReturn(Arrays.asList(def("k", 1, 2), def("k", 3, 1), def("k", 2, 2)));

        List<WfDef> rows = service.versions("k");

        assertEquals(3, rows.get(0).getVersion());
        assertEquals(2, rows.get(1).getVersion());
        assertEquals(1, rows.get(2).getVersion());
    }

    @Test
    @DisplayName("版本历史：def_key 不存在 → 404")
    void versions_missing() {
        when(defMapper.selectList(any())).thenReturn(Collections.emptyList());

        BizException ex = assertThrows(BizException.class, () -> service.versions("nope"));
        assertEquals(404, ex.getCode());
    }

    // ---------- validate ----------

    @Test
    @DisplayName("预检：库内最新内容合法 → valid=true")
    void validate_storedOk() {
        when(defMapper.selectOne(any())).thenReturn(def("k", 1, 1));

        WfDefValidateResult result = service.validate("k", null);

        assertTrue(result.isValid());
        assertTrue(result.getErrors().isEmpty());
    }

    @Test
    @DisplayName("预检：请求体覆盖内容非法 → 列表给出行级错误（不抛异常）")
    void validate_overrideInvalid() {
        WfDefValidateResult result = service.validate("k", cmd(null, "改", "[{\"assigneeType\":\"user\"}]"));

        assertFalse(result.isValid());
        assertFalse(result.getErrors().isEmpty());
        assertTrue(result.getErrors().get(0).contains("nodeName"), result.getErrors().toString());
    }

    // ---------- 回填幂等 ----------

    @Test
    @DisplayName("回填：只填 def_version 为空的行，二次执行零变更（幂等）")
    void backfill_idempotent() {
        WfInstance a = instance(1L, "k");
        WfInstance b = instance(2L, "k");
        // 第一次：两条 def_version 为空；第二次：已全部回填，查不到空行
        when(instanceMapper.selectList(any())).thenReturn(Arrays.asList(a, b), Collections.emptyList());
        when(defMapper.selectOne(any())).thenReturn(def("k", 5, 1));
        when(instanceMapper.updateById(any(WfInstance.class))).thenReturn(1);

        int first = service.backfillInstanceDefVersion();
        int second = service.backfillInstanceDefVersion();

        assertEquals(2, first);
        assertEquals(0, second, "第二次执行必须零变更");
        verify(instanceMapper, times(2)).updateById(any(WfInstance.class));
        ArgumentCaptor<WfInstance> captor = ArgumentCaptor.forClass(WfInstance.class);
        verify(instanceMapper, times(2)).updateById(captor.capture());
        assertEquals(5, captor.getAllValues().get(0).getDefVersion());
    }

    @Test
    @DisplayName("回填：该 def_key 没有已发布定义时跳过，不写库")
    void backfill_skipsWhenNoPublishedDef() {
        when(instanceMapper.selectList(any())).thenReturn(Collections.singletonList(instance(9L, "k")));
        when(defMapper.selectOne(any())).thenReturn(null);

        int updated = service.backfillInstanceDefVersion();

        assertEquals(0, updated);
        verify(instanceMapper, never()).updateById(any(WfInstance.class));
    }

    // ---------- 列表 ----------

    @Test
    @DisplayName("列表：每个 def_key 只出最高版本")
    void page_latestPerKey() {
        when(defMapper.selectList(any())).thenReturn(Arrays.asList(
                def("a", 1, 0), def("a", 2, 1), def("b", 1, 0)));

        PageResult<WfDef> result = service.page(new WfDefQuery());

        assertEquals(2, result.getTotal());
        assertEquals(2, result.getRows().stream().filter(d -> "a".equals(d.getDefKey()))
                .findFirst().orElseThrow().getVersion());
    }

    // ---------- helpers ----------

    private void loginAs(Long uid) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(uid, null));
    }

    private WfDefSaveCmd cmd(String defKey, String defName, String nodeJson) {
        WfDefSaveCmd cmd = new WfDefSaveCmd();
        cmd.setDefKey(defKey);
        cmd.setDefName(defName);
        cmd.setBizType("oa_apply");
        cmd.setNodeJson(nodeJson);
        cmd.setGraphJson("{\"nodes\":[],\"edges\":[]}");
        return cmd;
    }

    private WfDef def(String key, Integer version, Integer status) {
        WfDef def = new WfDef();
        def.setId((long) (key.hashCode() + version));
        def.setDefKey(key);
        def.setDefName("定义-" + key);
        def.setBizType("oa_apply");
        def.setVersion(version);
        def.setStatus(status);
        def.setNodeJson(VALID_NODE);
        return def;
    }

    private WfInstance instance(Long id, String key) {
        WfInstance inst = new WfInstance();
        inst.setId(id);
        inst.setDefKey(key);
        return inst;
    }
}
