package com.huisong.workflow.service;

import com.huisong.common.exception.BizException;
import com.huisong.workflow.engine.ConditionEvaluatorImpl;
import com.huisong.workflow.engine.CounterSignConvergerImpl;
import com.huisong.workflow.engine.WfGraphCodec;
import com.huisong.workflow.entity.WfDef;
import com.huisong.workflow.entity.WfInstance;
import com.huisong.workflow.entity.WfRecord;
import com.huisong.workflow.entity.WfTask;
import com.huisong.workflow.event.WorkflowReturnedEvent;
import com.huisong.workflow.mapper.WfDefMapper;
import com.huisong.workflow.mapper.WfInstanceMapper;
import com.huisong.workflow.mapper.WfRecordMapper;
import com.huisong.workflow.mapper.WfTaskMapper;
import com.huisong.workflow.service.impl.WorkflowServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * U3 H-1 / H-4 服务层单测：return 写口 + 写口可见性优先级。
 *
 * <p>本类不改 U2 封手件 {@code WorkflowServiceImplTest}（17240 B / 6ec9ef43…），
 * 新增用例全部落在这里；孤儿 409 与可见性 404/403 均为服务层直调，不经 HTTP。</p>
 *
 * @author 老周
 * @since 2026-10-20
 */
class WorkflowU3ReturnVisibilityTest {

    private static final String GRAPH = "{\"version\":2,\"nodes\":["
            + "{\"key\":\"start\",\"type\":\"start\",\"next\":\"n1\"},"
            + "{\"key\":\"n1\",\"type\":\"approve\",\"name\":\"部门经理\",\"assignee\":{\"type\":\"user\",\"value\":7},\"next\":\"n2\"},"
            + "{\"key\":\"n2\",\"type\":\"approve\",\"name\":\"财务复核\",\"assignee\":{\"type\":\"user\",\"value\":7},\"next\":\"end\"},"
            + "{\"key\":\"end\",\"type\":\"end\"}]}";

    private WfInstanceMapper instanceMapper;
    private WfTaskMapper taskMapper;
    private WfDefMapper defMapper;
    private WfRecordMapper recordMapper;
    private ApplicationEventPublisher eventPublisher;
    private WorkflowServiceImpl service;

    @BeforeEach
    void setUp() {
        instanceMapper = Mockito.mock(WfInstanceMapper.class);
        taskMapper = Mockito.mock(WfTaskMapper.class);
        defMapper = Mockito.mock(WfDefMapper.class);
        recordMapper = Mockito.mock(WfRecordMapper.class);
        eventPublisher = Mockito.mock(ApplicationEventPublisher.class);
        service = new WorkflowServiceImpl(instanceMapper, taskMapper, defMapper, recordMapper, eventPublisher, null,
                new ConditionEvaluatorImpl(), new CounterSignConvergerImpl(), new WfGraphCodec());
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("H-1：孤儿 + 可见干系人 return → 409 DEF_MISSING（同一 assertDefPresent 单点）")
    void return_orphanStakeholderIs409DefMissing() {
        loginAs(7L);
        WfTask task = task(5L, 300L, "n2", "n1", 7L, 0);
        WfInstance instance = instance(300L, 7L, 0, null);
        when(taskMapper.selectById(5L)).thenReturn(task);
        when(instanceMapper.selectById(300L)).thenReturn(instance);
        when(defMapper.selectOne(any())).thenReturn(null);

        BizException ex = assertThrows(BizException.class, () -> service.returnTask(5L, "退回补充"));

        assertEquals(409, ex.getCode());
        assertNotNull(ex.getData());
        assertEquals("DEF_MISSING", ((Map<?, ?>) ex.getData()).get("denyCode"));
        verify(taskMapper, never()).updateById(any(WfTask.class));
        verify(recordMapper, never()).insert(any(WfRecord.class));
    }

    @Test
    @DisplayName("H-3：孤儿 + 可见干系人 reject 仍可收尾，不被 DEF_MISSING 硬拦")
    void reject_orphanStakeholderStillAllowed() {
        loginAs(7L);
        WfTask task = task(12L, 307L, "n2", "n1", 7L, 0);
        WfInstance instance = instance(307L, 7L, 0, null);
        when(taskMapper.selectById(12L)).thenReturn(task);
        when(instanceMapper.selectById(307L)).thenReturn(instance);
        when(defMapper.selectOne(any())).thenReturn(null);

        service.handle(12L, "reject", "不收尾会死单");

        assertEquals(1, task.getStatus());
        assertEquals("reject", task.getAction());
        assertEquals(2, instance.getStatus());
    }

    @Test
    @DisplayName("H-4：孤儿 + 非干系人 return → 404，不得先撞 409 DEF_MISSING")
    void return_orphanNonStakeholderIs404() {
        loginAs(9L);
        WfTask task = task(6L, 301L, "n2", "n1", 8L, 0);
        WfInstance instance = instance(301L, 7L, 0, null);
        when(taskMapper.selectById(6L)).thenReturn(task);
        when(instanceMapper.selectById(301L)).thenReturn(instance);
        when(taskMapper.selectCount(any())).thenReturn(0L);

        BizException ex = assertThrows(BizException.class, () -> service.returnTask(6L, "退回"));

        assertEquals(404, ex.getCode());
        assertEquals("流程实例不存在或无权查看", ex.getMessage());
        verify(taskMapper, never()).updateById(any(WfTask.class));
    }

    @Test
    @DisplayName("H-4：非干系人 approve 在途任务 → 404（不是 403）")
    void approve_nonStakeholderInFlightIs404() {
        loginAs(9L);
        WfTask task = task(7L, 302L, "n2", "n1", 8L, 0);
        WfInstance instance = instance(302L, 7L, 0, 7L);
        when(taskMapper.selectById(7L)).thenReturn(task);
        when(instanceMapper.selectById(302L)).thenReturn(instance);
        when(taskMapper.selectCount(any())).thenReturn(0L);

        BizException ex = assertThrows(BizException.class, () -> service.handle(7L, "agree", "同意"));

        assertEquals(404, ex.getCode());
        verify(taskMapper, never()).updateById(any(WfTask.class));
    }

    @Test
    @DisplayName("H-4：非干系人 + 已结束实例 → 404（不得先返 409）")
    void approve_nonStakeholderFinishedIs404() {
        loginAs(9L);
        WfTask task = task(8L, 303L, "n2", "n1", 8L, 1);
        WfInstance instance = instance(303L, 7L, 1, 7L);
        when(taskMapper.selectById(8L)).thenReturn(task);
        when(instanceMapper.selectById(303L)).thenReturn(instance);
        when(taskMapper.selectCount(any())).thenReturn(0L);

        BizException ex = assertThrows(BizException.class, () -> service.handle(8L, "agree", "同意"));

        assertEquals(404, ex.getCode());
    }

    @Test
    @DisplayName("H-4：可见非处理人 + 在途任务 → 403")
    void approve_visibleNonAssigneeIs403() {
        loginAs(7L);
        WfTask task = task(9L, 304L, "n2", "n1", 8L, 0);
        WfInstance instance = instance(304L, 7L, 0, 7L);
        when(taskMapper.selectById(9L)).thenReturn(task);
        when(instanceMapper.selectById(304L)).thenReturn(instance);

        BizException ex = assertThrows(BizException.class, () -> service.handle(9L, "agree", "同意"));

        assertEquals(403, ex.getCode());
        verify(taskMapper, never()).updateById(any(WfTask.class));
    }

    @Test
    @DisplayName("H-4：非干系人 transfer → 404")
    void transfer_nonStakeholderIs404() {
        loginAs(9L);
        WfTask task = task(10L, 305L, "n2", "n1", 8L, 0);
        WfInstance instance = instance(305L, 7L, 0, 7L);
        when(taskMapper.selectById(10L)).thenReturn(task);
        when(instanceMapper.selectById(305L)).thenReturn(instance);
        when(taskMapper.selectCount(any())).thenReturn(0L);

        BizException ex = assertThrows(BizException.class, () -> service.transfer(10L, 12L, "转办"));

        assertEquals(404, ex.getCode());
        verify(taskMapper, never()).updateById(any(WfTask.class));
    }

    @Test
    @DisplayName("return 成功：来源节点记录 return，父节点重开，parentKey 指向祖父")
    void return_successReopensParent() {
        loginAs(7L);
        WfTask task = task(11L, 306L, "n2", "n1", 7L, 0);
        WfInstance instance = instance(306L, 7L, 0, 7L);
        WfDef def = defWithGraph();
        when(taskMapper.selectById(11L)).thenReturn(task);
        when(instanceMapper.selectById(306L)).thenReturn(instance);
        when(defMapper.selectOne(any())).thenReturn(def);
        when(recordMapper.countReturnsByNodeKey(306L, "n2")).thenReturn(0);
        when(taskMapper.lockInstance(306L)).thenReturn(306L);

        service.returnTask(11L, "材料不全");

        assertEquals(1, task.getStatus());
        assertEquals("return", task.getAction());
        assertEquals("材料不全", task.getOpinion());
        assertNotNull(task.getHandleTime());

        ArgumentCaptor<WfTask> inserted = ArgumentCaptor.forClass(WfTask.class);
        verify(taskMapper).insert(inserted.capture());
        assertEquals("n1", inserted.getValue().getNodeKey());
        assertEquals("start", inserted.getValue().getParentNodeKey());
        assertEquals(0, inserted.getValue().getStatus());
        assertEquals(7L, inserted.getValue().getAssigneeId());

        ArgumentCaptor<WfRecord> record = ArgumentCaptor.forClass(WfRecord.class);
        verify(recordMapper).insert(record.capture());
        assertEquals("return", record.getValue().getAction());
        assertEquals("n2", record.getValue().getNodeKey());

        ArgumentCaptor<WorkflowReturnedEvent> event = ArgumentCaptor.forClass(WorkflowReturnedEvent.class);
        verify(eventPublisher).publishEvent(event.capture());
        assertEquals("n2", event.getValue().getFromNode());
        assertEquals("n1", event.getValue().getToNode());
        assertEquals(7L, event.getValue().getOperatorId());
    }

    // ---- U3 令 §三 八格真值表 / §四.2 命名（QA 用例同批） ----

    @Test
    @DisplayName("令 §四.2：handle_outOfAssigneeIs404 —— 真非干系人审待办 → 404（旧封手用例保留为可见非处理人 403）")
    void handle_outOfAssigneeIs404() {
        loginAs(9L);
        WfTask task = task(21L, 320L, "n2", "n1", 8L, 0);
        WfInstance instance = instance(320L, 7L, 0, 7L);
        when(taskMapper.selectById(21L)).thenReturn(task);
        when(instanceMapper.selectById(320L)).thenReturn(instance);
        when(taskMapper.selectCount(any())).thenReturn(0L);
        when(defMapper.selectOne(any())).thenReturn(defWithGraph());

        BizException ex = assertThrows(BizException.class, () -> service.handle(21L, "agree", "越权试试"));

        assertEquals(404, ex.getCode());
        assertEquals("流程实例不存在或无权查看", ex.getMessage());
        verify(taskMapper, never()).updateById(any(WfTask.class));
    }

    @Test
    @DisplayName("八格-1：非干系人 + 实例存在 + def 存在 → 404，不得 403")
    void grid1_nonStakeholderDefExistsIs404() {
        loginAs(9L);
        WfTask task = task(31L, 330L, "n2", "n1", 8L, 0);
        when(taskMapper.selectById(31L)).thenReturn(task);
        when(instanceMapper.selectById(330L)).thenReturn(instance(330L, 7L, 0, 7L));
        when(taskMapper.selectCount(any())).thenReturn(0L);
        when(defMapper.selectOne(any())).thenReturn(defWithGraph());

        BizException ex = assertThrows(BizException.class, () -> service.handle(31L, "agree", "同意"));
        assertEquals(404, ex.getCode());
    }

    @Test
    @DisplayName("八格-2：非干系人 + 实例存在 + def 缺失 → 404，不得 403/500")
    void grid2_nonStakeholderDefMissingIs404() {
        loginAs(9L);
        WfTask task = task(32L, 331L, "n2", "n1", 8L, 0);
        when(taskMapper.selectById(32L)).thenReturn(task);
        when(instanceMapper.selectById(331L)).thenReturn(instance(331L, 7L, 0, null));
        when(taskMapper.selectCount(any())).thenReturn(0L);
        when(defMapper.selectOne(any())).thenReturn(null);

        BizException ex = assertThrows(BizException.class, () -> service.handle(32L, "agree", "同意"));
        assertEquals(404, ex.getCode());
    }

    @Test
    @DisplayName("八格-3：非干系人 + 实例不存在 → 404，与第 2 格不可区分")
    void grid3_nonStakeholderInstanceMissingIs404() {
        loginAs(9L);
        WfTask task = task(33L, 332L, "n2", "n1", 8L, 0);
        when(taskMapper.selectById(33L)).thenReturn(task);
        when(instanceMapper.selectById(332L)).thenReturn(null);

        BizException ex = assertThrows(BizException.class, () -> service.handle(33L, "agree", "同意"));
        assertEquals(404, ex.getCode());
        assertEquals("流程实例不存在或无权查看", ex.getMessage());
    }

    @Test
    @DisplayName("八格-4：可见非处理人 + 实例/def 存在 → 403")
    void grid4_visibleNonAssigneeIs403() {
        loginAs(7L);
        WfTask task = task(34L, 333L, "n2", "n1", 8L, 0);
        when(taskMapper.selectById(34L)).thenReturn(task);
        when(instanceMapper.selectById(333L)).thenReturn(instance(333L, 7L, 0, 7L));
        when(defMapper.selectOne(any())).thenReturn(defWithGraph());

        BizException ex = assertThrows(BizException.class, () -> service.handle(34L, "agree", "同意"));
        assertEquals(403, ex.getCode());
    }

    @Test
    @DisplayName("八格-5：可见处理人 + def 缺失 → 409 DEF_MISSING（令 §三第 5 格）")
    void grid5_visibleAssigneeOrphanIs409DefMissing() {
        loginAs(7L);
        WfTask task = task(35L, 334L, "n2", "n1", 7L, 0);
        when(taskMapper.selectById(35L)).thenReturn(task);
        when(instanceMapper.selectById(334L)).thenReturn(instance(334L, 7L, 0, null));
        when(defMapper.selectOne(any())).thenReturn(null);

        BizException ex = assertThrows(BizException.class, () -> service.handle(35L, "agree", "同意"));
        assertEquals(409, ex.getCode());
        assertNotNull(ex.getData());
        assertEquals("DEF_MISSING", ((Map<?, ?>) ex.getData()).get("denyCode"));
    }

    @Test
    @DisplayName("令修订02：可见处理人 + def 缺失 + 任务已处理 → 409 DEF_MISSING（def 先于状态）")
    void grid5b_visibleAssigneeOrphanAndDoneTaskIs409DefMissing() {
        loginAs(7L);
        WfTask task = task(44L, 350L, "n2", "n1", 7L, 1);
        when(taskMapper.selectById(44L)).thenReturn(task);
        when(instanceMapper.selectById(350L)).thenReturn(instance(350L, 7L, 0, null));
        when(defMapper.selectOne(any())).thenReturn(null);

        BizException ex = assertThrows(BizException.class, () -> service.handle(44L, "agree", "同意"));
        assertEquals(409, ex.getCode());
        assertNotNull(ex.getData());
        assertEquals("DEF_MISSING", ((Map<?, ?>) ex.getData()).get("denyCode"));
    }

    @Test
    @DisplayName("令修订02：return 可见处理人 + def 缺失 + 任务已处理 → 409 DEF_MISSING")
    void return_orphanStakeholderDoneTaskIs409DefMissing() {
        loginAs(7L);
        WfTask task = task(45L, 351L, "n2", "n1", 7L, 1);
        when(taskMapper.selectById(45L)).thenReturn(task);
        when(instanceMapper.selectById(351L)).thenReturn(instance(351L, 7L, 0, null));
        when(defMapper.selectOne(any())).thenReturn(null);

        BizException ex = assertThrows(BizException.class, () -> service.returnTask(45L, "退回"));
        assertEquals(409, ex.getCode());
        assertNotNull(ex.getData());
        assertEquals("DEF_MISSING", ((Map<?, ?>) ex.getData()).get("denyCode"));
    }

    @Test
    @DisplayName("令修订02：transfer 可见处理人 + def 缺失 + 任务已处理 → 409 DEF_MISSING")
    void transfer_orphanStakeholderDoneTaskIs409DefMissing() {
        loginAs(7L);
        WfTask task = task(46L, 352L, "n2", "n1", 7L, 1);
        when(taskMapper.selectById(46L)).thenReturn(task);
        when(instanceMapper.selectById(352L)).thenReturn(instance(352L, 7L, 0, null));
        when(defMapper.selectOne(any())).thenReturn(null);

        BizException ex = assertThrows(BizException.class, () -> service.transfer(46L, 8L, "转办"));
        assertEquals(409, ex.getCode());
        assertNotNull(ex.getData());
        assertEquals("DEF_MISSING", ((Map<?, ?>) ex.getData()).get("denyCode"));
    }

    @Test
    @DisplayName("八格-6：可见处理人 + def 存在 + 状态不许 → 409")
    void grid6_visibleAssigneeBadStateIs409() {
        loginAs(7L);
        WfTask task = task(36L, 335L, "n2", "n1", 7L, 0);
        when(taskMapper.selectById(36L)).thenReturn(task);
        when(instanceMapper.selectById(335L)).thenReturn(instance(335L, 7L, 1, 7L));
        when(defMapper.selectOne(any())).thenReturn(defWithGraph());

        BizException ex = assertThrows(BizException.class, () -> service.handle(36L, "agree", "同意"));
        assertEquals(409, ex.getCode());
    }

    @Test
    @DisplayName("八格-7：可见处理人 + def 存在 + 正常 → 业务成功")
    void grid7_visibleAssigneeNormalIs200() {
        loginAs(7L);
        WfTask task = task(37L, 336L, "n2", "n1", 7L, 0);
        WfInstance instance = instance(336L, 7L, 0, 7L);
        when(taskMapper.selectById(37L)).thenReturn(task);
        when(instanceMapper.selectById(336L)).thenReturn(instance);
        when(defMapper.selectOne(any())).thenReturn(defWithGraph());
        when(taskMapper.lockInstance(336L)).thenReturn(336L);

        service.handle(37L, "reject", "正常收尾");

        assertEquals(1, task.getStatus());
        assertEquals("reject", task.getAction());
        assertEquals(2, instance.getStatus());
    }

    @Test
    @DisplayName("八格-8：孤儿 + 非干系人 → 404，与第 2 格同码同文")
    void grid8_orphanNonStakeholderIs404() {
        loginAs(9L);
        WfTask task = task(38L, 337L, "n2", "n1", 8L, 0);
        when(taskMapper.selectById(38L)).thenReturn(task);
        when(instanceMapper.selectById(337L)).thenReturn(instance(337L, 7L, 0, null));
        when(taskMapper.selectCount(any())).thenReturn(0L);
        when(defMapper.selectOne(any())).thenReturn(null);

        BizException ex = assertThrows(BizException.class, () -> service.handle(38L, "agree", "同意"));
        assertEquals(404, ex.getCode());
        assertEquals("流程实例不存在或无权查看", ex.getMessage());
    }

    @Test
    @DisplayName("八格-1/2/3：三格 404 的 code/message/data 完全一致")
    void gridRows1to3Same404Payload() {
        loginAs(9L);

        WfTask t1 = task(41L, 340L, "n2", "n1", 8L, 0);
        when(taskMapper.selectById(41L)).thenReturn(t1);
        when(instanceMapper.selectById(340L)).thenReturn(instance(340L, 7L, 0, 7L));
        when(taskMapper.selectCount(any())).thenReturn(0L);
        when(defMapper.selectOne(any())).thenReturn(defWithGraph());
        BizException e1 = assertThrows(BizException.class, () -> service.handle(41L, "agree", "同意"));

        WfTask t2 = task(42L, 341L, "n2", "n1", 8L, 0);
        when(taskMapper.selectById(42L)).thenReturn(t2);
        when(instanceMapper.selectById(341L)).thenReturn(instance(341L, 7L, 0, null));
        when(defMapper.selectOne(any())).thenReturn(null);
        BizException e2 = assertThrows(BizException.class, () -> service.handle(42L, "agree", "同意"));

        WfTask t3 = task(43L, 342L, "n2", "n1", 8L, 0);
        when(taskMapper.selectById(43L)).thenReturn(t3);
        when(instanceMapper.selectById(342L)).thenReturn(null);
        BizException e3 = assertThrows(BizException.class, () -> service.handle(43L, "agree", "同意"));

        assertEquals(e1.getCode(), e2.getCode());
        assertEquals(e1.getMessage(), e2.getMessage());
        assertEquals(e1.getData(), e2.getData());
        assertEquals(e2.getCode(), e3.getCode());
        assertEquals(e2.getMessage(), e3.getMessage());
        assertEquals(e2.getData(), e3.getData());
    }

    private void loginAs(Long uid) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(uid, null));
    }

    private WfTask task(Long id, Long instanceId, String nodeKey, String parentKey,
                        Long assigneeId, int status) {
        WfTask task = new WfTask();
        task.setId(id);
        task.setInstanceId(instanceId);
        task.setNodeKey(nodeKey);
        task.setNodeName("n2".equals(nodeKey) ? "财务复核" : "部门经理");
        task.setParentNodeKey(parentKey);
        task.setAssigneeId(assigneeId);
        task.setStatus(status);
        return task;
    }

    private WfInstance instance(Long id, Long startBy, Integer status, Long defId) {
        WfInstance instance = new WfInstance();
        instance.setId(id);
        instance.setDefId(defId);
        instance.setDefKey("k");
        instance.setDefVersion(1);
        instance.setBizType("oa_apply");
        instance.setBizId(9L);
        instance.setTitle("测试单");
        instance.setStartBy(startBy);
        instance.setStatus(status);
        return instance;
    }

    private WfDef defWithGraph() {
        WfDef def = new WfDef();
        def.setId(7L);
        def.setDefKey("k");
        def.setVersion(1);
        def.setStatus(1);
        def.setGraphJson(GRAPH);
        return def;
    }
}
