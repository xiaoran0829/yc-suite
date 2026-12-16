package com.huisong.workflow.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.workflow.dto.GraphNode;
import com.huisong.workflow.dto.StartFlowCmd;
import com.huisong.workflow.dto.TodoQuery;
import com.huisong.workflow.dto.WfTaskVO;
import com.huisong.workflow.engine.ConditionEvaluatorImpl;
import com.huisong.workflow.engine.CounterSignConvergerImpl;
import com.huisong.workflow.engine.WfGraphCodec;
import com.huisong.workflow.entity.WfDef;
import com.huisong.workflow.entity.WfInstance;
import com.huisong.workflow.entity.WfRecord;
import com.huisong.workflow.entity.WfTask;
import com.huisong.workflow.mapper.WfDefMapper;
import com.huisong.workflow.mapper.WfInstanceMapper;
import com.huisong.workflow.mapper.WfRecordMapper;
import com.huisong.workflow.mapper.WfTaskMapper;
import com.huisong.workflow.mapper.WfUserMapper;
import com.huisong.workflow.service.impl.WorkflowServiceImpl;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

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
 * M3 批一 U1（D-M2-01）单测：cc 知会分流 / 待办列表排除知会 / superior·form 显式拒绝 / 去兜底管理员。
 *
 * <p>用内存 store 顶替 mapper，不连库；cc 语义按 M3 分工卡 §五 / §14.7，
 * 知会状态按 <b>CEO-20261019-05 冻结为 5（知会未读）/ 6（已读预留）</b>；2/3/4 本域不用。</p>
 *
 * @author 老周
 * @since 2026-10-20
 */
class WorkflowCcNoticeTest {

    /** task.status 域：0 待办 / 1 已办 / 5 知会未读 / 6 知会已读（预留）；2、3、4 保留不用 */
    private static final int TODO = 0;
    private static final int DONE = 1;
    private static final int CC = 5;
    private static final int CC_READ = 6;

    private WfInstanceMapper instanceMapper;
    private WfTaskMapper taskMapper;
    private WfDefMapper defMapper;
    private WfRecordMapper recordMapper;
    private ApplicationEventPublisher eventPublisher;
    private WfUserMapper wfUserMapper;
    private TestService service;

    private final Map<Long, WfTask> taskStore = new LinkedHashMap<>();
    private final Map<Long, WfInstance> instanceStore = new LinkedHashMap<>();
    private final List<WfRecord> recordStore = new ArrayList<>();
    private long idSeq = 1000L;

    /** 分页测试：让 mock 按 SQL 语义（status 等值）过滤内存 store，才能断到 total。 */
    private boolean emulateStatusFilter = false;

    @BeforeAll
    static void initLambdaCache() {
        // LambdaQueryWrapper 需要实体的 TableInfo；纯单测里没有 MyBatis 启动流程，手动初始化一次。
        if (TableInfoHelper.getTableInfo(WfTask.class) == null) {
            TableInfoHelper.initTableInfo(
                    new MapperBuilderAssistant(new MybatisConfiguration(), ""), WfTask.class);
        }
        if (TableInfoHelper.getTableInfo(WfRecord.class) == null) {
            TableInfoHelper.initTableInfo(
                    new MapperBuilderAssistant(new MybatisConfiguration(), ""), WfRecord.class);
        }
    }

    @BeforeEach
    void setUp() {
        instanceMapper = Mockito.mock(WfInstanceMapper.class);
        taskMapper = Mockito.mock(WfTaskMapper.class);
        defMapper = Mockito.mock(WfDefMapper.class);
        recordMapper = Mockito.mock(WfRecordMapper.class);
        eventPublisher = Mockito.mock(ApplicationEventPublisher.class);
        wfUserMapper = Mockito.mock(WfUserMapper.class);
        when(wfUserMapper.selectDeptIdByUserId(anyLong())).thenReturn(42L);

        when(taskMapper.insert(any(WfTask.class))).thenAnswer(inv -> {
            WfTask t = inv.getArgument(0);
            if (t.getId() == null) {
                t.setId(idSeq++);
            }
            taskStore.put(t.getId(), t);
            return 1;
        });
        when(taskMapper.selectById(anyLong())).thenAnswer(inv -> taskStore.get(inv.getArgument(0)));
        when(taskMapper.updateById(any(WfTask.class))).thenAnswer(inv -> {
            WfTask t = inv.getArgument(0);
            taskStore.put(t.getId(), t);
            return 1;
        });
        when(taskMapper.selectGroupTasks(any(), any())).thenAnswer(inv -> {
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
        when(taskMapper.selectDistinctSignGroups(any(), any())).thenAnswer(inv -> {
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
        // revoke 取「当前节点」：在途待办（status=0）按 id 升序；record 侧取最后一条带 node_key 的
        when(taskMapper.selectList(any())).thenAnswer(inv -> {
            List<WfTask> out = new ArrayList<>();
            for (WfTask t : taskStore.values()) {
                if (Integer.valueOf(TODO).equals(t.getStatus())) {
                    out.add(t);
                }
            }
            out.sort((a, b) -> Long.compare(a.getId(), b.getId()));
            return out;
        });
        when(recordMapper.selectList(any())).thenAnswer(inv -> {
            List<WfRecord> out = recordStore.stream()
                    .filter(r -> r.getNodeKey() != null)
                    .sorted((a, b) -> Long.compare(b.getId(), a.getId()))
                    .collect(Collectors.toList());
            return out;
        });
        when(taskMapper.lockInstance(anyLong())).thenReturn(1L);
        when(taskMapper.selectPage(any(), any())).thenAnswer(inv -> {
            Page<WfTask> req = inv.getArgument(0);
            LambdaQueryWrapper<WfTask> wrapper = inv.getArgument(1);
            List<WfTask> matched = new ArrayList<>();
            Integer status = statusConditionOf(wrapper);
            for (WfTask t : taskStore.values()) {
                if (!emulateStatusFilter) {
                    matched.add(t);
                } else if (status != null && status.equals(t.getStatus())) {
                    matched.add(t);
                }
            }
            long total = matched.size();
            int from = (int) Math.min((long) (req.getCurrent() - 1) * req.getSize(), total);
            int to = (int) Math.min((long) from + req.getSize(), total);
            req.setTotal(total);
            req.setRecords(matched.subList(from, to));
            return req;
        });

        when(instanceMapper.insert(any(WfInstance.class))).thenAnswer(inv -> {
            WfInstance i = inv.getArgument(0);
            if (i.getId() == null) {
                i.setId(idSeq++);
            }
            instanceStore.put(i.getId(), i);
            return 1;
        });
        when(instanceMapper.selectById(anyLong())).thenAnswer(inv -> instanceStore.get(inv.getArgument(0)));
        when(instanceMapper.updateById(any(WfInstance.class))).thenAnswer(inv -> {
            WfInstance i = inv.getArgument(0);
            instanceStore.put(i.getId(), i);
            return 1;
        });
        when(instanceMapper.selectBatchIds(any())).thenAnswer(inv -> {
            Collection<Long> ids = inv.getArgument(0);
            List<WfInstance> out = new ArrayList<>();
            for (Long id : ids) {
                WfInstance i = instanceStore.get(id);
                if (i != null) {
                    out.add(i);
                }
            }
            return out;
        });

        when(recordMapper.insert(any(WfRecord.class))).thenAnswer(inv -> {
            WfRecord r = inv.getArgument(0);
            recordStore.add(r);
            return 1;
        });

        service = new TestService(instanceMapper, taskMapper, defMapper, recordMapper, eventPublisher);
        service.setWfUserMapper(wfUserMapper);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // ---------- cc 分流 ----------

    @Test
    @DisplayName("cc 有 assignee：只建 status=5 知会任务，绝不建 status=0 待办，且不阻塞推进")
    void ccWithAssigneeCreatesNoticeNotTodo() {
        stubDef(ccToEnd());
        Long iid = service.start(startCmd());

        List<WfTask> tasks = tasksOf(iid);
        assertEquals(1, tasks.size(), "cc 只应产出 1 条知会任务");
        WfTask cc = tasks.get(0);
        assertEquals(CC, cc.getStatus(), "cc 任务状态必须是 5（知会未读）");
        assertEquals(31L, cc.getAssigneeId());
        assertEquals("cc1", cc.getNodeKey());
        assertNull(cc.getSignGroup(), "知会任务不得带 sign_group，否则会污染会签分母");
        assertNull(cc.getDueTime(), "知会任务不参与催办，due_time 必须为空");

        // 硬断言：整个实例里一条 status=0 都不许有（不接受「看代码觉得对」）
        assertEquals(0, countStatus(iid, TODO), "cc 节点禁止产生 status=0 待办");
        // CEO-20261019-05：有收件人时靠 status=5 知会任务进「抄送箱」可见，不再另写 record
        assertEquals(0, ccRecords().size(), "有收件人时不应再写 cc record（避免时间线噪音）");
        assertEquals(1, instanceStore.get(iid).getStatus(), "cc 不阻塞，后继是 end，应直接通过");
    }

    @Test
    @DisplayName("cc 无 assignee：只写 record 不建任务（契约 B 条）")
    void ccWithoutAssigneeWritesRecordOnly() {
        stubDef(ccWithoutAssigneeToEnd());
        Long iid = service.start(startCmd());

        assertEquals(0, tasksOf(iid).size(), "assignee=null 的 cc 不得建任何任务");
        List<WfRecord> ccs = ccRecords();
        assertEquals(1, ccs.size(), "无收件人的 cc 必须留一条 record，否则等于静默丢弃");
        assertEquals("抄送知会", ccs.get(0).getNodeName());
        assertEquals("cc1", ccs.get(0).getNodeKey(), "record 必须带 node_key，否则时间线按节点归类会断");
        assertTrue(ccs.get(0).getOpinion().contains("未配置收件人"), ccs.get(0).getOpinion());
    }

    @Test
    @DisplayName("cc 后接 approve：同事务生成后继待办，不阻塞")
    void ccDoesNotBlockNextApprove() {
        stubDef(ccThenApprove());
        Long iid = service.start(startCmd());

        List<WfTask> tasks = tasksOf(iid);
        assertEquals(2, tasks.size(), "cc 知会 + 后继 approve 待办应同事务生成");
        assertEquals(1, countStatus(iid, TODO), "后继 approve 必须有一条待办");
        assertEquals(1, countStatus(iid, CC), "cc 知会任务只有一条");
        assertEquals(0, instanceStore.get(iid).getStatus(), "实例仍在审批中");

        WfTask todo = firstByStatus(iid, TODO);
        assertEquals("a1", todo.getNodeKey());
        assertEquals(1L, todo.getAssigneeId());

        loginAs(1L);
        service.handle(todo.getId(), "agree", "同意");
        assertEquals(1, instanceStore.get(iid).getStatus(), "cc 不挡路，审批后正常结束");
    }

    @Test
    @DisplayName("cc 在会签后：不阻塞收敛推进，且不计入会签分母")
    void ccAfterCountersignNotCountedInGroup() {
        service.assigneesByNode.put("cs", List.of(11L, 12L));
        stubDef(countersignThenCcThenApprove());
        Long iid = service.start(startCmd());

        List<WfTask> group = tasksOf(iid);
        assertEquals(2, group.size());
        assertEquals("cs#1", group.get(0).getSignGroup());

        loginAs(11L);
        service.handle(group.get(0).getId(), "agree", "ok");
        assertEquals(0, instanceStore.get(iid).getStatus(), "1/2 未收敛，应继续等待");

        loginAs(12L);
        service.handle(group.get(1).getId(), "agree", "ok");

        // 会签收敛后 → cc → a1，同事务：知会 1 条 + 后继待办 1 条
        assertEquals(1, countStatus(iid, CC), "cc 只有 1 个接收人，应只建 1 条知会");
        assertEquals(1, countStatus(iid, TODO), "会签收敛后必须继续推进到 a1");
        WfTask next = firstByStatus(iid, TODO);
        assertEquals("a1", next.getNodeKey());
        assertEquals(13L, next.getAssigneeId());

        List<WfTask> groupAfter = tasksOf(iid).stream()
                .filter(t -> "cs#1".equals(t.getSignGroup())).collect(Collectors.toList());
        assertEquals(2, groupAfter.size(), "知会任务不得进入会签分组（分母只认 sign_group）");
        assertTrue(groupAfter.stream().allMatch(t -> Integer.valueOf(DONE).equals(t.getStatus())),
                "会签组成员应全部已办");
    }

    @Test
    @DisplayName("cc 节点缺少后继：显式 500，不静默结束")
    void ccWithoutNextFailsFast() {
        stubDef(ccWithoutNext());
        BizException ex = assertThrows(BizException.class, () -> service.start(startCmd()));
        assertEquals(500, ex.getCode());
    }

    // ---------- 待办/已办列表排除知会（SQL 级，断 total） ----------

    @Test
    @DisplayName("pageTasks：14 条任务(10 待办+2 知会+2 已读预留)，pageSize=5 → total=10、两页各 5 条、无 5/6")
    void pageTasksExcludesNoticeTasks() {
        emulateStatusFilter = true;
        Long userId = 7L;
        Long iid = seedInstance();
        for (int i = 0; i < 10; i++) {
            seedTask(iid, userId, TODO, "n" + i, LocalDateTime.now().plusSeconds(i));
        }
        seedTask(iid, userId, CC, "cc1", LocalDateTime.now().plusSeconds(100));
        seedTask(iid, userId, CC, "cc2", LocalDateTime.now().plusSeconds(101));
        // 6 = 知会已读（批一不产生，但分页必须一并排除，防止后续开读态时漏排）
        seedTask(iid, userId, CC_READ, "cc3", LocalDateTime.now().plusSeconds(102));
        seedTask(iid, userId, CC_READ, "cc4", LocalDateTime.now().plusSeconds(103));

        TodoQuery q1 = new TodoQuery();
        q1.setPageNum(1);
        q1.setPageSize(5);
        PageResult<WfTaskVO> p1 = service.pageTodo(q1, userId);

        assertEquals(10L, p1.getTotal(), "total 必须只算 10 条待办（知会 5/6 在 SQL where 内排除）");
        assertEquals(5, p1.getRows().size());
        assertFalse(p1.getRows().stream().anyMatch(v -> Integer.valueOf(CC).equals(v.getStatus())),
                "第一页不得出现 status=5");

        TodoQuery q2 = new TodoQuery();
        q2.setPageNum(2);
        q2.setPageSize(5);
        PageResult<WfTaskVO> p2 = service.pageTodo(q2, userId);
        assertEquals(10L, p2.getTotal());
        assertEquals(5, p2.getRows().size());
        assertEquals(2, (int) Math.ceil(p1.getTotal() / 5.0), "total=10/pageSize=5 → 总页数应为 2");
        assertFalse(p2.getRows().stream().anyMatch(v -> Integer.valueOf(CC).equals(v.getStatus())
                || Integer.valueOf(CC_READ).equals(v.getStatus())), "两页都不得出现 5/6");

        // 已办同样不得混入知会（M3 不做知会已读，已办 total 恒 0）
        PageResult<WfTaskVO> done = service.pageDone(new TodoQuery(), userId);
        assertEquals(0L, done.getTotal(), "知会任务不得计入已办");

        // SQL 级证据：待办/已办两次查询的状态条件都必须是「白名单 + 显式排除 5/6」
        ArgumentCaptor<LambdaQueryWrapper> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(taskMapper, Mockito.atLeastOnce()).selectPage(any(), captor.capture());
        List<Integer> whitelists = new ArrayList<>();
        for (LambdaQueryWrapper<?> wrapper : captor.getAllValues()) {
            String segment = wrapper.getSqlSegment();
            assertTrue(segment.contains("status IN"), "查询必须是 SQL 级 status 白名单：" + segment);
            assertTrue(segment.contains("status NOT IN"), "查询必须显式排除知会 5/6：" + segment);
            whitelists.add(statusConditionOf((LambdaQueryWrapper<WfTask>) wrapper));
        }
        assertTrue(whitelists.contains(TODO) && whitelists.contains(DONE),
                "待办白名单=0、已办白名单=1，实际=" + whitelists);
        assertFalse(whitelists.stream().anyMatch(v -> v == CC || v == CC_READ),
                "白名单里永远不许出现知会状态 5/6，实际=" + whitelists);
    }

    @Test
    @DisplayName("cc 多收件人：每人一条 status=5，且不写 cc record（CEO-20261019-05 口径）")
    void ccWithRecipientsWritesNoRecord() {
        service.assigneesByNode.put("cc1", List.of(31L, 32L));
        stubDef(ccToEnd());
        Long iid = service.start(startCmd());

        assertEquals(2, countStatus(iid, CC), "2 个收件人应各建 1 条 status=5");
        assertEquals(0, ccRecords().size(), "有收件人时不写 record，可见性由抄送箱承担");
        List<WfTask> ccTasks = tasksOf(iid).stream()
                .filter(t -> "cc1".equals(t.getNodeKey())).collect(Collectors.toList());
        assertEquals(2, ccTasks.size(), "知会任务必须落 WfTask（只写 record 会导致抄送白送）");
        assertEquals(List.of(31L, 32L), ccTasks.stream().map(WfTask::getAssigneeId).collect(Collectors.toList()),
                "每条知会任务的 assignee_id 必须是收件人本人");
        assertTrue(ccTasks.stream().allMatch(t -> t.getDueTime() == null), "知会不生成 due_time（C5）");
        assertTrue(ccTasks.stream().allMatch(t -> t.getSignGroup() == null), "知会不进会签分组");
    }

    // ---------- record.node_key（有列无值修复） ----------

    @Test
    @DisplayName("record.node_key：发起落 \"start\"，不再是有列无值")
    void startRecordCarriesStartNodeKey() {
        stubDef(ccToEnd());
        service.start(startCmd());

        WfRecord submit = recordStore.stream()
                .filter(r -> "submit".equals(r.getAction())).findFirst().orElseThrow();
        assertEquals("start", submit.getNodeKey(), "发起 record 的 node_key 必须是 start");
    }

    @Test
    @DisplayName("record.node_key：审批动作落任务节点 key")
    void handleRecordCarriesTaskNodeKey() {
        stubDef(ccThenApprove());
        Long iid = service.start(startCmd());
        WfTask todo = firstByStatus(iid, TODO);

        loginAs(1L);
        service.handle(todo.getId(), "agree", "同意");

        WfRecord agree = recordStore.stream()
                .filter(r -> "agree".equals(r.getAction())).findFirst().orElseThrow();
        assertEquals("a1", agree.getNodeKey());
        assertEquals(todo.getNodeKey(), agree.getNodeKey(), "record 必须带出任务节点 key");
    }

    @Test
    @DisplayName("record.node_key：转办落任务节点 key")
    void transferRecordCarriesTaskNodeKey() {
        stubDef(ccThenApprove());
        Long iid = service.start(startCmd());
        WfTask todo = firstByStatus(iid, TODO);

        loginAs(1L);
        service.transfer(todo.getId(), 2L, "请接手");

        WfRecord transfer = recordStore.stream()
                .filter(r -> "transfer".equals(r.getAction())).findFirst().orElseThrow();
        assertEquals("a1", transfer.getNodeKey(), "转办也要能按节点回溯");
    }

    @Test
    @DisplayName("record.node_key：撤销落「撤销时的当前节点」key，不再是 null")
    void revokeRecordCarriesCurrentNodeKey() {
        stubDef(ccThenApprove());
        Long iid = service.start(startCmd());

        loginAs(1L);
        service.revoke(iid, 1L);

        WfRecord revoke = recordStore.stream()
                .filter(r -> "revoke".equals(r.getAction())).findFirst().orElseThrow();
        assertEquals("a1", revoke.getNodeKey(), "撤销也要能按节点归因：取在途待办所在节点");
    }

    @Test
    @DisplayName("record.node_key：无在途待办时回退时间线最后一条带 node_key 的记录（不写空）")
    void revokeFallsBackToLastRecordNodeKey() {
        stubDef(ccThenApprove());
        Long iid = service.start(startCmd());
        // 模拟「在途待办查不到」：如会签收敛间隙、或历史存量 node_key 全空（DB 实测 58/58 NULL）
        when(taskMapper.selectList(any())).thenAnswer(inv -> new ArrayList<WfTask>());

        loginAs(1L);
        service.revoke(iid, 1L);

        WfRecord revoke = recordStore.stream()
                .filter(r -> "revoke".equals(r.getAction())).findFirst().orElseThrow();
        assertEquals("start", revoke.getNodeKey(), "回退到时间线最后一条带 node_key 的记录");
    }

    /**
     * CEO 硬条件①：6 动作**一条参数化用例 6 组入参**，直调 {@code writeRecord}，不依赖 return API。
     * 散成 6 个用例不算。
     */
    @ParameterizedTest(name = "[{index}] action={0} → node_key={1}")
    @CsvSource({
            "submit,start",
            "agree,a1",
            "reject,a1",
            "transfer,a1",
            "revoke,a1",
            "return,a1",
    })
    @DisplayName("writeRecord：6 动作均落 node_key（参数化，6 组入参）")
    void writeRecordPersistsNodeKeyForAllSixActions(String action, String nodeKey) {
        assertEquals(nodeKey, invokeWriteRecord(778L, nodeKey, action).getNodeKey(),
                "动作 " + action + " 的 node_key 必须实写");
    }

    private WfRecord invokeWriteRecord(Long instanceId, String nodeKey, String action) {
        try {
            java.lang.reflect.Method m = WorkflowServiceImpl.class.getDeclaredMethod("writeRecord",
                    Long.class, Long.class, String.class, String.class, Long.class, String.class, String.class);
            m.setAccessible(true);
            m.invoke(service, instanceId, null, "节点名", nodeKey, 1L, action, "测试意见");
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("反射调用 writeRecord 失败", e);
        }
        return recordStore.stream()
                .filter(r -> instanceId.equals(r.getInstanceId()) && action.equals(r.getAction()))
                .findFirst().orElseThrow(() -> new AssertionError("未写出 " + action + " 记录"));
    }

    // ---------- vars_json._sys.startByDeptId（CEO 19:5x 令） ----------

    @Test
    @DisplayName("vars_json：客户端伪造 _sys.startByDeptId 被服务端真值覆盖")
    void varsJsonOverwritesClientStartByDeptId() {
        stubDef(ccToEnd());
        StartFlowCmd cmd = startCmd();
        Map<String, Object> vars = new LinkedHashMap<>();
        Map<String, Object> fake = new LinkedHashMap<>();
        fake.put("startByDeptId", 999);
        vars.put("_sys", fake);
        vars.put("amount", 100);
        cmd.setVariables(vars);

        Long iid = service.start(cmd);

        Map<String, Object> got = varsOf(iid);
        assertEquals(100, got.get("amount"), "普通变量必须原样保留");
        Map<String, Object> sys = asMap(got.get("_sys"));
        assertEquals(42L, ((Number) sys.get("startByDeptId")).longValue(), "客户端传 999 必须被服务端查得部门覆盖");
    }

    @Test
    @DisplayName("vars_json：整棵 _sys 子树被丢弃（非白名单键也不得落库）")
    void varsJsonDropsWholeSysSubtree() {
        stubDef(ccToEnd());
        StartFlowCmd cmd = startCmd();
        Map<String, Object> vars = new LinkedHashMap<>();
        Map<String, Object> fake = new LinkedHashMap<>();
        fake.put("startByDeptId", 999);
        fake.put("anythingElse", "leak");
        vars.put("_sys", fake);
        vars.put("_sys.evil", "x");
        cmd.setVariables(vars);

        Long iid = service.start(cmd);

        Map<String, Object> got = varsOf(iid);
        assertFalse(got.containsKey("_sys.evil"), "点号形式的 _sys.* 也必须丢弃");
        Map<String, Object> sys = asMap(got.get("_sys"));
        assertEquals(1, sys.size(), "服务端只写白名单键，客户端塞的 anythingElse 不得落库：" + sys);
        assertFalse(sys.containsKey("anythingElse"));
    }

    private Map<String, Object> varsOf(Long instanceId) {
        WfInstance inst = instanceStore.get(instanceId);
        assertNotNull(inst, "实例应已落库");
        assertNotNull(inst.getVarsJson(), "vars_json 不应为空");
        try {
            return new ObjectMapper().readValue(inst.getVarsJson(), new TypeReference<Map<String, Object>>() { });
        } catch (Exception e) {
            throw new AssertionError("vars_json 解析失败：" + inst.getVarsJson(), e);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object o) {
        assertTrue(o instanceof Map, "_sys 应为对象，实际=" + o);
        return (Map<String, Object>) o;
    }

    @Test
    @DisplayName("§14.7 护栏：superior 被拒时审计字段齐全（defKey/nodeKey/nodeType/assigneeType/requestId）")
    void superiorRejectionCarriesAuditFields() {
        stubDef(ccWithType("superior"));
        BizException ex = assertThrows(BizException.class, () -> service.start(startCmd()));
        assertEquals(400, ex.getCode());

        Map<String, Object> audit = service.auditFor(superiorNode(), ex.getMessage());
        assertEquals("k", audit.get("defKey"), "defKey 必须留痕");
        assertEquals("cc1", audit.get("nodeKey"), "nodeKey 必须留痕");
        assertEquals("cc", audit.get("nodeType"));
        assertEquals("superior", audit.get("assigneeType"));
        assertNotNull(audit.get("requestId"), "requestId 字段必须存在（无请求上下文时为 \"-\"）");
        assertTrue(String.valueOf(audit.get("reason")).contains("superior"));
    }

    // ---------- superior / form / 未知类型 / 去兜底 ----------

    @Test
    @DisplayName("superior：显式 400「本期不支持」，且不建任何任务")
    void superiorAssigneeRejected() {
        stubDef(assigneeGraph("superior"));
        BizException ex = assertThrows(BizException.class, () -> service.start(startCmd()));
        assertEquals(400, ex.getCode());
        assertTrue(ex.getMessage().contains("本期不支持的处理人类型：superior"), ex.getMessage());
        assertTrue(taskStore.isEmpty(), "拒绝时不得留下任何任务（尤其不得兜底管理员）");
    }

    @Test
    @DisplayName("form：显式 400「本期不支持」，且不建任何任务")
    void formAssigneeRejected() {
        stubDef(assigneeGraph("form"));
        BizException ex = assertThrows(BizException.class, () -> service.start(startCmd()));
        assertEquals(400, ex.getCode());
        assertTrue(ex.getMessage().contains("本期不支持的处理人类型：form"), ex.getMessage());
        assertTrue(taskStore.isEmpty(), "拒绝时不得留下任何任务");
    }

    @Test
    @DisplayName("未知处理人类型：400，不静默转管理员")
    void unknownAssigneeTypeRejected() {
        stubDef(assigneeGraph("weird_type"));
        BizException ex = assertThrows(BizException.class, () -> service.start(startCmd()));
        assertEquals(400, ex.getCode());
        assertTrue(ex.getMessage().contains("未知的处理人类型"), ex.getMessage());
        assertTrue(taskStore.isEmpty());
    }

    @Test
    @DisplayName("role 未接解析：显式失败（不再兜底 DEFAULT_APPROVER_ID=1）")
    void roleAssigneeFailsLoudlyInsteadOfFallingBackToAdmin() {
        stubDef(assigneeGraph("role"));
        BizException ex = assertThrows(BizException.class, () -> service.start(startCmd()));
        assertEquals(500, ex.getCode());
        assertTrue(ex.getMessage().contains("AssigneeResolver"), ex.getMessage());
        assertFalse(taskStore.values().stream().anyMatch(t -> Long.valueOf(1L).equals(t.getAssigneeId())),
                "禁止再出现「管理员替你审」的兜底任务");
    }

    @Test
    @DisplayName("cc 节点 superior 处理人：同样显式 400（cc 不走后门）")
    void ccSuperiorAssigneeRejected() {
        stubDef(ccWithType("superior"));
        BizException ex = assertThrows(BizException.class, () -> service.start(startCmd()));
        assertEquals(400, ex.getCode());
        assertTrue(taskStore.isEmpty(), "cc 的 superior 也必须拒绝，不得建知会任务");
    }

    @Test
    @DisplayName("v1 线性定义缺具体处理人：显式 400，不兜底管理员")
    void v1NodeWithoutAssigneeFailsLoudly() {
        WfDef def = new WfDef();
        def.setId(9L);
        def.setDefKey("k");
        def.setVersion(1);
        def.setStatus(1);
        def.setGraphJson(null);
        def.setNodeJson("[{\"nodeName\":\"部门负责人审批\",\"assigneeType\":\"user\"}]");
        when(defMapper.selectOne(any())).thenReturn(def);

        BizException ex = assertThrows(BizException.class, () -> service.start(startCmd()));
        assertEquals(400, ex.getCode());
        assertTrue(ex.getMessage().contains("缺少用户ID"), ex.getMessage());
        assertFalse(taskStore.values().stream().anyMatch(t -> Long.valueOf(1L).equals(t.getAssigneeId())));
    }

    // ---------- 工具 ----------

    private void loginAs(Long uid) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(uid, null));
    }

    private Long seedInstance() {
        WfInstance i = new WfInstance();
        i.setDefKey("k");
        i.setBizType("oa_apply");
        i.setBizId(9L);
        i.setTitle("测试单");
        i.setStatus(0);
        i.setStartBy(7L);
        i.setStartTime(LocalDateTime.now());
        i.setId(idSeq++);
        instanceStore.put(i.getId(), i);
        return i.getId();
    }

    private void seedTask(Long instanceId, Long assigneeId, int status, String nodeKey, LocalDateTime createTime) {
        WfTask t = new WfTask();
        t.setId(idSeq++);
        t.setInstanceId(instanceId);
        t.setNodeName(nodeKey);
        t.setNodeKey(nodeKey);
        t.setAssigneeId(assigneeId);
        t.setStatus(status);
        t.setCreateTime(createTime);
        taskStore.put(t.getId(), t);
    }

    private List<WfRecord> ccRecords() {
        return recordStore.stream().filter(r -> "cc".equals(r.getAction())).collect(Collectors.toList());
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

    private long countStatus(Long instanceId, int status) {
        return tasksOf(instanceId).stream().filter(t -> Integer.valueOf(status).equals(t.getStatus())).count();
    }

    private WfTask firstByStatus(Long instanceId, int status) {
        List<WfTask> hit = tasksOf(instanceId).stream()
                .filter(t -> Integer.valueOf(status).equals(t.getStatus())).collect(Collectors.toList());
        assertEquals(1, hit.size(), "期望恰好 1 条 status=" + status);
        return hit.get(0);
    }

    private void stubDef(String graphJson) {
        WfDef def = new WfDef();
        def.setId(7L);
        def.setDefKey("k");
        def.setVersion(1);
        def.setStatus(1);
        def.setGraphJson(graphJson);
        when(defMapper.selectOne(any())).thenReturn(def);
    }

    private StartFlowCmd startCmd() {
        StartFlowCmd cmd = new StartFlowCmd();
        cmd.setFlowKey("k");
        cmd.setBizType("oa_apply");
        cmd.setBizId(9L);
        cmd.setTitle("测试单");
        return cmd;
    }

    /** 从 wrapper 里取出「白名单状态」：剔除显式 `NOT IN (5,6)` 那两位。 */
    private static Integer statusConditionOf(LambdaQueryWrapper<WfTask> wrapper) {
        // MP 的 wrapper 只有在渲染 SQL 时才把参数物化进 paramNameValuePairs
        wrapper.getSqlSegment();
        List<Integer> ints = wrapper.getParamNameValuePairs().values().stream()
                .filter(Integer.class::isInstance).map(Integer.class::cast).collect(Collectors.toList());
        ints.remove(Integer.valueOf(CC));
        ints.remove(Integer.valueOf(CC_READ));
        if (!ints.isEmpty()) {
            return ints.get(0);
        }
        for (Object v : wrapper.getParamNameValuePairs().values()) {
            if (v instanceof Collection) {
                for (Object o : (Collection<?>) v) {
                    if (o instanceof Integer) {
                        return (Integer) o;
                    }
                }
            }
        }
        return null;
    }

    private String ccToEnd() {
        return graph(
                node("start", "\"type\":\"start\",\"next\":\"cc1\""),
                node("cc1", "\"type\":\"cc\",\"name\":\"抄送知会\",\"assignee\":{\"type\":\"user\",\"value\":31},\"next\":\"end\""),
                node("end", "\"type\":\"end\""));
    }

    private String ccWithoutAssigneeToEnd() {
        return graph(
                node("start", "\"type\":\"start\",\"next\":\"cc1\""),
                node("cc1", "\"type\":\"cc\",\"name\":\"抄送知会\",\"next\":\"end\""),
                node("end", "\"type\":\"end\""));
    }

    private String ccThenApprove() {
        return graph(
                node("start", "\"type\":\"start\",\"next\":\"cc1\""),
                node("cc1", "\"type\":\"cc\",\"name\":\"抄送知会\",\"assignee\":{\"type\":\"user\",\"value\":31},\"next\":\"a1\""),
                node("a1", "\"type\":\"approve\",\"name\":\"部门审批\",\"assignee\":{\"type\":\"user\",\"value\":1},\"next\":\"end\""),
                node("end", "\"type\":\"end\""));
    }

    private String countersignThenCcThenApprove() {
        return graph(
                node("start", "\"type\":\"start\",\"next\":\"cs\""),
                node("cs", "\"type\":\"countersign\",\"name\":\"总经理会签\",\"assignee\":{\"type\":\"role\",\"value\":99},"
                        + "\"countersign\":{\"mode\":\"all\"},\"next\":\"cc1\""),
                node("cc1", "\"type\":\"cc\",\"name\":\"抄送知会\",\"assignee\":{\"type\":\"user\",\"value\":31},\"next\":\"a1\""),
                node("a1", "\"type\":\"approve\",\"name\":\"部门审批\",\"assignee\":{\"type\":\"user\",\"value\":13},\"next\":\"end\""),
                node("end", "\"type\":\"end\""));
    }

    private String ccWithoutNext() {
        return graph(
                node("start", "\"type\":\"start\",\"next\":\"cc1\""),
                node("cc1", "\"type\":\"cc\",\"name\":\"抄送知会\",\"assignee\":{\"type\":\"user\",\"value\":31}"),
                node("end", "\"type\":\"end\""));
    }

    private String assigneeGraph(String assigneeType) {
        String assignee = "user".equals(assigneeType)
                ? "{\"type\":\"user\",\"value\":21}"
                : "{\"type\":\"" + assigneeType + "\"}";
        return graph(
                node("start", "\"type\":\"start\",\"next\":\"a1\""),
                node("a1", "\"type\":\"approve\",\"name\":\"审批\",\"assignee\":" + assignee + ",\"next\":\"end\""),
                node("end", "\"type\":\"end\""));
    }

    private GraphNode superiorNode() {
        GraphNode n = new GraphNode();
        n.setKey("cc1");
        n.setType("cc");
        GraphNode.Assignee a = new GraphNode.Assignee();
        a.setType("superior");
        n.setAssignee(a);
        return n;
    }

    private String ccWithType(String assigneeType) {
        return graph(
                node("start", "\"type\":\"start\",\"next\":\"cc1\""),
                node("cc1", "\"type\":\"cc\",\"name\":\"抄送知会\",\"assignee\":{\"type\":\"" + assigneeType + "\"},\"next\":\"end\""),
                node("end", "\"type\":\"end\""));
    }

    private static String node(String key, String body) {
        return "{\"key\":\"" + key + "\"," + body + "}";
    }

    private static String graph(String... nodes) {
        return "{\"version\":2,\"nodes\":[" + String.join(",", nodes) + "]}";
    }

    /** 可注入多签署人集合的测试用实现（会签场景需要 >1 处理人）。 */
    static class TestService extends WorkflowServiceImpl {

        final Map<String, List<Long>> assigneesByNode = new LinkedHashMap<>();

        TestService(WfInstanceMapper i, WfTaskMapper t, WfDefMapper d, WfRecordMapper r,
                    ApplicationEventPublisher e) {
            super(i, t, d, r, e, null,
                    new ConditionEvaluatorImpl(), new CounterSignConvergerImpl(), new WfGraphCodec());
        }

        Map<String, Object> auditFor(GraphNode node, String reason) {
            WfInstance inst = new WfInstance();
            inst.setDefKey("k");
            return superiorRejectionAudit(inst, node, reason);
        }

        @Override
        protected List<Long> resolveAssignees(GraphNode node) {
            List<Long> fixed = node == null ? null : assigneesByNode.get(node.getKey());
            return fixed != null ? fixed : super.resolveAssignees(node);
        }
    }
}
