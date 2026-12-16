package com.huisong.workflow.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.workflow.dto.StartFlowCmd;
import com.huisong.workflow.dto.TodoQuery;
import com.huisong.workflow.dto.WfTaskVO;
import com.huisong.workflow.entity.WfDef;
import com.huisong.workflow.entity.WfInstance;
import com.huisong.workflow.entity.WfRecord;
import com.huisong.workflow.entity.WfTask;
import com.huisong.workflow.engine.ConditionEvaluatorImpl;
import com.huisong.workflow.engine.CounterSignConvergerImpl;
import com.huisong.workflow.engine.WfGraphCodec;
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

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 审批流引擎单元测试。
 *
 * 覆盖：发起建待办、末节点通过、驳回、重复处理拦截、多节点流转、待办列表回填、
 *       归属越权硬拦（非当前处理人 approve/transfer 一律 403，且不写库）。
 * 引擎里没有外部依赖，全部用 mock 跑，不连库。
 *
 * @author 老周
 * @since 2026-10-22
 */
class WorkflowServiceImplTest {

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
    @DisplayName("没有流程定义时：显式 400，不再静默兜底管理员（M3 §14.7）")
    void startWithoutDef() {
        when(defMapper.selectOne(any())).thenReturn(null);
        when(instanceMapper.insert(any(WfInstance.class))).thenAnswer(invocation -> {
            WfInstance instance = invocation.getArgument(0);
            instance.setId(300L);
            return 1;
        });

        StartFlowCmd cmd = new StartFlowCmd();
        cmd.setFlowKey("oa_apply_common");
        cmd.setBizType("oa_apply");
        cmd.setBizId(9L);
        cmd.setTitle("张三的请假申请");

        BizException ex = assertThrows(BizException.class, () -> service.start(cmd));
        assertEquals(400, ex.getCode());

        ArgumentCaptor<WfInstance> instanceCaptor = ArgumentCaptor.forClass(WfInstance.class);
        verify(instanceMapper).insert(instanceCaptor.capture());
        assertEquals(300L, instanceCaptor.getValue().getId());
        assertEquals(0, instanceCaptor.getValue().getStatus());
        assertEquals(1L, instanceCaptor.getValue().getStartBy());
        assertNotNull(instanceCaptor.getValue().getStartTime());

        // 关键：不再产出「管理员替你审」的待办
        verify(taskMapper, never()).insert(any(WfTask.class));
        verify(recordMapper, never()).insert(any(WfRecord.class));
    }

    @Test
    @DisplayName("末节点同意：实例置通过并抛出流程结束事件")
    void handleAgreeOnLastNode() {
        WfTask task = todoTask(5L, 300L, "部门负责人审批");
        WfInstance instance = approvingInstance(300L);
        when(taskMapper.selectById(5L)).thenReturn(task);
        when(instanceMapper.selectById(300L)).thenReturn(instance);
        when(defMapper.selectOne(any())).thenReturn(defWithoutGraph());

        service.handle(5L, "agree", "同意，材料齐全");

        assertEquals(1, task.getStatus());
        assertEquals("agree", task.getAction());
        assertEquals("同意，材料齐全", task.getOpinion());
        assertNotNull(task.getHandleTime());
        assertEquals(1, instance.getStatus());
        assertNotNull(instance.getEndTime());

        ArgumentCaptor<WorkflowFinishedEvent> eventCaptor = ArgumentCaptor.forClass(WorkflowFinishedEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertTrue(eventCaptor.getValue().isPass());
        assertEquals(9L, eventCaptor.getValue().getBizId());
    }

    @Test
    @DisplayName("驳回：实例置驳回，事件带 false")
    void handleReject() {
        WfTask task = todoTask(6L, 301L, "部门负责人审批");
        WfInstance instance = approvingInstance(301L);
        when(taskMapper.selectById(6L)).thenReturn(task);
        when(instanceMapper.selectById(301L)).thenReturn(instance);

        service.handle(6L, "reject", "金额超标");

        assertEquals(2, instance.getStatus());
        ArgumentCaptor<WorkflowFinishedEvent> eventCaptor = ArgumentCaptor.forClass(WorkflowFinishedEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertEquals(false, eventCaptor.getValue().isPass());
    }

    @Test
    @DisplayName("已处理的待办再点一次要拦住")
    void handleHandledTask() {
        WfTask task = todoTask(7L, 302L, "部门负责人审批");
        task.setStatus(1);
        when(taskMapper.selectById(7L)).thenReturn(task);

        BizException ex = assertThrows(BizException.class, () -> service.handle(7L, "agree", "ok"));
        assertEquals(409, ex.getCode());
        verify(taskMapper, never()).updateById(any(WfTask.class));
    }

    @Test
    @DisplayName("两节点流程：同意后流转到下一节点，流程不结束")
    void handleAgreeAdvancesToNextNode() {
        WfTask task = todoTask(8L, 303L, "部门负责人审批");
        WfInstance instance = approvingInstance(303L);
        when(taskMapper.selectById(8L)).thenReturn(task);
        when(instanceMapper.selectById(303L)).thenReturn(instance);
        when(defMapper.selectOne(any())).thenReturn(twoNodeDef());

        service.handle(8L, "agree", "同意");

        ArgumentCaptor<WfTask> taskCaptor = ArgumentCaptor.forClass(WfTask.class);
        verify(taskMapper).insert(taskCaptor.capture());
        assertEquals("财务复核", taskCaptor.getValue().getNodeName());
        assertEquals(12L, taskCaptor.getValue().getAssigneeId());
        assertEquals(0, taskCaptor.getValue().getStatus());
        assertEquals(0, instance.getStatus());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    @DisplayName("待办列表按处理人过滤，并回填实例标题")
    void pageTodoFillsTitle() {
        WfTask task = todoTask(11L, 304L, "财务复核");
        Page<WfTask> page = new Page<>(1, 10);
        page.setTotal(1L);
        page.setRecords(List.of(task));
        when(taskMapper.selectPage(any(Page.class), any())).thenReturn(page);

        WfInstance instance = new WfInstance();
        instance.setId(304L);
        instance.setTitle("李四的采购申请");
        instance.setBizType("oa_apply");
        instance.setBizId(21L);
        instance.setStatus(0);
        when(instanceMapper.selectBatchIds(anyCollection())).thenReturn(List.of(instance));

        PageResult<WfTaskVO> result = service.pageTodo(new TodoQuery(), 1L);

        assertEquals(1L, result.getTotal());
        assertEquals("李四的采购申请", result.getRows().get(0).getTitle());
        assertEquals(304L, result.getRows().get(0).getInstanceId());
        assertEquals("财务复核", result.getRows().get(0).getNodeName());
    }

    @Test
    @DisplayName("按业务单据撤销：找到审批中的实例并按幂等关掉待办")
    void revokeByBizFindsInstance() {
        WfInstance instance = approvingInstance(310L);
        when(instanceMapper.selectOne(any())).thenReturn(instance);
        when(instanceMapper.selectById(310L)).thenReturn(instance);

        boolean ok = service.revokeByBiz("contract", 9L);

        assertTrue(ok);
        assertEquals(3, instance.getStatus());
        assertNotNull(instance.getEndTime());
        verify(taskMapper).update(any(WfTask.class), any());
        verify(recordMapper).insert(any(WfRecord.class));
    }

    @Test
    @DisplayName("按业务单据撤销：没有审批中的流程时静默返回 false")
    void revokeByBizWithoutInstance() {
        when(instanceMapper.selectOne(any())).thenReturn(null);

        boolean ok = service.revokeByBiz("contract", 9L);

        assertEquals(false, ok);
        verify(taskMapper, never()).update(any(WfTask.class), any());
    }

    @Test
    @DisplayName("非归属处理人审同一条待办 → 403，且不写库（水平越权硬拦）")
    void handle_outOfAssigneeIs403() {
        WfTask task = todoTask(21L, 320L, "部门负责人审批");
        task.setAssigneeId(99L); // 非当前操作人（无登录上下文时 operator=1）
        when(taskMapper.selectById(21L)).thenReturn(task);
        when(instanceMapper.selectById(320L)).thenReturn(approvingInstance(320L));

        BizException ex = assertThrows(BizException.class, () -> service.handle(21L, "agree", "越权试试"));
        assertEquals(403, ex.getCode());
        verify(taskMapper, never()).updateById(any(WfTask.class));
        verify(recordMapper, never()).insert(any(WfRecord.class));
    }

    @Test
    @DisplayName("非归属处理人转办 → 403，且不写库")
    void transfer_outOfAssigneeIs403() {
        WfTask task = todoTask(22L, 321L, "部门负责人审批");
        task.setAssigneeId(99L);
        when(taskMapper.selectById(22L)).thenReturn(task);
        when(instanceMapper.selectById(321L)).thenReturn(approvingInstance(321L));

        BizException ex = assertThrows(BizException.class, () -> service.transfer(22L, 12L, "越权转办"));
        assertEquals(403, ex.getCode());
        verify(taskMapper, never()).updateById(any(WfTask.class));
        verify(recordMapper, never()).insert(any(WfRecord.class));
    }

    @Test
    @DisplayName("本人转办：换处理人且任务仍待办")
    void transfer_ownTaskOk() {
        WfTask task = todoTask(23L, 322L, "部门负责人审批");
        when(taskMapper.selectById(23L)).thenReturn(task);
        when(instanceMapper.selectById(322L)).thenReturn(approvingInstance(322L));
        when(defMapper.selectOne(any())).thenReturn(defWithoutGraph());

        service.transfer(23L, 12L, "我不在，请老王处理");

        ArgumentCaptor<WfTask> captor = ArgumentCaptor.forClass(WfTask.class);
        verify(taskMapper).updateById(captor.capture());
        assertEquals(12L, captor.getValue().getAssigneeId());
        assertEquals(0, captor.getValue().getStatus());
        verify(recordMapper).insert(any(WfRecord.class));
    }

    @Test
    @DisplayName("实例撤销：非发起人 → 403")
    void revoke_notStarterIs403() {
        WfInstance instance = approvingInstance(320L);
        instance.setStartBy(99L);
        when(instanceMapper.selectById(320L)).thenReturn(instance);

        BizException ex = assertThrows(BizException.class, () -> service.revoke(320L, 7L));
        assertEquals(403, ex.getCode());
        verify(instanceMapper, never()).updateById(any(WfInstance.class));
        verify(recordMapper, never()).insert(any(WfRecord.class));
    }

    @Test
    @DisplayName("实例撤销：发起人本人 → 成功")
    void revoke_starterOk() {
        WfInstance instance = approvingInstance(321L);
        instance.setStartBy(7L);
        when(instanceMapper.selectById(321L)).thenReturn(instance);

        service.revoke(321L, 7L);

        assertEquals(3, instance.getStatus());
        assertNotNull(instance.getEndTime());
        verify(recordMapper).insert(any(WfRecord.class));
    }

    @Test
    @DisplayName("实例撤销：内部/系统调用（operatorId 空）不受归属拦截")
    void revoke_internalNullOperatorOk() {
        WfInstance instance = approvingInstance(322L);
        instance.setStartBy(7L);
        when(instanceMapper.selectById(322L)).thenReturn(instance);

        service.revoke(322L, null);

        assertEquals(3, instance.getStatus());
    }

    private WfTask todoTask(Long id, Long instanceId, String nodeName) {
        WfTask task = new WfTask();
        task.setId(id);
        task.setInstanceId(instanceId);
        task.setNodeName(nodeName);
        task.setAssigneeId(1L);
        task.setStatus(0);
        return task;
    }

    private void loginAs(Long uid) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(uid, null));
    }

    @Test
    @DisplayName("审批轨迹（读口）：发起人可读")
    void records_starterOk() {
        loginAs(7L);
        WfInstance instance = approvingInstance(330L);
        instance.setStartBy(7L);
        when(instanceMapper.selectById(330L)).thenReturn(instance);
        when(recordMapper.selectList(any())).thenReturn(List.of(new WfRecord()));

        assertEquals(1, service.listRecords(330L).size());
    }

    @Test
    @DisplayName("审批轨迹（读口）：节点处理人可读")
    void records_assigneeOk() {
        loginAs(8L);
        WfInstance instance = approvingInstance(331L);
        instance.setStartBy(7L);
        when(instanceMapper.selectById(331L)).thenReturn(instance);
        when(taskMapper.selectCount(any())).thenReturn(1L);
        when(recordMapper.selectList(any())).thenReturn(List.of(new WfRecord()));

        assertEquals(1, service.listRecords(331L).size());
    }

    @Test
    @DisplayName("审批轨迹（读口）：非参与人 → 404，不打轨迹明细 SQL")
    void records_nonParticipantIs404() {
        loginAs(9L);
        WfInstance instance = approvingInstance(332L);
        instance.setStartBy(7L);
        when(instanceMapper.selectById(332L)).thenReturn(instance);
        when(taskMapper.selectCount(any())).thenReturn(0L);

        BizException ex = assertThrows(BizException.class, () -> service.listRecords(332L));
        assertEquals(404, ex.getCode());
        verify(recordMapper, never()).selectList(any());
    }

    @Test
    @DisplayName("审批轨迹（读口）：实例不存在 → 404")
    void records_missingInstanceIs404() {
        loginAs(7L);
        when(instanceMapper.selectById(333L)).thenReturn(null);

        BizException ex = assertThrows(BizException.class, () -> service.listRecords(333L));
        assertEquals(404, ex.getCode());
        verify(recordMapper, never()).selectList(any());
    }

    /**
     * U2 #1 的 fixture 桩：孤儿门禁要求「def_id 空 + 定义行也查不到」才算缺失；
     * 本类两条用例只测「无图 → v1 线性老路径」，故补一条「定义行在、图为空」的桩，
     * 断言与代码路径均不变（见证据文件「fixture 补桩说明」）。
     */
    private WfDef defWithoutGraph() {
        WfDef def = new WfDef();
        def.setId(7L);
        def.setDefKey("oa_apply_common");
        def.setVersion(1);
        def.setStatus(1);
        return def;
    }

    private WfInstance approvingInstance(Long id) {
        WfInstance instance = new WfInstance();
        instance.setId(id);
        instance.setDefKey("oa_apply_common");
        instance.setBizType("oa_apply");
        instance.setBizId(9L);
        instance.setTitle("张三的请假申请");
        instance.setStatus(0);
        return instance;
    }

    private WfDef twoNodeDef() {
        WfDef def = new WfDef();
        def.setId(7L);
        def.setDefKey("oa_apply_common");
        def.setVersion(2);
        def.setStatus(1);
        def.setNodeJson("[{\"nodeName\":\"部门负责人审批\",\"assigneeType\":\"dept_leader\"},"
                + "{\"nodeName\":\"财务复核\",\"assigneeType\":\"user\",\"assigneeValue\":12}]");
        return def;
    }
}
