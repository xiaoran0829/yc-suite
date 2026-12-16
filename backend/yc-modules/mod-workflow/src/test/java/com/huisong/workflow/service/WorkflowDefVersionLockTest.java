package com.huisong.workflow.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.huisong.workflow.entity.WfDef;
import com.huisong.workflow.entity.WfInstance;
import com.huisong.workflow.entity.WfTask;
import com.huisong.workflow.engine.ConditionEvaluatorImpl;
import com.huisong.workflow.engine.CounterSignConvergerImpl;
import com.huisong.workflow.engine.WfGraphCodec;
import com.huisong.workflow.mapper.WfDefMapper;
import com.huisong.workflow.mapper.WfInstanceMapper;
import com.huisong.workflow.mapper.WfRecordMapper;
import com.huisong.workflow.mapper.WfTaskMapper;
import com.huisong.workflow.service.impl.WorkflowServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 引擎版本锁（def_version）单元测试。
 *
 * 验证：
 * 1) 新实例发起时锁定「当时已发布」的版本号，写入 yc_wf_instance.def_version；
 * 2) 在途实例推进时按 (def_key, def_version) 精确取定义 —— 新发布不回漂在途实例；
 * 3) 历史实例 def_version 为空时回退到「当前已发布最高版本」，保持旧行为。
 *
 * @author 老周
 * @since 2026-10-14
 */
class WorkflowDefVersionLockTest {

    private WfInstanceMapper instanceMapper;
    private WfTaskMapper taskMapper;
    private WfDefMapper defMapper;
    private WfRecordMapper recordMapper;
    private ApplicationEventPublisher eventPublisher;
    private WorkflowServiceImpl service;

    private static final String TWO_NODE_JSON = "["
            + "{\"nodeName\":\"A\",\"assigneeType\":\"user\",\"assigneeValue\":12},"
            + "{\"nodeName\":\"B\",\"assigneeType\":\"user\",\"assigneeValue\":13}]";

    @BeforeAll
    static void initLambdaCache() {
        // 纯单测环境下 MyBatis-Plus 未装配，需手动登记实体表信息，
        // LambdaQueryWrapper 才能把方法引用解析成列名（校验“按版本取定义”用得到）。
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, WfDef.class);
        TableInfoHelper.initTableInfo(assistant, WfInstance.class);
        TableInfoHelper.initTableInfo(assistant, WfTask.class);
    }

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
    @DisplayName("发起：锁定当时已发布版本，写进实例 def_version")
    void start_locksPublishedVersion() {
        when(defMapper.selectOne(any())).thenReturn(publishedDef(3));
        when(instanceMapper.insert(any(WfInstance.class))).thenAnswer(inv -> {
            inv.getArgument(0, WfInstance.class).setId(100L);
            return 1;
        });

        com.huisong.workflow.dto.StartFlowCmd cmd = new com.huisong.workflow.dto.StartFlowCmd();
        cmd.setFlowKey("k");
        cmd.setBizType("oa_apply");
        cmd.setBizId(9L);
        cmd.setTitle("t");

        service.start(cmd);

        ArgumentCaptor<WfInstance> captor = ArgumentCaptor.forClass(WfInstance.class);
        verify(instanceMapper).insert(captor.capture());
        assertEquals(3, captor.getValue().getDefVersion(), "发起时须锁定版本号");
        assertNotNull(captor.getValue().getDefId());
    }

    @Test
    @DisplayName("发起：无已发布定义时 def_version 为空（不锁），且显式 400 不兜底管理员")
    void start_withoutDef_versionNull() {
        when(defMapper.selectOne(any())).thenReturn(null);
        when(instanceMapper.insert(any(WfInstance.class))).thenAnswer(inv -> {
            inv.getArgument(0, WfInstance.class).setId(101L);
            return 1;
        });

        com.huisong.workflow.dto.StartFlowCmd cmd = new com.huisong.workflow.dto.StartFlowCmd();
        cmd.setFlowKey("k");
        // M3 §14.7：无定义 / 无处理人时禁止静默兜底管理员 → 显式 400
        assertThrows(com.huisong.common.exception.BizException.class, () -> service.start(cmd));

        ArgumentCaptor<WfInstance> captor = ArgumentCaptor.forClass(WfInstance.class);
        verify(instanceMapper).insert(captor.capture());
        assertNull(captor.getValue().getDefVersion());
        verify(taskMapper, never()).insert(any(WfTask.class));
    }

    @Test
    @DisplayName("在途实例推进：按 (def_key, 锁定版本) 取定义，不回漂新发布")
    void nextNode_usesLockedVersion() {
        WfInstance instance = instance(200L, 2);
        when(taskMapper.selectById(5L)).thenReturn(task(5L, 200L, "A"));
        when(instanceMapper.selectById(200L)).thenReturn(instance);
        when(defMapper.selectOne(any())).thenReturn(def("k", 2, TWO_NODE_JSON));

        service.handle(5L, "agree", "同意");

        // 推进到下一节点 B
        ArgumentCaptor<WfTask> taskCaptor = ArgumentCaptor.forClass(WfTask.class);
        verify(taskMapper).insert(taskCaptor.capture());
        assertEquals("B", taskCaptor.getValue().getNodeName());

        // 取定义时确实带了锁定版本号 2（而非当前已发布最高版本）
        assertTrue(capturedSql().contains("version ="),
                "必须按锁定版本取定义，实际 SQL=" + capturedSql());
    }

    @Test
    @DisplayName("历史实例 def_version 为空：回退到当前已发布最高版本")
    void nextNode_fallsBackWhenVersionNull() {
        WfInstance instance = instance(201L, null);
        when(taskMapper.selectById(6L)).thenReturn(task(6L, 201L, "A"));
        when(instanceMapper.selectById(201L)).thenReturn(instance);
        when(defMapper.selectOne(any())).thenReturn(def("k", 1, TWO_NODE_JSON));

        service.handle(6L, "agree", "同意");

        assertFalse(capturedSql().contains("version ="),
                "回退路径不应带版本号条件，实际 SQL=" + capturedSql());
        assertTrue(capturedSql().contains("status ="),
                "回退路径应按 status=1 取当前已发布版本，实际 SQL=" + capturedSql());
    }

    // ---------- helpers ----------

    @SuppressWarnings("unchecked")
    private String capturedSql() {
        ArgumentCaptor<Wrapper<WfDef>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(defMapper).selectOne(captor.capture());
        // LambdaQueryWrapper 的 SQL 片段是惰性生成的，调用 getSqlSegment() 后条件/参数对才落定
        return captor.getValue().getSqlSegment();
    }

    private WfDef publishedDef(int version) {
        return def("k", version, TWO_NODE_JSON);
    }

    private WfDef def(String key, int version, String nodeJson) {
        WfDef def = new WfDef();
        def.setId(7L);
        def.setDefKey(key);
        def.setVersion(version);
        def.setStatus(1);
        def.setNodeJson(nodeJson);
        return def;
    }

    private WfInstance instance(Long id, Integer defVersion) {
        WfInstance inst = new WfInstance();
        inst.setId(id);
        inst.setDefKey("k");
        inst.setBizType("oa_apply");
        inst.setBizId(9L);
        inst.setTitle("t");
        inst.setStatus(0);
        inst.setDefVersion(defVersion);
        return inst;
    }

    private WfTask task(Long id, Long instanceId, String nodeName) {
        WfTask t = new WfTask();
        t.setId(id);
        t.setInstanceId(instanceId);
        t.setNodeName(nodeName);
        t.setAssigneeId(1L);
        t.setStatus(0);
        return t;
    }
}
