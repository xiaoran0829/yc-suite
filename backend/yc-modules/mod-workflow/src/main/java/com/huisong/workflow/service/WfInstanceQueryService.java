package com.huisong.workflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.huisong.common.exception.BizException;
import com.huisong.framework.datascope.DataScopeProvider;
import com.huisong.workflow.dto.GraphModel;
import com.huisong.workflow.dto.GraphNode;
import com.huisong.workflow.dto.IdName;
import com.huisong.workflow.dto.TaskActionsVO;
import com.huisong.workflow.dto.WfInstanceDetailVO;
import com.huisong.workflow.dto.WfTaskVO;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 实例详情 / 任务动作查询（M3 批一 U2 #1：{@code DEF_MISSING} 孤儿口径）。
 *
 * <p><b>只读</b>：本类一条写 SQL 都不打。查询按卡 §14.1 要求批量取（instance / def / tasks / records），
 * 禁 N+1；空段返回 {@code []}。</p>
 *
 * <p>孤儿实例（{@code def_id IS NULL}，或按版本锁 {@code (def_key,def_version)} 取不到定义行）：
 * 详情仍 <b>200</b>，{@code graph=null}、{@code nodes=[]}、{@code defMissing=true}，
 * {@code tasks[]}/{@code records[]} 照常返回（令单 L7-1，卡 §19.10.1）；{@code /actions} 返回
 * {@code actions=[]} + {@code denyCode=DEF_MISSING}，<b>不抛 409</b>（L7-2）。</p>
 *
 * <p>可见性：读口按干系人（发起人 + 当前/历史处理人 + 超管），非干系人与不存在实例一律 <b>404</b>
 * ——与 {@code WorkflowServiceImpl.listRecords} 同口径（不泄露存在性）。</p>
 *
 * @author 老周
 * @since 2026-10-20
 */
@Service
public class WfInstanceQueryService {

    private static final Logger log = LoggerFactory.getLogger(WfInstanceQueryService.class);

    private static final ObjectMapper JSON = new ObjectMapper();

    private static final int TASK_TODO = 0;

    private static final int INST_APPROVING = 0;
    private static final int INST_PASSED = 1;
    private static final int INST_REJECTED = 2;
    private static final int INST_REVOKED = 3;

    private static final String TYPE_CONDITION = "condition";
    private static final String TYPE_CC = "cc";

    private static final String NODE_STATUS_PENDING = "pending";
    private static final String NODE_STATUS_DONE = "done";
    private static final String NODE_STATUS_SKIPPED = "skipped";
    private static final String NODE_STATUS_REJECTED = "rejected";

    private static final String SYS_VAR_PREFIX = "_sys";
    private static final String VAR_START_BY_DEPT_ID = "startByDeptId";

    private static final String MSG_INSTANCE_NOT_FOUND = "流程实例不存在";
    private static final String MSG_TASK_NOT_FOUND = "待办任务不存在或已删除";

    private final WfInstanceMapper instanceMapper;
    private final WfTaskMapper taskMapper;
    private final WfDefMapper defMapper;
    private final WfRecordMapper recordMapper;
    private final WfPeopleMapper peopleMapper;
    private final WfGraphCodec graphCodec;
    private final ObjectProvider<DataScopeProvider> dataScopeProviderHolder;

    public WfInstanceQueryService(WfInstanceMapper instanceMapper,
                                  WfTaskMapper taskMapper,
                                  WfDefMapper defMapper,
                                  WfRecordMapper recordMapper,
                                  WfPeopleMapper peopleMapper,
                                  WfGraphCodec graphCodec,
                                  ObjectProvider<DataScopeProvider> dataScopeProviderHolder) {
        this.instanceMapper = instanceMapper;
        this.taskMapper = taskMapper;
        this.defMapper = defMapper;
        this.recordMapper = recordMapper;
        this.peopleMapper = peopleMapper;
        this.graphCodec = graphCodec;
        this.dataScopeProviderHolder = dataScopeProviderHolder;
    }

    // ---------- 详情 ----------

    /**
     * {@code GET /wf/instances/{id}}。
     *
     * @param instanceId 实例 id
     * @param viewerId   当前用户（无会话为 null）
     * @return 四段详情 + {@code graph}/{@code defMissing}
     */
    public WfInstanceDetailVO detail(Long instanceId, Long viewerId) {
        WfInstance instance = requireVisibleInstance(instanceId, viewerId);

        boolean defMissing = isDefMissing(instance);
        WfDef def = defMissing ? null : currentDef(instance);
        GraphModel graph = def == null ? null : graphOf(def);

        List<WfTask> tasks = taskMapper.selectList(new LambdaQueryWrapper<WfTask>()
                .eq(WfTask::getInstanceId, instance.getId())
                .orderByAsc(WfTask::getId));
        List<WfRecord> records = recordMapper.selectList(new LambdaQueryWrapper<WfRecord>()
                .eq(WfRecord::getInstanceId, instance.getId())
                .orderByAsc(WfRecord::getRecordTime)
                .orderByAsc(WfRecord::getId));

        Map<Long, String> names = namesOf(instance, tasks);

        WfInstanceDetailVO vo = new WfInstanceDetailVO();
        vo.setGraph(graph);
        vo.setDefMissing(defMissing);
        vo.setInstance(buildInstance(instance, def, graph, tasks, names));
        vo.setTasks(toTaskVOs(tasks, instance));
        vo.setRecords(records);
        vo.setNodes(defMissing ? Collections.emptyList() : buildNodes(graph, tasks, names));
        return vo;
    }

    // ---------- 任务动作 ----------

    /**
     * {@code GET /wf/tasks/{id}/actions}。
     *
     * @param taskId   任务 id
     * @param viewerId 当前用户
     * @return 动作判定（孤儿实例：{@code actions=[]} + {@code DEF_MISSING}，不抛 409）
     */
    public TaskActionsVO actions(Long taskId, Long viewerId) {
        if (taskId == null) {
            throw new BizException(404, MSG_TASK_NOT_FOUND);
        }
        WfTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException(404, MSG_TASK_NOT_FOUND);
        }
        WfInstance instance = instanceMapper.selectById(task.getInstanceId());
        if (instance == null) {
            throw new BizException(404, MSG_INSTANCE_NOT_FOUND);
        }

        boolean defMissing = isDefMissing(instance);
        GraphModel graph = defMissing ? null : graphOf(currentDef(instance));
        // 孤儿场景不查退回次数（没有图就没有节点口径），直接按 0 交给策略；策略首判 DEF_MISSING
        int returnCount = 0;
        if (!defMissing) {
            String nodeKey = TaskActionPolicy.resolveNodeKey(graph, task);
            if (StringUtils.hasText(nodeKey)) {
                try {
                    returnCount = recordMapper.countReturnsByNodeKey(instance.getId(), nodeKey);
                } catch (Exception e) {
                    log.warn("退回次数查询失败，按 0 处理 instanceId={} nodeKey={}",
                            instance.getId(), nodeKey, e);
                }
            }
        }

        TaskActionPolicy.Evaluation evaluation =
                TaskActionPolicy.evaluate(task, instance, graph, viewerId, defMissing, returnCount);
        return toActionsVO(evaluation);
    }

    // ---------- 内部：归属 / 定义 / 图 ----------

    /** 读口归属：不存在 / 非干系人一律 404（不泄露存在性），口径同 listRecords。 */
    private WfInstance requireVisibleInstance(Long instanceId, Long viewerId) {
        if (instanceId == null) {
            throw new BizException(404, MSG_INSTANCE_NOT_FOUND);
        }
        WfInstance instance = instanceMapper.selectById(instanceId);
        if (instance == null) {
            throw new BizException(404, MSG_INSTANCE_NOT_FOUND);
        }
        if (viewerId == null) {
            throw new BizException(404, MSG_INSTANCE_NOT_FOUND);
        }
        if (isAdmin(viewerId) || Objects.equals(instance.getStartBy(), viewerId)) {
            return instance;
        }
        Long asAssignee = taskMapper.selectCount(new LambdaQueryWrapper<WfTask>()
                .eq(WfTask::getInstanceId, instanceId)
                .eq(WfTask::getAssigneeId, viewerId));
        if (asAssignee == null || asAssignee <= 0) {
            throw new BizException(404, MSG_INSTANCE_NOT_FOUND);
        }
        return instance;
    }

    /**
     * 定义是否缺失（孤儿实例）。
     *
     * <p>{@code def_id IS NULL} 主判据，兼顾「按 {@code (def_key,def_version)} 取不到定义行」：
     * 两层同时成立才算缺失。只判 def_id 会把仍查得到定义的单子误判为只读；
     * 只看定义行又会让「有 def_key 无定义行」的存量单漏判（主库 {@code yc_wf_def} 0 行）。</p>
     */
    private boolean isDefMissing(WfInstance instance) {
        return instance.getDefId() == null && currentDef(instance) == null;
    }

    /** 版本锁优先取定义（与引擎同口径：{@code def_version} 非空按版本精确，否则取最新已发布）。 */
    private WfDef currentDef(WfInstance instance) {
        if (StringUtils.hasText(instance.getDefKey())) {
            if (instance.getDefVersion() != null) {
                return defMapper.selectOne(new LambdaQueryWrapper<WfDef>()
                        .eq(WfDef::getDefKey, instance.getDefKey())
                        .eq(WfDef::getVersion, instance.getDefVersion())
                        .last("limit 1"));
            }
            WfDef latest = defMapper.selectOne(new LambdaQueryWrapper<WfDef>()
                    .eq(WfDef::getDefKey, instance.getDefKey())
                    .eq(WfDef::getStatus, 1)
                    .orderByDesc(WfDef::getVersion)
                    .last("limit 1"));
            if (latest != null) {
                return latest;
            }
        }
        // 兜底：按 def_id 反查（def_key 缺失的历史行）
        return instance.getDefId() == null ? null : defMapper.selectById(instance.getDefId());
    }

    /** 解析图；失败返回 null（解析坏 ≠ 定义缺失，不能把 defMissing 打成 true）。 */
    private GraphModel graphOf(WfDef def) {
        if (def == null || graphCodec == null) {
            return null;
        }
        try {
            return graphCodec.parse(def.getGraphJson(), def.getNodeJson());
        } catch (Exception e) {
            log.warn("实例定义图解析失败 defKey={} version={}", def.getDefKey(), def.getVersion(), e);
            return null;
        }
    }

    private boolean isAdmin(Long userId) {
        DataScopeProvider provider = dataScopeProviderHolder == null
                ? null : dataScopeProviderHolder.getIfAvailable();
        return provider != null && provider.isAdmin(userId);
    }

    // ---------- 内部：装配 ----------

    private WfInstanceDetailVO.Instance buildInstance(WfInstance instance, WfDef def, GraphModel graph,
                                                      List<WfTask> tasks, Map<Long, String> names) {
        WfInstanceDetailVO.Instance head = new WfInstanceDetailVO.Instance();
        head.setId(instance.getId());
        head.setDefKey(instance.getDefKey());
        head.setDefName(def == null ? null : def.getDefName());
        head.setDefVersion(instance.getDefVersion());
        head.setBizType(instance.getBizType());
        head.setBizId(instance.getBizId());
        head.setTitle(instance.getTitle());
        head.setStartBy(instance.getStartBy());
        head.setStartByName(names.get(instance.getStartBy()));
        head.setStartByDeptId(startByDeptIdOf(instance));
        head.setStatus(instance.getStatus());
        head.setStatusText(statusText(instance.getStatus()));
        head.setStartTime(instance.getStartTime());
        head.setEndTime(instance.getEndTime());

        WfTask current = currentTask(tasks);
        if (current != null) {
            head.setCurrentNodeKey(TaskActionPolicy.resolveNodeKey(graph, current));
            head.setCurrentNodeName(current.getNodeName());
        }
        return head;
    }

    /** 当前在途任务：status=0 的最新一条（没有则 null）。 */
    private WfTask currentTask(List<WfTask> tasks) {
        WfTask current = null;
        for (WfTask t : tasks) {
            if (t.getStatus() != null && t.getStatus() == TASK_TODO) {
                current = t;
            }
        }
        return current;
    }

    private String statusText(Integer status) {
        if (status == null) {
            return null;
        }
        switch (status) {
            case INST_APPROVING:
                return "审批中";
            case INST_PASSED:
                return "已通过";
            case INST_REJECTED:
                return "已驳回";
            case INST_REVOKED:
                return "已撤销";
            case 4:
                // 卡 §14.6：4 已退回「只登记不启用」，批一不产生；真出现也不猜文案
                return "已退回";
            default:
                return String.valueOf(status);
        }
    }

    /** 从 {@code vars_json._sys.startByDeptId} 取发起时部门快照（不实时查库）。 */
    private Long startByDeptIdOf(WfInstance instance) {
        if (!StringUtils.hasText(instance.getVarsJson())) {
            return null;
        }
        try {
            JsonNode root = JSON.readTree(instance.getVarsJson());
            JsonNode sys = root == null ? null : root.get(SYS_VAR_PREFIX);
            JsonNode deptId = sys == null ? null : sys.get(VAR_START_BY_DEPT_ID);
            return deptId == null || deptId.isNull() ? null : deptId.asLong();
        } catch (Exception e) {
            log.warn("实例 vars_json 解析失败，跳过 startByDeptId instanceId={}", instance.getId(), e);
            return null;
        }
    }

    /**
     * 节点段：按图节点顺序输出，状态由任务/记录机械推导（不发明时间）。
     *
     * <p>口径（本提交可证的部分）：任一同节点任务 {@code action=reject} → {@code rejected}；
     * 有任务且无 {@code status=0} → {@code done}；有 {@code status=0} → {@code pending}；
     * 无任务时：condition/cc → {@code skipped}，start/end 按实例状态推断，其余 {@code pending}。
     * 时间取同节点任务的 {@code createTime} 最小 / {@code handleTime} 最大。</p>
     */
    private List<WfInstanceDetailVO.Node> buildNodes(GraphModel graph, List<WfTask> tasks,
                                                     Map<Long, String> names) {
        if (graph == null || graph.getNodes() == null || graph.getNodes().isEmpty()) {
            return Collections.emptyList();
        }
        Map<String, List<WfTask>> byNodeKey = new HashMap<>();
        for (WfTask t : tasks) {
            String key = StringUtils.hasText(t.getNodeKey()) ? t.getNodeKey() : t.getNodeName();
            if (key != null) {
                byNodeKey.computeIfAbsent(key, k -> new ArrayList<>()).add(t);
            }
        }

        List<WfInstanceDetailVO.Node> nodes = new ArrayList<>(graph.getNodes().size());
        for (GraphNode n : graph.getNodes()) {
            List<WfTask> nodeTasks = byNodeKey.get(n.getKey());
            if (nodeTasks == null && StringUtils.hasText(n.getName())) {
                nodeTasks = byNodeKey.get(n.getName());
            }
            WfInstanceDetailVO.Node item = new WfInstanceDetailVO.Node();
            item.setNodeKey(n.getKey());
            item.setNodeName(n.getName());
            item.setNodeType(n.getType());
            item.setStatus(nodeStatus(n, nodeTasks));
            item.setEnteredAt(minCreateTime(nodeTasks));
            item.setFinishedAt(maxHandleTime(nodeTasks));
            item.setPendingCount(pendingCount(nodeTasks));
            item.setAssignees(assigneesOf(nodeTasks, names));
            nodes.add(item);
        }
        return nodes;
    }

    private String nodeStatus(GraphNode node, List<WfTask> nodeTasks) {
        if (nodeTasks != null && !nodeTasks.isEmpty()) {
            boolean rejected = false;
            boolean pending = false;
            for (WfTask t : nodeTasks) {
                if ("reject".equals(t.getAction())) {
                    rejected = true;
                }
                if (t.getStatus() != null && t.getStatus() == TASK_TODO) {
                    pending = true;
                }
            }
            if (rejected) {
                return NODE_STATUS_REJECTED;
            }
            return pending ? NODE_STATUS_PENDING : NODE_STATUS_DONE;
        }
        if (TYPE_CONDITION.equals(node.getType()) || TYPE_CC.equals(node.getType())) {
            return NODE_STATUS_SKIPPED;
        }
        return NODE_STATUS_PENDING;
    }

    private Integer pendingCount(List<WfTask> nodeTasks) {
        if (nodeTasks == null) {
            return 0;
        }
        int count = 0;
        for (WfTask t : nodeTasks) {
            if (t.getStatus() != null && t.getStatus() == TASK_TODO) {
                count++;
            }
        }
        return count;
    }

    private LocalDateTime minCreateTime(List<WfTask> nodeTasks) {
        if (nodeTasks == null) {
            return null;
        }
        LocalDateTime min = null;
        for (WfTask t : nodeTasks) {
            if (t.getCreateTime() != null && (min == null || t.getCreateTime().isBefore(min))) {
                min = t.getCreateTime();
            }
        }
        return min;
    }

    private LocalDateTime maxHandleTime(List<WfTask> nodeTasks) {
        if (nodeTasks == null) {
            return null;
        }
        LocalDateTime max = null;
        boolean anyPending = false;
        for (WfTask t : nodeTasks) {
            if (t.getStatus() != null && t.getStatus() == TASK_TODO) {
                anyPending = true;
            }
            if (t.getHandleTime() != null && (max == null || t.getHandleTime().isAfter(max))) {
                max = t.getHandleTime();
            }
        }
        return anyPending ? null : max;
    }

    private List<WfInstanceDetailVO.Assignee> assigneesOf(List<WfTask> nodeTasks,
                                                          Map<Long, String> names) {
        if (nodeTasks == null || nodeTasks.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> seen = new LinkedHashSet<>();
        List<WfInstanceDetailVO.Assignee> assignees = new ArrayList<>();
        for (WfTask t : nodeTasks) {
            Long id = t.getAssigneeId();
            if (id != null && seen.add(id)) {
                assignees.add(new WfInstanceDetailVO.Assignee(id, names.get(id)));
            }
        }
        return assignees;
    }

    /** 任务段：与待办列表同一 VO（{@code WfTaskVO}），字段口径不改。 */
    private List<WfTaskVO> toTaskVOs(List<WfTask> tasks, WfInstance instance) {
        List<WfTaskVO> vos = new ArrayList<>(tasks.size());
        for (WfTask t : tasks) {
            WfTaskVO vo = new WfTaskVO();
            vo.setId(t.getId());
            vo.setInstanceId(t.getInstanceId());
            vo.setNodeName(t.getNodeName());
            vo.setAssigneeId(t.getAssigneeId());
            vo.setStatus(t.getStatus());
            vo.setAction(t.getAction());
            vo.setOpinion(t.getOpinion());
            vo.setHandleTime(t.getHandleTime());
            vo.setDueTime(t.getDueTime());
            vo.setCreateTime(t.getCreateTime());
            vo.setTitle(instance.getTitle());
            vo.setBizType(instance.getBizType());
            vo.setBizId(instance.getBizId());
            vo.setInstanceStatus(instance.getStatus());
            vo.setStartBy(instance.getStartBy());
            vo.setStartTime(instance.getStartTime());
            vos.add(vo);
        }
        return vos;
    }

    /** 批量取名（发起人 + 全部任务处理人），空集合不打 SQL。 */
    private Map<Long, String> namesOf(WfInstance instance, List<WfTask> tasks) {
        Set<Long> ids = new LinkedHashSet<>();
        if (instance.getStartBy() != null) {
            ids.add(instance.getStartBy());
        }
        for (WfTask t : tasks) {
            if (t.getAssigneeId() != null) {
                ids.add(t.getAssigneeId());
            }
        }
        if (ids.isEmpty() || peopleMapper == null) {
            return Collections.emptyMap();
        }
        Map<Long, String> names = new HashMap<>();
        for (IdName item : peopleMapper.selectNamesByIds(ids)) {
            if (item != null && item.getId() != null) {
                names.put(item.getId(), item.getName());
            }
        }
        return names;
    }

    private TaskActionsVO toActionsVO(TaskActionPolicy.Evaluation evaluation) {
        TaskActionsVO vo = new TaskActionsVO();
        vo.setTaskKind(evaluation.getTaskKind());
        vo.setCanApprove(evaluation.getCanApprove());
        vo.setCanReject(evaluation.getCanReject());
        vo.setCanTransfer(evaluation.getCanTransfer());
        vo.setCanReturn(evaluation.getCanReturn());
        vo.setCanAddSign(evaluation.getCanAddSign());
        vo.setReturnTargets(evaluation.getReturnTargets());
        vo.setActions(evaluation.getActions());
        vo.setDenyCode(evaluation.getDenyCode());
        vo.setDenyReason(evaluation.getDenyReason());
        // 会签进度（卡 §14.5）归 U2 会签/加签那笔；本提交不发明数字
        vo.setCountersignProgress(null);
        return vo;
    }
}
