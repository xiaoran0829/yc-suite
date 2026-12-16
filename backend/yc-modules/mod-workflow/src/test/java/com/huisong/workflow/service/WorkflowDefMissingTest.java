package com.huisong.workflow.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.huisong.common.exception.BizException;
import com.huisong.framework.datascope.DataScopeProvider;
import com.huisong.workflow.dto.IdName;
import com.huisong.workflow.dto.TaskActionsVO;
import com.huisong.workflow.dto.WfInstanceDetailVO;
import com.huisong.workflow.engine.ConditionEvaluator;
import com.huisong.workflow.engine.CounterSignConverger;
import com.huisong.workflow.engine.WfGraphCodec;
import com.huisong.workflow.entity.WfDef;
import com.huisong.workflow.entity.WfInstance;
import com.huisong.workflow.entity.WfRecord;
import com.huisong.workflow.entity.WfTask;
import com.huisong.workflow.mapper.WfDefMapper;
import com.huisong.workflow.mapper.WfInstanceMapper;
import com.huisong.workflow.mapper.WfPeopleMapper;
import com.huisong.workflow.mapper.WfRecordMapper;
import com.huisong.workflow.mapper.WfTaskMapper;
import com.huisong.workflow.service.impl.WorkflowServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * M3 批一 U2 #1（令单 L7 / 卡 §19.10.1–§19.10.2）：孤儿实例 {@code DEF_MISSING} 单测。
 *
 * <p><b>1 条用例，4 点断言</b>（§19.10.2）：</p>
 * <ol>
 *   <li>详情 {@code GET /wf/instances/{id}} → 200，{@code graph=null}、{@code nodes=[]}、
 *       {@code defMissing=true}，{@code tasks[]}/{@code records[]} 照常；</li>
 *   <li>{@code GET /wf/tasks/{id}/actions} → {@code actions=[]} + {@code denyCode=DEF_MISSING}，<b>不抛 409</b>；</li>
 *   <li>{@code approve}/{@code transfer} → 409 {@code DEF_MISSING}（{@code return} 接口本笔未落码，
 *       见证据文件的「未覆盖」一节，判定常量已就位）；</li>
 *   <li>{@code revoke} 不被拦（不依赖图）。</li>
 * </ol>
 *
 * <p>用 mock mapper 顶替数据库，不连库；孤儿 = {@code def_id IS NULL} 且 {@code yc_wf_def} 无对应行。</p>
 *
 * @author 老周
 * @since 2026-10-20
 */
class WorkflowDefMissingTest {

    private static final Long INSTANCE_ID = 5001L;
    private static final Long TASK_ID = 9001L;
    private static final Long START_BY = 12L;
    private static final Long ASSIGNEE = 15L;

    private WfInstanceMapper instanceMapper;
    private WfTaskMapper taskMapper;
    private WfDefMapper defMapper;
    private WfRecordMapper recordMapper;
    private WfPeopleMapper peopleMapper;

    private WorkflowServiceImpl workflowService;
    private WfInstanceQueryService queryService;

    private WfInstance instance;
    private WfTask task;
    private WfRecord record;

    @BeforeAll
    static void initLambdaCache() {
        // LambdaQueryWrapper 需要实体 TableInfo；纯单测没有 MyBatis 启动流程，手动初始化一次。
        initTableInfo(WfTask.class);
        initTableInfo(WfRecord.class);
        initTableInfo(WfInstance.class);
        initTableInfo(WfDef.class);
    }

    private static void initTableInfo(Class<?> entity) {
        if (TableInfoHelper.getTableInfo(entity) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), entity);
        }
    }

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        instanceMapper = Mockito.mock(WfInstanceMapper.class);
        taskMapper = Mockito.mock(WfTaskMapper.class);
        defMapper = Mockito.mock(WfDefMapper.class);
        recordMapper = Mockito.mock(WfRecordMapper.class);
        peopleMapper = Mockito.mock(WfPeopleMapper.class);

        // 孤儿实例：def_id NULL（存量口径），def_key 有值但库里取不到定义行
        instance = new WfInstance();
        instance.setId(INSTANCE_ID);
        instance.setDefId(null);
        instance.setDefKey("oa_legacy_leave");
        instance.setDefVersion(null);
        instance.setBizType("leave");
        instance.setBizId(3007L);
        instance.setTitle("历史请假单-孤儿");
        instance.setStatus(0);
        instance.setStartBy(START_BY);
        instance.setStartTime(LocalDateTime.of(2026, 9, 1, 9, 0));
        instance.setVarsJson("{\"_sys\":{\"startByDeptId\":3}}");

        task = new WfTask();
        task.setId(TASK_ID);
        task.setInstanceId(INSTANCE_ID);
        task.setNodeName("部门负责人审批");
        task.setNodeKey(null); // 存量 58 条 node_key 全 NULL（令单 L16）
        task.setAssigneeId(ASSIGNEE);
        task.setStatus(0);
        task.setCreateTime(LocalDateTime.of(2026, 9, 1, 9, 1));

        record = new WfRecord();
        record.setId(7001L);
        record.setInstanceId(INSTANCE_ID);
        record.setNodeName("发起");
        record.setNodeKey("start");
        record.setOperatorId(START_BY);
        record.setAction("submit");
        record.setOpinion("提交审批");
        record.setRecordTime(LocalDateTime.of(2026, 9, 1, 9, 0));

        when(instanceMapper.selectById(INSTANCE_ID)).thenReturn(instance);
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        when(taskMapper.selectList(any())).thenReturn(List.of(task));
        when(taskMapper.selectCount(any())).thenReturn(1L);
        when(defMapper.selectOne(any())).thenReturn(null);
        when(defMapper.selectById(anyLong())).thenReturn(null);
        when(recordMapper.selectList(any())).thenReturn(List.of(record));
        when(recordMapper.insert(any(WfRecord.class))).thenReturn(1);
        when(peopleMapper.selectNamesByIds(any()))
                .thenReturn(List.of(new IdName(START_BY, "张三"), new IdName(ASSIGNEE, "李四")));

        ObjectProvider<DataScopeProvider> provider = Mockito.mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(null);

        workflowService = new WorkflowServiceImpl(
                instanceMapper,
                taskMapper,
                defMapper,
                recordMapper,
                Mockito.mock(ApplicationEventPublisher.class),
                provider,
                Mockito.mock(ConditionEvaluator.class),
                Mockito.mock(CounterSignConverger.class),
                new WfGraphCodec());

        queryService = new WfInstanceQueryService(
                instanceMapper, taskMapper, defMapper, recordMapper, peopleMapper,
                new WfGraphCodec(), provider);

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(ASSIGNEE, null, Collections.emptyList()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("孤儿实例(def_id NULL)：详情200+graph=null+nodes=[]+defMissing；actions=[]+DEF_MISSING；agree/transfer 409 DEF_MISSING；revoke 不拦")
    void orphanInstanceIsReadOnly() {
        // ---------- ① 详情：仍 200（不 404/不白屏），graph/nodes 空、defMissing=true，tasks/records 照常 ----------
        WfInstanceDetailVO detail = queryService.detail(INSTANCE_ID, ASSIGNEE);
        assertNotNull(detail, "孤儿实例详情必须仍返回体，不得 404");
        assertTrue(detail.isDefMissing(), "defMissing 必须为 true（L7-1）");
        assertNull(detail.getGraph(), "graph 必须为 null（L7-1）");
        assertNotNull(detail.getNodes(), "nodes 不得为 null");
        assertTrue(detail.getNodes().isEmpty(), "nodes 必须为 []（L7-1）");
        assertEquals(1, detail.getTasks().size(), "tasks[] 照常返回（L7-1）");
        assertEquals(1, detail.getRecords().size(), "records[] 照常返回（L7-1）");
        assertEquals("历史请假单-孤儿", detail.getInstance().getTitle());
        assertEquals("审批中", detail.getInstance().getStatusText());
        assertEquals(Long.valueOf(3L), detail.getInstance().getStartByDeptId(),
                "startByDeptId 取 vars_json._sys 快照，不实时查库");

        // ---------- ② /actions：actions=[] + denyCode=DEF_MISSING，且不抛 409 ----------
        TaskActionsVO actions = queryService.actions(TASK_ID, ASSIGNEE);
        assertNotNull(actions, "孤儿实例 /actions 必须正常返回，不抛 409（L7-2）");
        assertNotNull(actions.getActions(), "actions 不得为 null");
        assertTrue(actions.getActions().isEmpty(), "actions 必须为 []（L7-2）");
        assertEquals(TaskActionPolicy.DENY_DEF_MISSING, actions.getDenyCode(), "denyCode 必须为 DEF_MISSING");
        assertEquals("流程定义缺失（历史单据），仅可查看", actions.getDenyReason());
        assertFalse(actions.getCanApprove(), "defMissing 时 canApprove=false");
        assertFalse(actions.getCanReject(), "defMissing 时 canReject=false");
        assertFalse(actions.getCanTransfer(), "defMissing 时 canTransfer=false");
        assertFalse(actions.getCanReturn(), "defMissing 时 canReturn=false");
        assertFalse(actions.getCanAddSign(), "defMissing 时 canAddSign=false");
        assertTrue(actions.getReturnTargets().isEmpty());
        verify(recordMapper, never()).countReturnsByNodeKey(anyLong(), any());

        // ---------- ③ 写口：approve / transfer → 409 DEF_MISSING（return 接口本笔未落码，见证据「未覆盖」） ----------
        BizException approveEx = assertThrows(BizException.class,
                () -> workflowService.handle(TASK_ID, "agree", "同意"));
        assertEquals(409, approveEx.getCode(), "approve 必须 409（L7-3）");
        assertEquals(TaskActionPolicy.DENY_DEF_MISSING, denyCodeOf(approveEx), "409 体必须带 denyCode=DEF_MISSING");

        BizException transferEx = assertThrows(BizException.class,
                () -> workflowService.transfer(TASK_ID, 16L, "我不在"));
        assertEquals(409, transferEx.getCode(), "transfer 必须 409（L7-3）");
        assertEquals(TaskActionPolicy.DENY_DEF_MISSING, denyCodeOf(transferEx));

        // denyCode 只追加第 8 值，前七值字面不动
        assertEquals(8, TaskActionPolicy.DENY_CODES.size(), "denyCode 必须恰为八值（append-only）");
        assertEquals("NONE", TaskActionPolicy.DENY_CODES.get(0));
        assertEquals("NOT_ASSIGNEE", TaskActionPolicy.DENY_CODES.get(1));
        assertEquals("INSTANCE_CLOSED", TaskActionPolicy.DENY_CODES.get(2));
        assertEquals("TASK_HANDLED", TaskActionPolicy.DENY_CODES.get(3));
        assertEquals("NO_PARENT_NODE", TaskActionPolicy.DENY_CODES.get(4));
        assertEquals("RETURN_LIMIT", TaskActionPolicy.DENY_CODES.get(5));
        assertEquals("NOT_APPROVE_NODE", TaskActionPolicy.DENY_CODES.get(6));
        assertEquals("DEF_MISSING", TaskActionPolicy.DENY_CODES.get(7));

        // ---------- ④ revoke 不拦（不依赖图） ----------
        assertDoesNotThrow(() -> workflowService.revoke(INSTANCE_ID, START_BY),
                "revoke 不因 defMissing 被拦（L7-3）");
        assertEquals(Integer.valueOf(3), instance.getStatus(), "revoke 正常落「已撤销」");
    }

    @SuppressWarnings("unchecked")
    private static String denyCodeOf(BizException e) {
        assertTrue(e.getData() instanceof Map, "409 必须携带 data（denyCode）");
        return String.valueOf(((Map<String, Object>) e.getData()).get("denyCode"));
    }
}
