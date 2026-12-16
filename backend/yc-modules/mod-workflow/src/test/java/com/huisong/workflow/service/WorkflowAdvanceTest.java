package com.huisong.workflow.service;

import com.huisong.common.exception.BizException;
import com.huisong.workflow.dto.GraphNode;
import com.huisong.workflow.dto.StartFlowCmd;
import com.huisong.workflow.engine.ConditionEvaluatorImpl;
import com.huisong.workflow.engine.CounterSignConvergerImpl;
import com.huisong.workflow.engine.WfGraphCodec;
import com.huisong.workflow.entity.WfDef;
import com.huisong.workflow.entity.WfInstance;
import com.huisong.workflow.entity.WfTask;
import com.huisong.workflow.event.WorkflowFinishedEvent;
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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * 图引擎（M1）编排单测：advance 顺序 / 条件（真·假·default）/ 会签三模式（all/any/ratio）。
 *
 * 用内存 store 顶替 mapper，不连库；engine 组件用接线桩实现（dev-core 合并后切真件）。
 *
 * @author 老周
 * @since 2026-10-14
 */
class WorkflowAdvanceTest {

    private WfInstanceMapper instanceMapper;
    private WfTaskMapper taskMapper;
    private WfDefMapper defMapper;
    private WfRecordMapper recordMapper;
    private ApplicationEventPublisher eventPublisher;
    private TestService service;

    private final Map<Long, WfTask> taskStore = new LinkedHashMap<>();
    private final Map<Long, WfInstance> instanceStore = new LinkedHashMap<>();
    private long idSeq = 1000L;

    @BeforeEach
    void setUp() {
        instanceMapper = Mockito.mock(WfInstanceMapper.class);
        taskMapper = Mockito.mock(WfTaskMapper.class);
        defMapper = Mockito.mock(WfDefMapper.class);
        recordMapper = Mockito.mock(WfRecordMapper.class);
        eventPublisher = Mockito.mock(ApplicationEventPublisher.class);

        Mockito.when(taskMapper.insert(any(WfTask.class))).thenAnswer(inv -> {
            WfTask t = inv.getArgument(0);
            if (t.getId() == null) {
                t.setId(idSeq++);
            }
            taskStore.put(t.getId(), t);
            return 1;
        });
        Mockito.when(taskMapper.selectById(anyLong())).thenAnswer(inv -> taskStore.get(inv.getArgument(0)));
        Mockito.when(taskMapper.updateById(any(WfTask.class))).thenAnswer(inv -> {
            WfTask t = inv.getArgument(0);
            taskStore.put(t.getId(), t);
            return 1;
        });
        Mockito.when(taskMapper.selectGroupTasks(any(), any())).thenAnswer(inv -> {
            Long iid = inv.getArgument(0);
            String group = inv.getArgument(1);
            List<WfTask> out = new ArrayList<>();
            for (WfTask t : taskStore.values()) {
                if (iid != null && iid.equals(t.getInstanceId()) && group != null && group.equals(t.getSignGroup())) {
                    out.add(t);
                }
            }
            out.sort((a, b) -> Long.compare(a.getId(), b.getId()));
            return out;
        });
        Mockito.when(taskMapper.selectDistinctSignGroups(any(), any())).thenAnswer(inv -> {
            Long iid = inv.getArgument(0);
            String nodeKey = inv.getArgument(1);
            List<String> out = new ArrayList<>();
            for (WfTask t : taskStore.values()) {
                if (iid != null && iid.equals(t.getInstanceId()) && nodeKey != null && nodeKey.equals(t.getNodeKey())
                        && t.getSignGroup() != null && !out.contains(t.getSignGroup())) {
                    out.add(t.getSignGroup());
                }
            }
            return out;
        });

        Mockito.when(instanceMapper.insert(any(WfInstance.class))).thenAnswer(inv -> {
            WfInstance i = inv.getArgument(0);
            if (i.getId() == null) {
                i.setId(idSeq++);
            }
            instanceStore.put(i.getId(), i);
            return 1;
        });
        Mockito.when(instanceMapper.selectById(anyLong())).thenAnswer(inv -> instanceStore.get(inv.getArgument(0)));
        Mockito.when(instanceMapper.updateById(any(WfInstance.class))).thenAnswer(inv -> {
            WfInstance i = inv.getArgument(0);
            instanceStore.put(i.getId(), i);
            return 1;
        });

        service = new TestService(instanceMapper, taskMapper, defMapper, recordMapper, eventPublisher);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // ---------- 顺序推进 ----------

    @Test
    @DisplayName("顺序图：agree 逐节点推进，末节点通过并抛结束事件")
    void linearAdvanceToEnd() {
        stubDef(linearGraph());
        Long iid = service.start(startCmd());

        WfTask a1 = soleTask(iid);
        assertEquals("部门负责人审批", a1.getNodeName());
        assertEquals("a1", a1.getNodeKey());
        assertEquals(1L, a1.getAssigneeId());

        service.handle(a1.getId(), "agree", "同意");
        WfTask a2 = todoTask(iid);
        assertEquals("财务复核", a2.getNodeName());
        assertEquals("a2", a2.getNodeKey());
        assertEquals(12L, a2.getAssigneeId());

        loginAs(12L);
        service.handle(a2.getId(), "agree", "同意");
        assertEquals(1, instanceStore.get(iid).getStatus());
        ArgumentCaptor<WorkflowFinishedEvent> captor = ArgumentCaptor.forClass(WorkflowFinishedEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertTrue(captor.getValue().isPass());
    }

    // ---------- 条件分支 ----------

    @Test
    @DisplayName("条件真：命中分支走大额审批")
    void conditionHitTrueBranch() {
        stubDef(conditionGraph(true));
        Long iid = service.start(startCmdWith("amount", 20000));
        WfTask t = soleTask(iid);
        assertEquals("大额审批", t.getNodeName());
        assertEquals("big", t.getNodeKey());
    }

    @Test
    @DisplayName("条件假：无命中走 default 小额审批")
    void conditionFallsToDefault() {
        stubDef(conditionGraph(true));
        Long iid = service.start(startCmdWith("amount", 500));
        WfTask t = soleTask(iid);
        assertEquals("小额审批", t.getNodeName());
        assertEquals("small", t.getNodeKey());
    }

    @Test
    @DisplayName("条件缺 default：显式报错")
    void conditionMissingDefaultThrows() {
        stubDef(conditionGraph(false));
        BizException ex = assertThrows(BizException.class, () -> service.start(startCmdWith("amount", 500)));
        assertEquals(500, ex.getCode());
    }

    // ---------- 会签 ----------

    @Test
    @DisplayName("会签 all：全员同意 → 收敛通过并推进到 end")
    void countersignAllPass() {
        service.assignees = List.of(11L, 12L, 13L);
        stubDef(csGraph("all", null));
        Long iid = service.start(startCmd());
        List<WfTask> group = tasksOf(iid);
        assertEquals(3, group.size());
        assertEquals("cs#1", group.get(0).getSignGroup());

        loginAs(11L);
        service.handle(group.get(0).getId(), "agree", "ok");
        assertEquals(0, instanceStore.get(iid).getStatus(), "尚未全员同意应保持审批中");

        loginAs(12L);
        service.handle(group.get(1).getId(), "agree", "ok");
        loginAs(13L);
        service.handle(group.get(2).getId(), "agree", "ok");

        assertEquals(1, instanceStore.get(iid).getStatus());
        verify(eventPublisher).publishEvent(any());
    }

    @Test
    @DisplayName("会签 all：一人驳回 → 一票否决，实例驳回")
    void countersignAllReject() {
        service.assignees = List.of(11L, 12L, 13L);
        stubDef(csGraph("all", null));
        Long iid = service.start(startCmd());
        List<WfTask> group = tasksOf(iid);

        loginAs(12L);
        service.handle(group.get(1).getId(), "reject", "不同意");
        assertEquals(2, instanceStore.get(iid).getStatus());
        ArgumentCaptor<WorkflowFinishedEvent> captor = ArgumentCaptor.forClass(WorkflowFinishedEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertEquals(false, captor.getValue().isPass());
    }

    @Test
    @DisplayName("会签 any：任一同意 → 立即通过")
    void countersignAnyPass() {
        service.assignees = List.of(11L, 12L, 13L);
        stubDef(csGraph("any", null));
        Long iid = service.start(startCmd());
        List<WfTask> group = tasksOf(iid);

        loginAs(11L);
        service.handle(group.get(0).getId(), "agree", "ok");
        assertEquals(1, instanceStore.get(iid).getStatus());
    }

    @Test
    @DisplayName("会签 ratio：达到 0.6 门槛 → 通过")
    void countersignRatioPass() {
        service.assignees = List.of(11L, 12L, 13L);
        stubDef(csGraph("ratio", new java.math.BigDecimal("0.6")));
        Long iid = service.start(startCmd());
        List<WfTask> group = tasksOf(iid);

        loginAs(11L);
        service.handle(group.get(0).getId(), "agree", "ok");
        assertEquals(0, instanceStore.get(iid).getStatus(), "1/3 未达 0.6 应继续等待");

        loginAs(12L);
        service.handle(group.get(1).getId(), "agree", "ok");
        assertEquals(1, instanceStore.get(iid).getStatus(), "2/3 ≥ 0.6 应收敛通过");
    }

    @Test
    @DisplayName("会签 ratio：提前判死 → 驳回")
    void countersignRatioReject() {
        service.assignees = List.of(11L, 12L, 13L);
        stubDef(csGraph("ratio", new java.math.BigDecimal("0.9")));
        Long iid = service.start(startCmd());
        List<WfTask> group = tasksOf(iid);

        loginAs(12L);
        service.handle(group.get(1).getId(), "reject", "不同意");
        assertEquals(2, instanceStore.get(iid).getStatus(), "剩余全同意也到不了 0.9 应判死");
    }

    // ---------- 工具 ----------

    private void loginAs(Long uid) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(uid, null));
    }

    private WfTask soleTask(Long instanceId) {
        List<WfTask> ts = tasksOf(instanceId);
        assertEquals(1, ts.size());
        return ts.get(0);
    }

    /** 取该实例当前唯一待办任务。 */
    private WfTask todoTask(Long instanceId) {
        List<WfTask> todo = new ArrayList<>();
        for (WfTask t : tasksOf(instanceId)) {
            if (Integer.valueOf(0).equals(t.getStatus())) {
                todo.add(t);
            }
        }
        assertEquals(1, todo.size());
        return todo.get(0);
    }

    private List<WfTask> tasksOf(Long instanceId) {
        List<WfTask> out = new ArrayList<>();
        for (WfTask t : taskStore.values()) {
            if (instanceId.equals(t.getInstanceId())) {
                out.add(t);
            }
        }
        out.sort((a, b) -> Long.compare(a.getId(), b.getId()));
        return out;
    }

    private void stubDef(String graphJson) {
        WfDef def = new WfDef();
        def.setId(7L);
        def.setDefKey("k");
        def.setVersion(1);
        def.setStatus(1);
        def.setGraphJson(graphJson);
        Mockito.when(defMapper.selectOne(any())).thenReturn(def);
    }

    private StartFlowCmd startCmd() {
        StartFlowCmd cmd = new StartFlowCmd();
        cmd.setFlowKey("k");
        cmd.setBizType("oa_apply");
        cmd.setBizId(9L);
        cmd.setTitle("测试单");
        return cmd;
    }

    private StartFlowCmd startCmdWith(String key, Object value) {
        StartFlowCmd cmd = startCmd();
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put(key, value);
        cmd.setVariables(vars);
        return cmd;
    }

    private String linearGraph() {
        return "{\"version\":2,\"nodes\":["
                + "{\"key\":\"start\",\"type\":\"start\",\"next\":\"a1\"},"
                // M3 §14.7：dept_leader 待 AssigneeResolver 落地，M1 回归改用 user 保持「顺序推进」语义
                + "{\"key\":\"a1\",\"type\":\"approve\",\"name\":\"部门负责人审批\",\"assignee\":{\"type\":\"user\",\"value\":1},\"next\":\"a2\"},"
                + "{\"key\":\"a2\",\"type\":\"approve\",\"name\":\"财务复核\",\"assignee\":{\"type\":\"user\",\"value\":12},\"next\":\"end\"},"
                + "{\"key\":\"end\",\"type\":\"end\"}]}";
    }

    private String conditionGraph(boolean withDefault) {
        String cond = "\"branches\":[{\"expr\":\"amount >= 10000\",\"target\":\"big\"}]"
                + (withDefault ? ",\"default\":\"small\"" : "");
        return "{\"version\":2,\"nodes\":["
                + "{\"key\":\"start\",\"type\":\"start\",\"next\":\"c1\"},"
                + "{\"key\":\"c1\",\"type\":\"condition\",\"condition\":{" + cond + "}},"
                + "{\"key\":\"big\",\"type\":\"approve\",\"name\":\"大额审批\",\"assignee\":{\"type\":\"user\",\"value\":21},\"next\":\"end\"},"
                + "{\"key\":\"small\",\"type\":\"approve\",\"name\":\"小额审批\",\"assignee\":{\"type\":\"user\",\"value\":22},\"next\":\"end\"},"
                + "{\"key\":\"end\",\"type\":\"end\"}]}";
    }

    private String csGraph(String mode, java.math.BigDecimal ratio) {
        String cs = "\"mode\":\"" + mode + "\"" + (ratio == null ? "" : ",\"ratio\":" + ratio.toPlainString());
        return "{\"version\":2,\"nodes\":["
                + "{\"key\":\"start\",\"type\":\"start\",\"next\":\"cs\"},"
                + "{\"key\":\"cs\",\"type\":\"countersign\",\"name\":\"总经理会签\",\"assignee\":{\"type\":\"role\",\"value\":99},"
                + "\"countersign\":{" + cs + "},\"next\":\"end\"},"
                + "{\"key\":\"end\",\"type\":\"end\"}]}";
    }

    /** 可注入多签署人集合的测试用实现（生产用组织解析，M3）。 */
    static class TestService extends WorkflowServiceImpl {
        List<Long> assignees = null;

        TestService(WfInstanceMapper i, WfTaskMapper t, WfDefMapper d, WfRecordMapper r,
                    ApplicationEventPublisher e) {
            super(i, t, d, r, e, null,
                    new ConditionEvaluatorImpl(), new CounterSignConvergerImpl(), new WfGraphCodec());
        }

        @Override
        protected List<Long> resolveAssignees(GraphNode node) {
            return assignees != null ? assignees : super.resolveAssignees(node);
        }
    }
}
