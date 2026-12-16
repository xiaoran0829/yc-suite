package com.huisong.workflow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.framework.datascope.DataScopeProvider;
import com.huisong.workflow.dto.FlowNode;
import com.huisong.workflow.dto.GraphModel;
import com.huisong.workflow.dto.GraphNode;
import com.huisong.workflow.dto.StartFlowCmd;
import com.huisong.workflow.dto.TodoQuery;
import com.huisong.workflow.dto.WfTaskVO;
import com.huisong.workflow.engine.ConditionEvaluator;
import com.huisong.workflow.engine.ConvergenceResult;
import com.huisong.workflow.engine.CounterSignConverger;
import com.huisong.framework.event.MessageNotify;
import com.huisong.workflow.engine.WfGraphCodec;
import com.huisong.workflow.entity.WfDef;
import com.huisong.workflow.entity.WfInstance;
import com.huisong.workflow.entity.WfRecord;
import com.huisong.workflow.entity.WfTask;
import com.huisong.workflow.event.WorkflowFinishedEvent;
import com.huisong.workflow.event.WorkflowReturnedEvent;
import com.huisong.workflow.mapper.WfDefMapper;
import com.huisong.workflow.mapper.WfInstanceMapper;
import com.huisong.workflow.mapper.WfRecordMapper;
import com.huisong.workflow.mapper.WfTaskMapper;
import com.huisong.workflow.mapper.WfUserMapper;
import com.huisong.workflow.service.TaskActionPolicy;
import com.huisong.workflow.service.WorkflowService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.LinkedHashMap;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 工作流实现（图引擎版）。
 *
 * <p>在 V1.0 线性引擎基线上补齐 M1 图引擎后端：
 * <ul>
 *   <li>{@code advance}：按稳定 {@code key} 定位后继（线性 {@code next} 或 {@code condition.branches}
 *       首命中，无命中走 {@code default}）；到 {@code end} 或无可走后继即流程结束。</li>
 *   <li>会签收敛：{@code countersign} 节点按处理人集合 fan-out 多条 {@link WfTask}（同 {@code sign_group}），
 *       每次 agree/reject 后重估收敛（{@link CounterSignConverger} 三态），收敛后再推进。</li>
 * </ul>
 *
 * <p>兼容：{@code graph_json} 空/坏 → {@link WfGraphCodec} 由 v1 {@code node_json} 合成；
 * 定义缺失或 codec 未装配时退回 v1 线性逻辑。</p>
 *
 * <p>M3 批一：{@code cc} 节点分流——不建 {@code status=0} 待办，只建 {@code status=5} 知会任务
 * （{@code assignee=null} 时只写 record），且不阻塞推进；{@code superior}/{@code form}
 * 处理人本期显式拒绝（400），不再静默兜底管理员。</p>
 *
 * <p>U3：新增 {@code return} 写口（退到直接父节点并重开），并把可见性守卫前置到所有写口；
 * 事件契约新增 {@link WorkflowReturnedEvent}，{@link WorkflowFinishedEvent}/{@link StartFlowCmd} 不变。
 * 加签仍不在本批。</p>
 *
 * @author 老周
 * @since 2026-10-08
 */
@Service
public class WorkflowServiceImpl implements WorkflowService {

    private static final Logger log = LoggerFactory.getLogger(WorkflowServiceImpl.class);

    /**
     * task.status 域（只追加、不改义、不复用；号段已按 CEO-20261019-04 冻结）：
     * 0 待办 / 1 已办 / 5 知会未读 / 6 知会已读（预留）；2、3、4 保留不用。
     *
     * <p>知会任务（5）不参与会签收敛、不计入待办/已办分页、不参与催办；6 为已读预留，
     * 批一不产生，但分页同样排除，防止后续灰度时漏排。</p>
     */
    private static final int TASK_TODO = 0;
    private static final int TASK_DONE = 1;
    /** 知会未读（CEO-20261019-05 冻结；batch1 只产这个态）。 */
    private static final int TASK_CC_UNREAD = 5;
    /** 知会已读（预留，批一不产生；分页一并排除，避免后续开读态时漏排）。 */
    private static final int TASK_CC_READ = 6;
    private static final List<Integer> TASK_CC_STATUSES = List.of(TASK_CC_UNREAD, TASK_CC_READ);

    /** 0审批中 1通过 2驳回 3撤销 */
    private static final int INST_APPROVING = 0;
    private static final int INST_PASSED = 1;
    private static final int INST_REJECTED = 2;
    private static final int INST_REVOKED = 3;

    /** 取不到登录上下文（定时任务/测试）时的兜底操作人，start_by 非空不能空着 */
    private static final long SYSTEM_OPERATOR_ID = 1L;

    private static final String DEFAULT_NODE_NAME = "部门负责人审批";

    private static final String TYPE_START = "start";
    private static final String TYPE_END = "end";
    private static final String TYPE_CONDITION = "condition";
    private static final String TYPE_COUNTERSIGN = "countersign";
    private static final String TYPE_CC = "cc";

    private static final String ASSIGNEE_USER = "user";
    private static final String ASSIGNEE_ROLE = "role";
    private static final String ASSIGNEE_DEPT_LEADER = "dept_leader";
    private static final String ASSIGNEE_DEPT = "dept";
    private static final String ASSIGNEE_SUPERIOR = "superior";
    private static final String ASSIGNEE_FORM = "form";

    private static final String ACTION_AGREE = "agree";
    private static final String ACTION_REJECT = "reject";
    private static final String ACTION_RETURN = "return";
    private static final String ACTION_CANCEL = "cancel";
    private static final String ACTION_CC = "cc";

    /** 写口可见性统一文案：不区分「不存在」与「无权查看」。 */
    private static final String MSG_INSTANCE_NOT_FOUND = "流程实例不存在或无权查看";

    private static final ObjectMapper JSON = new ObjectMapper();

    /** 服务端保留变量前缀：客户端传入的该前缀（含整棵子树）一律丢弃，服务端覆盖写。 */
    private static final String SYS_VAR_PREFIX = "_sys";
    /** 发起人部门快照键（叶子名按 CEO 令统一，`_sys` 前缀保留）。 */
    private static final String VAR_START_BY_DEPT_ID = "startByDeptId";

    private final WfInstanceMapper instanceMapper;
    private final WfTaskMapper taskMapper;
    private final WfDefMapper defMapper;
    private final WfRecordMapper recordMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final ObjectProvider<DataScopeProvider> dataScopeProviderHolder;
    private final ConditionEvaluator conditionEvaluator;
    private final CounterSignConverger counterSignConverger;
    private final WfGraphCodec graphCodec;

    /**
     * 只读用户表（发起人部门快照用）。
     *
     * <p>用 setter 注入而非构造器：本类构造器已被多个单测按位传参，
     * 加构造参数会强制改一批测试；且该依赖只服务 vars_json 快照，缺失时降级为「不写快照」。</p>
     */
    private WfUserMapper wfUserMapper;

    @Autowired(required = false)
    public void setWfUserMapper(WfUserMapper wfUserMapper) {
        this.wfUserMapper = wfUserMapper;
    }

    public WorkflowServiceImpl(WfInstanceMapper instanceMapper,
                               WfTaskMapper taskMapper,
                               WfDefMapper defMapper,
                               WfRecordMapper recordMapper,
                               ApplicationEventPublisher eventPublisher,
                               ObjectProvider<DataScopeProvider> dataScopeProviderHolder,
                               ConditionEvaluator conditionEvaluator,
                               CounterSignConverger counterSignConverger,
                               WfGraphCodec graphCodec) {
        this.instanceMapper = instanceMapper;
        this.taskMapper = taskMapper;
        this.defMapper = defMapper;
        this.recordMapper = recordMapper;
        this.eventPublisher = eventPublisher;
        this.dataScopeProviderHolder = dataScopeProviderHolder;
        this.conditionEvaluator = conditionEvaluator;
        this.counterSignConverger = counterSignConverger;
        this.graphCodec = graphCodec;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long start(StartFlowCmd cmd) {
        if (cmd.getFlowKey() == null || cmd.getFlowKey().isEmpty()) {
            throw new BizException(400, "流程标识不能为空");
        }
        Long operator = currentUserId();
        LocalDateTime now = LocalDateTime.now();

        // 同一业务单据只允许一条进行中实例：双击提交/前端重试会在这里被挡。
        // 数据库还有 uk_wf_instance_running 兜底，应用层这层是为了给友好文案。
        if (StringUtils.hasText(cmd.getBizType()) && cmd.getBizId() != null) {
            Long running = instanceMapper.selectCount(new LambdaQueryWrapper<WfInstance>()
                    .eq(WfInstance::getBizType, cmd.getBizType())
                    .eq(WfInstance::getBizId, cmd.getBizId())
                    .eq(WfInstance::getStatus, INST_APPROVING));
            if (running != null && running > 0) {
                throw new BizException(409, "该单据已有审批中的流程，请勿重复提交");
            }
        }

        // 版本锁：新实例锁定「发起当时」的已发布版本；之后新发布不回漂在途实例
        WfDef def = findLatestPublishedDef(cmd.getFlowKey());

        WfInstance instance = new WfInstance();
        instance.setDefId(def == null ? null : def.getId());
        instance.setDefVersion(def == null ? null : def.getVersion());
        instance.setDefKey(cmd.getFlowKey());
        instance.setBizType(cmd.getBizType());
        instance.setBizId(cmd.getBizId());
        instance.setTitle(cmd.getTitle());
        // CEO 19:5x 令：_sys 是服务端保留子树，客户端传入的整棵 _sys 丢弃，再覆盖写服务端快照
        instance.setVarsJson(writeVars(cmd.getVariables(), operator));
        instance.setStatus(INST_APPROVING);
        instance.setStartBy(operator);
        instance.setStartTime(now);
        instance.setCreateTime(now);
        try {
            instanceMapper.insert(instance);
        } catch (org.springframework.dao.DuplicateKeyException dup) {
            // 并发下两个请求同时通过了上面那次查重，由 uk_wf_instance_running 兜底
            throw new BizException(409, "该单据已有审批中的流程，请勿重复提交");
        }

        GraphModel graph = graphOf(def);
        if (graph == null) {
            // 兼容路径：无 graph 可用时退回 v1 线性（含无定义兜底单节点）
            List<FlowNode> nodes = nodesOf(def);
            WfTask first = buildTask(instance, nodes.get(0), now);
            taskMapper.insert(first);
            notifyAssignee(first);
            log.info("流程发起(线性) instanceId={} flow={} biz={}#{} 首节点={} 处理人={}",
                    instance.getId(), cmd.getFlowKey(), cmd.getBizType(), cmd.getBizId(),
                    first.getNodeName(), first.getAssigneeId());
        } else {
            GraphNode start = graph.startNode();
            if (start == null || !StringUtils.hasText(start.getNext())) {
                throw new BizException(500, "流程图缺少 start 节点或起始后继");
            }
            GraphNode first = graph.node(start.getNext());
            if (first == null) {
                throw new BizException(500, "流程图起始后继节点缺失：" + start.getNext());
            }
            enterNode(instance, graph, first, start.getKey(), now);
            log.info("流程发起(图) instanceId={} flow={} biz={}#{} 首节点key={}",
                    instance.getId(), cmd.getFlowKey(), cmd.getBizType(), cmd.getBizId(),
                    first.getKey());
        }
        writeRecord(instance.getId(), null, "发起", "start", operator, "submit", "提交审批");
        return instance.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handle(Long taskId, String action, String opinion) {
        if (!ACTION_AGREE.equals(action) && !ACTION_REJECT.equals(action)) {
            throw new BizException(400, "不支持的审批动作：" + action);
        }
        WfTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException(404, "待办任务不存在或已删除");
        }
        WfInstance instance = instanceMapper.selectById(task.getInstanceId());
        if (instance == null) {
            // U3 H-4：实例不存在时，非处理人一律 404，避免用 409 探测实例存在性。
            // 仅「本人已处理 + 实例行缺失」的脏数据保留 409，兼容封手用例 handleHandledTask。
            Long uid = currentUserId();
            if (task.getStatus() != null && task.getStatus() != TASK_TODO
                    && Objects.equals(task.getAssigneeId(), uid)) {
                throw new BizException(409, "该待办已被处理，请刷新列表");
            }
            throw new BizException(404, MSG_INSTANCE_NOT_FOUND);
        }

        Long operator = currentUserId();
        // U3 H-4：可见性先于操作权/状态；非干系人一律 404，避免用 403/409 差异探测实例。
        requireVisible(instance, task, operator);
        if (!Objects.equals(task.getAssigneeId(), operator)) {
            throw new BizException(403, "无权处理该待办（非当前处理人）");
        }
        // 令修订 02 唯一判定链：可见性 404 → 非处理人 403 → def 缺失 409 → 状态 409。
        // 孤儿（def 缺失）先于状态判定；reject 不调 assertDefPresent，仍可收尾。
        WfDef def = currentDef(instance);
        if (ACTION_AGREE.equals(action)) {
            assertDefPresent(instance, def);
        }
        if (task.getStatus() == null || task.getStatus() != TASK_TODO) {
            throw new BizException(409, "该待办已被处理，请刷新列表");
        }
        if (instance.getStatus() != null && instance.getStatus() != INST_APPROVING) {
            throw new BizException(409, "流程已结束，不能再审批");
        }

        // 实例级行锁：会签收敛判定 + 推进在同一事务内串行，防多人同时 agree 双写推进。
        taskMapper.lockInstance(instance.getId());
        WfInstance locked = instanceMapper.selectById(instance.getId());
        if (locked != null) {
            instance = locked;
            if (instance.getStatus() != null && instance.getStatus() != INST_APPROVING) {
                throw new BizException(409, "流程已结束，不能再审批");
            }
        }

        LocalDateTime now = LocalDateTime.now();

        task.setStatus(TASK_DONE);
        task.setAction(action);
        task.setOpinion(opinion);
        task.setHandleTime(now);
        taskMapper.updateById(task);
        writeRecord(instance.getId(), task.getId(), task.getNodeName(), task.getNodeKey(),
                operator, action, opinion);

        GraphModel graph = graphOf(def);
        String nodeKey = resolveNodeKey(graph, task);
        GraphNode node = graph == null ? null : graph.node(nodeKey);

        if (graph != null && node != null && TYPE_COUNTERSIGN.equals(node.getType())) {
            // 会签节点：逐次重估收敛
            handleCountersign(instance, node, task, graph, now);
            return;
        }

        if (ACTION_REJECT.equals(action)) {
            rejectInstance(instance, now);
            log.info("流程驳回 instanceId={} taskId={} 节点={}", instance.getId(), taskId, task.getNodeName());
            return;
        }

        advance(instance, graph, node, task, now);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void returnTask(Long taskId, String opinion) {
        WfTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException(404, "待办任务不存在或已删除");
        }
        WfInstance instance = instanceMapper.selectById(task.getInstanceId());
        if (instance == null) {
            throw new BizException(404, MSG_INSTANCE_NOT_FOUND);
        }

        Long operator = currentUserId();
        // U3 H-4：先可见性，再归属，再状态；孤儿+非干系人必须 404，不得先撞 409 DEF_MISSING。
        requireVisible(instance, task, operator);
        if (!Objects.equals(task.getAssigneeId(), operator)) {
            throw new BizException(403, "无权处理该待办（非当前处理人）");
        }
        // H-1：return 与 agree/transfer 共用同一守卫单点；孤儿+可见干系人 → 409 DEF_MISSING。
        // 令修订 02 唯一判定链：可见性 404 → 非处理人 403 → def 缺失 409 → 状态 409。
        WfDef def = currentDef(instance);
        assertDefPresent(instance, def);

        if (task.getStatus() == null || task.getStatus() != TASK_TODO) {
            throw new BizException(409, "该待办已被处理，请刷新列表");
        }
        if (instance.getStatus() == null || instance.getStatus() != INST_APPROVING) {
            throw new BizException(409, "流程已结束，不能退回");
        }

        GraphModel graph = graphOf(def);
        String nodeKey = resolveNodeKey(graph, task);
        String parentKey = task.getParentNodeKey();
        GraphNode parent = graph == null || !StringUtils.hasText(parentKey)
                ? null : graph.node(parentKey);
        if (parent == null || TYPE_START.equals(parent.getType())) {
            throw new BizException(400, "当前节点无可退回的上级节点");
        }
        if (!StringUtils.hasText(nodeKey)) {
            throw new BizException(400, "当前节点缺少节点标识，无法退回");
        }

        int returnCount = recordMapper.countReturnsByNodeKey(instance.getId(), nodeKey);
        if (returnCount >= TaskActionPolicy.RETURN_LIMIT) {
            throw new BizException(409, "退回次数已达上限（" + TaskActionPolicy.RETURN_LIMIT + " 次）");
        }

        taskMapper.lockInstance(instance.getId());
        WfInstance locked = instanceMapper.selectById(instance.getId());
        if (locked != null) {
            instance = locked;
            if (instance.getStatus() == null || instance.getStatus() != INST_APPROVING) {
                throw new BizException(409, "流程已结束，不能退回");
            }
        }

        LocalDateTime now = LocalDateTime.now();
        task.setStatus(TASK_DONE);
        task.setAction(ACTION_RETURN);
        task.setOpinion(opinion);
        task.setHandleTime(now);
        taskMapper.updateById(task);

        // 会签节点退回：整组关闭，父节点重开；非会签 signGroup 为空，closeSiblings 内部直接返回。
        closeSiblings(instance, task.getSignGroup(), task.getId(), now);

        // node_key 口径冻结：return = 来源节点（被退回的那个），不是目标父节点。
        writeRecord(instance.getId(), task.getId(), task.getNodeName(), nodeKey,
                operator, ACTION_RETURN, opinion);

        // 父节点新任务的 parent_node_key 指向祖父；祖父取不到则留空（该节点不再允许继续上退）。
        String grandParentKey = predecessorKeyOf(graph, parentKey);
        enterNode(instance, graph, parent, grandParentKey, now);

        eventPublisher.publishEvent(new WorkflowReturnedEvent(this, instance.getId(),
                instance.getBizType(), instance.getBizId(), nodeKey, parentKey, operator));
        log.info("流程退回 instanceId={} taskId={} {} -> {}",
                instance.getId(), taskId, nodeKey, parentKey);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void transfer(Long taskId, Long targetUserId, String opinion) {
        if (targetUserId == null) {
            throw new BizException(400, "请选择转办人");
        }
        WfTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException(404, "待办任务不存在或已删除");
        }
        WfInstance instance = instanceMapper.selectById(task.getInstanceId());
        if (instance == null) {
            throw new BizException(404, MSG_INSTANCE_NOT_FOUND);
        }

        Long operator = currentUserId();
        // U3 H-4：可见性先于操作权/状态；非干系人 404，可见非处理人 403，状态不许 409。
        requireVisible(instance, task, operator);
        if (!Objects.equals(task.getAssigneeId(), operator)) {
            throw new BizException(403, "无权处理该待办（非当前处理人）");
        }
        // 令修订 02 唯一判定链：可见性 404 → 非处理人 403 → def 缺失 409 → 状态 409。
        // U2 #1（令单 L7-2）：孤儿实例转办同样 409 DEF_MISSING；revoke 不拦（不依赖图）。
        assertDefPresent(instance, currentDef(instance));

        if (task.getStatus() == null || task.getStatus() != TASK_TODO) {
            throw new BizException(409, "该待办已被处理，转办无效");
        }
        if (instance.getStatus() == null || instance.getStatus() != INST_APPROVING) {
            throw new BizException(409, "流程已结束，转办无效");
        }

        Long from = task.getAssigneeId();
        // 转办只换处理人，任务状态仍是待办，接手人直接能在自己列表里看到
        task.setAssigneeId(targetUserId);
        task.setOpinion(opinion);
        taskMapper.updateById(task);

        String remark = "由 " + from + " 转办给 " + targetUserId
                + (StringUtils.hasText(opinion) ? "：" + opinion : "");
        writeRecord(instance.getId(), taskId, task.getNodeName(), task.getNodeKey(),
                operator, "transfer", remark);
        log.info("待办转办 taskId={} {} -> {}", taskId, from, targetUserId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void revoke(Long instanceId, Long operatorId) {
        WfInstance instance = instanceMapper.selectById(instanceId);
        if (instance == null) {
            throw new BizException(404, "流程实例不存在");
        }
        if (instance.getStatus() == null || instance.getStatus() != INST_APPROVING) {
            throw new BizException(409, "流程已结束，不能撤销");
        }
        // 归属硬拦：仅发起人（或超管）可撤；operatorId 为空=内部/系统路径（如业务单撤销已在上层校归属）
        if (operatorId != null && instance.getStartBy() != null
                && !Objects.equals(instance.getStartBy(), operatorId) && !isAdmin(operatorId)) {
            throw new BizException(403, "仅发起人可撤销该流程");
        }
        LocalDateTime now = LocalDateTime.now();
        // CEO 19:4x 令：revoke 也必须有 node_key，取「撤销时的当前节点」（在途待办所在节点），
        //  必须先于下面把待办批量置已办——置完就查不到了。
        String revokeNodeKey = currentNodeKeyOf(instanceId);
        // 待办一并关掉，不然撤销后单子还挂在别人列表里，容易误点
        WfTask patch = new WfTask();
        patch.setStatus(TASK_DONE);
        patch.setAction(ACTION_CANCEL);
        patch.setHandleTime(now);
        taskMapper.update(patch, new LambdaUpdateWrapper<WfTask>()
                .eq(WfTask::getInstanceId, instanceId)
                .eq(WfTask::getStatus, TASK_TODO));

        instance.setStatus(INST_REVOKED);
        instance.setEndTime(now);
        instanceMapper.updateById(instance);
        writeRecord(instanceId, null, "撤销", revokeNodeKey,
                operatorId == null ? currentUserId() : operatorId, "revoke", "发起人撤销流程");
        log.info("流程撤销 instanceId={} 操作人={}", instanceId, operatorId);
    }

    @Override
    public boolean revokeByBiz(String bizType, Long bizId) {
        if (!StringUtils.hasText(bizType) || bizId == null) {
            return false;
        }
        WfInstance instance = instanceMapper.selectOne(new LambdaQueryWrapper<WfInstance>()
                .eq(WfInstance::getBizType, bizType)
                .eq(WfInstance::getBizId, bizId)
                .eq(WfInstance::getStatus, INST_APPROVING)
                .orderByDesc(WfInstance::getId)
                .last("LIMIT 1"));
        if (instance == null) {
            log.warn("撤销时没找到审批中的流程 bizType={} bizId={}", bizType, bizId);
            return false;
        }
        revoke(instance.getId(), currentUserId());
        return true;
    }

    @Override
    public PageResult<WfTaskVO> pageTodo(TodoQuery query, Long userId) {
        return pageTasks(query, userId, TASK_TODO);
    }

    @Override
    public java.util.Map<String, Long> todoCounts(Long userId) {
        java.util.Map<String, Long> result = new java.util.LinkedHashMap<>();
        TodoQuery all = new TodoQuery();
        all.setPageNum(1);
        all.setPageSize(1);
        result.put("all", pageTasks(all, userId, TASK_TODO).getTotal());
        for (String biz : java.util.List.of("oa_apply", "contract", "purchase")) {
            TodoQuery q = new TodoQuery();
            q.setPageNum(1);
            q.setPageSize(1);
            q.setBizType(biz);
            result.put(biz, pageTasks(q, userId, TASK_TODO).getTotal());
        }
        return result;
    }

    @Override
    public PageResult<WfTaskVO> pageDone(TodoQuery query, Long userId) {
        return pageTasks(query, userId, TASK_DONE);
    }

    @Override
    public List<WfRecord> listRecords(Long instanceId) {
        // 读口归属：仅「参与人」可读（发起人 + 各节点历任处理人 + 超管）；
        // 非参与人或实例不存在一律 404（不泄露存在性），且不打轨迹明细 SQL
        if (instanceId == null) {
            throw new BizException(404, "流程实例不存在");
        }
        WfInstance instance = instanceMapper.selectById(instanceId);
        if (instance == null) {
            throw new BizException(404, "流程实例不存在");
        }
        if (!isParticipant(instance)) {
            throw new BizException(404, "流程实例不存在");
        }
        return recordMapper.selectList(new LambdaQueryWrapper<WfRecord>()
                .eq(WfRecord::getInstanceId, instanceId)
                .orderByAsc(WfRecord::getRecordTime)
                .orderByAsc(WfRecord::getId));
    }

    /**
     * 写口可见性硬拦（U3 H-4）：不存在 / 非干系人一律 404，不区分「不存在」与「无权查看」。
     *
     * <p>干系人 = 发起人 + 当前/历史节点处理人 + 超管。当前任务的处理人直接放行，
     * 避免为「我自己的待办」多打一条 count SQL。</p>
     *
     * <p>兼容：历史 fixture / 存量行 {@code start_by} 为空时无法判定发起人，保留原有
     * 「可见非处理人 403」路径；生产新建实例 {@code start_by} 非空，不受影响。</p>
     */
    private void requireVisible(WfInstance instance, WfTask task, Long uid) {
        if (instance == null || uid == null) {
            log.info("写口可见性 traceId={} instanceId={} taskId={} uid={} visibility=DENY -> 404",
                    currentRequestId(), instance == null ? null : instance.getId(),
                    task == null ? null : task.getId(), uid);
            throw new BizException(404, MSG_INSTANCE_NOT_FOUND);
        }
        if (instance.getStartBy() == null) {
            return;
        }
        if (isAdmin(uid) || Objects.equals(instance.getStartBy(), uid)) {
            return;
        }
        if (task != null && Objects.equals(task.getAssigneeId(), uid)) {
            return;
        }
        Long asAssignee = taskMapper.selectCount(new LambdaQueryWrapper<WfTask>()
                .eq(WfTask::getInstanceId, instance.getId())
                .eq(WfTask::getAssigneeId, uid));
        if (asAssignee == null || asAssignee <= 0) {
            log.info("写口可见性 traceId={} instanceId={} taskId={} uid={} visibility=DENY -> 404",
                    currentRequestId(), instance.getId(), task == null ? null : task.getId(), uid);
            throw new BizException(404, MSG_INSTANCE_NOT_FOUND);
        }
    }

    /**
     * 取某节点的直接前驱 key（退回后父节点新任务的 {@code parent_node_key} 指向祖父）。
     * 优先读 {@code edges}；v1/老图无 edges 时回退扫 {@code next}/{@code condition.branches}。
     * 多前驱时取第一条，取不到返回 null（该节点不再允许继续上退，避免猜错路径）。
     */
    private String predecessorKeyOf(GraphModel graph, String nodeKey) {
        if (graph == null || !StringUtils.hasText(nodeKey)) {
            return null;
        }
        if (graph.getEdges() != null) {
            for (GraphModel.GraphEdge edge : graph.getEdges()) {
                if (edge != null && nodeKey.equals(edge.getTo()) && StringUtils.hasText(edge.getFrom())) {
                    return edge.getFrom();
                }
            }
        }
        if (graph.getNodes() != null) {
            for (GraphNode n : graph.getNodes()) {
                if (n == null) {
                    continue;
                }
                if (nodeKey.equals(n.getNext())) {
                    return n.getKey();
                }
                GraphNode.Condition cond = n.getCondition();
                if (cond != null && cond.getBranches() != null) {
                    for (GraphNode.Branch branch : cond.getBranches()) {
                        if (branch != null && nodeKey.equals(branch.getTarget())) {
                            return n.getKey();
                        }
                    }
                }
            }
        }
        return null;
    }

    /** 当前用户是否该实例参与人：发起人 或 任一节点处理人（去重按存在性） 或 超管 */
    private boolean isParticipant(WfInstance instance) {
        Long uid = currentUserIdOrNull();
        if (uid == null) {
            return false;
        }
        if (isAdmin(uid)) {
            return true;
        }
        if (Objects.equals(instance.getStartBy(), uid)) {
            return true;
        }
        Long asAssignee = taskMapper.selectCount(new LambdaQueryWrapper<WfTask>()
                .eq(WfTask::getInstanceId, instance.getId())
                .eq(WfTask::getAssigneeId, uid));
        return asAssignee != null && asAssignee > 0;
    }

    @Override
    public void callback(Long instanceId, boolean pass) {
        WfInstance instance = instanceMapper.selectById(instanceId);
        if (instance == null) {
            return;
        }
        // 用领域事件解耦：各业务模块自己监听 WorkflowFinishedEvent
        eventPublisher.publishEvent(new WorkflowFinishedEvent(this, instanceId, instance.getBizType(),
                instance.getBizId(), pass));
    }

    // ---------- 图引擎：推进 / 会签 ----------

    /**
     * 图推进：定位当前节点后继并展开任务；无可走后继或到 end 即流程结束。
     *
     * @param graph 当前定义图；为 null 时退回 v1 线性逻辑
     * @param node  当前节点（graph 非空时非 null，可能是 countersign 收敛后推进）
     */
    private void advance(WfInstance instance, GraphModel graph, GraphNode node, WfTask fromTask, LocalDateTime now) {
        if (graph == null) {
            // 兼容路径：v1 线性，按节点名取下一个
            FlowNode next = legacyNextNode(instance, fromTask.getNodeName());
            if (next == null) {
                passInstance(instance, now);
            } else {
                WfTask nextTask = buildTask(instance, next, now);
                taskMapper.insert(nextTask);
                notifyAssignee(nextTask);
                log.info("流程流转(线性) instanceId={} 下一节点={} 处理人={}",
                        instance.getId(), nextTask.getNodeName(), nextTask.getAssigneeId());
            }
            return;
        }

        if (node == null) {
            // key 对不上（改了定义而老实例还在走）→ 视作末节点结束，免得卡死
            log.warn("实例 {} 当前节点在图定义里找不到，按末节点结束", instance.getId());
            passInstance(instance, now);
            return;
        }

        String targetKey = successorKey(instance, node);
        if (!StringUtils.hasText(targetKey) || TYPE_END.equals(targetKey)) {
            passInstance(instance, now);
            return;
        }
        GraphNode target = graph.node(targetKey);
        if (target == null) {
            throw new BizException(500, "流程定义后继节点缺失：" + targetKey);
        }
        enterNode(instance, graph, target, node.getKey(), now);
    }

    /**
     * 进入节点：穿过 condition（求值选支后继续）→ 到 end 结束；到可办理节点则展开任务。
     * 递归深度上限防环。
     */
    private void enterNode(WfInstance instance, GraphModel graph, GraphNode node,
                           String parentKey, LocalDateTime now) {
        enterNode(instance, graph, node, parentKey, now, 0);
    }

    private void enterNode(WfInstance instance, GraphModel graph, GraphNode node,
                           String parentKey, LocalDateTime now, int depth) {
        if (depth > 64) {
            throw new BizException(500, "流程图可能存在环，推进深度超限");
        }
        if (node == null) {
            throw new BizException(500, "流程定义节点缺失");
        }
        String type = node.getType();
        if (TYPE_END.equals(type)) {
            passInstance(instance, now);
            return;
        }
        if (TYPE_CONDITION.equals(type)) {
            String key = successorKey(instance, node);
            if (!StringUtils.hasText(key)) {
                passInstance(instance, now);
                return;
            }
            GraphNode next = graph.node(key);
            if (next == null) {
                throw new BizException(500, "条件分支目标节点缺失：" + key);
            }
            enterNode(instance, graph, next, node.getKey(), now, depth + 1);
            return;
        }
        if (TYPE_CC.equals(type)) {
            // 知会节点：只建知会任务（status=5）+ record，绝不建 status=0 待办
            createCcForNode(instance, node, now);
            // 不阻塞：同一事务内立即推进到后继节点
            String nextKey = node.getNext();
            if (!StringUtils.hasText(nextKey)) {
                throw new BizException(500, "知会节点缺少后继节点：" + node.getKey());
            }
            if (TYPE_END.equals(nextKey)) {
                passInstance(instance, now);
                return;
            }
            GraphNode next = graph.node(nextKey);
            if (next == null) {
                throw new BizException(500, "知会节点后继节点缺失：" + nextKey);
            }
            enterNode(instance, graph, next, node.getKey(), now, depth + 1);
            return;
        }
        createTasksForNode(instance, node, parentKey, now);
        log.info("流程流转(图) instanceId={} parent={} node={} type={}",
                instance.getId(), parentKey, node.getKey(), type);
    }

    /** 求当前节点的走后继 key：condition 首命中 → default；否则 next。 */
    private String successorKey(WfInstance instance, GraphNode node) {
        if (TYPE_CONDITION.equals(node.getType())) {
            GraphNode.Condition cond = node.getCondition();
            if (cond == null || cond.getBranches() == null || cond.getBranches().isEmpty()) {
                throw new BizException(500, "条件节点缺少分支定义：" + node.getKey());
            }
            Map<String, Object> ctx = ctxOf(instance);
            Set<String> allowed = allowedFields(instance);
            for (GraphNode.Branch branch : cond.getBranches()) {
                if (branch != null && StringUtils.hasText(branch.getExpr())
                        && conditionEvaluator.eval(branch.getExpr(), ctx, allowed)) {
                    return branch.getTarget();
                }
            }
            if (!StringUtils.hasText(cond.getDefaultTarget())) {
                throw new BizException(500, "条件节点缺少 default 分支：" + node.getKey());
            }
            return cond.getDefaultTarget();
        }
        return node.getNext();
    }

    /**
     * 知会节点：生成 {@code status=5} 知会任务并留痕，**不产生待办、不阻塞推进**。
     *
     * <p>契约（M3-A / D-M2-01）：</p>
     * <ul>
     *   <li>{@code assignee=null} 合法——只写一条 record，不建任务；</li>
     *   <li>非空则按解析出的处理人各建一条 {@code status=5}，{@code due_time} 留空（不参与催办）；</li>
     *   <li>知会任务不带 {@code sign_group}，永不进入会签分母。</li>
     * </ul>
     */
    private void createCcForNode(WfInstance instance, GraphNode node, LocalDateTime now) {
        List<Long> assignees = node.getAssignee() == null
                ? Collections.emptyList()
                : resolveAssigneesFor(instance, node);
        for (Long uid : assignees) {
            WfTask task = new WfTask();
            task.setInstanceId(instance.getId());
            task.setNodeName(node.getName());
            task.setNodeKey(node.getKey());
            task.setSignGroup(null);
            task.setAssigneeType(node.getAssignee() == null ? null : node.getAssignee().getType());
            task.setAssigneeId(uid);
            task.setStatus(TASK_CC_UNREAD);
            task.setCreateTime(now);
            taskMapper.insert(task);
            notifyAssignee(task);
        }
        // CEO-20261019-05：有收件人时靠 status=5 知会任务进「抄送箱」可见，不再另写 record；
        //  只有节点压根没配收件人（任务无从生成）才写一条 record 说明「无收件人」，避免静默丢弃。
        if (assignees.isEmpty()) {
            writeRecord(instance.getId(), null, node.getName(), node.getKey(), currentUserId(),
                    ACTION_CC, "知会（节点未配置收件人，仅留痕）");
        }
        log.info("知会节点 instanceId={} node={} assignees={}", instance.getId(), node.getKey(), assignees);
    }

    /** 按节点展开任务：approve 单人；countersign 按处理人集合 fan-out（同 sign_group）。 */

    /** 给待办处理人发站内消息（事件发给消息模块，发不出去不影响审批） */
    private void notifyAssignee(WfTask task) {
        try {
            WfInstance instance = task.getInstanceId() == null ? null : instanceMapper.selectById(task.getInstanceId());
            String title = instance == null ? "您有新的审批待办" : ("待审批：" + instance.getTitle());
            String content = task.getNodeName() == null ? null : ("当前节点：" + task.getNodeName());
            eventPublisher.publishEvent(new MessageNotify(task.getAssigneeId(), title, content,
                    "wf_task", task.getId(), "/wf/todo"));
        } catch (Exception e) {
            log.warn("审批待办消息发送失败 taskId={}：{}", task.getId(), e.getMessage());
        }
    }
    private void createTasksForNode(WfInstance instance, GraphNode node, String parentKey, LocalDateTime now) {
        boolean countersign = TYPE_COUNTERSIGN.equals(node.getType());
        List<Long> assignees = new ArrayList<>(resolveAssigneesFor(instance, node));
        if (assignees.isEmpty()) {
            // 解析器不再兜底管理员：空集合属实现缺陷，显式失败而非造出「管理员替你审」
            throw new BizException(500, "节点处理人解析为空：" + node.getKey());
        }
        if (!countersign) {
            assignees = new ArrayList<>(Collections.singletonList(assignees.get(0)));
        }
        String signGroup = countersign ? nextSignGroup(instance, node.getKey()) : null;
        for (Long uid : assignees) {
            WfTask task = new WfTask();
            task.setInstanceId(instance.getId());
            task.setNodeName(node.getName());
            task.setNodeKey(node.getKey());
            task.setParentNodeKey(parentKey);
            task.setSignGroup(signGroup);
            task.setAssigneeType(node.getAssignee() == null ? null : node.getAssignee().getType());
            task.setAssigneeId(uid);
            task.setStatus(TASK_TODO);
            task.setCreateTime(now);
            taskMapper.insert(task);
            notifyAssignee(task);
        }
    }

    /** 会签收敛：把本次决策并入该 sign_group 已决集，重估三态并决定等待/推进/驳回。 */
    private void handleCountersign(WfInstance instance, GraphNode node, WfTask current, GraphModel graph,
                                   LocalDateTime now) {
        String signGroup = current.getSignGroup();
        List<WfTask> group = taskMapper.selectGroupTasks(instance.getId(), signGroup);
        if (group == null || group.isEmpty()) {
            group = new ArrayList<>(Collections.singletonList(current));
        }
        int total = group.size();
        List<Boolean> decisions = new ArrayList<>();
        for (WfTask t : group) {
            if (t.getStatus() != null && t.getStatus() == TASK_DONE
                    && (ACTION_AGREE.equals(t.getAction()) || ACTION_REJECT.equals(t.getAction()))) {
                decisions.add(ACTION_AGREE.equals(t.getAction()));
            }
        }

        GraphNode.CounterSign cs = node.getCountersign();
        String mode = cs == null ? null : cs.getMode();
        BigDecimal ratio = cs == null ? null : cs.getRatio();
        ConvergenceResult result = counterSignConverger.converged(mode, ratio, total, decisions);

        log.info("会签收敛 instanceId={} group={} mode={} total={} decisions={} -> {}",
                instance.getId(), signGroup, mode, total, decisions, result);

        switch (result) {
            case PASS:
                closeSiblings(instance, signGroup, current.getId(), now);
                advance(instance, graph, node, current, now);
                break;
            case REJECT:
                closeSiblings(instance, signGroup, current.getId(), now);
                rejectInstance(instance, now);
                break;
            case PENDING:
            default:
                // 继续等待其余签署人
                break;
        }
    }

    /** 收敛后把同组仍待办的兄弟任务关闭（避免挂单）。 */
    private void closeSiblings(WfInstance instance, String signGroup, Long exceptTaskId, LocalDateTime now) {
        if (!StringUtils.hasText(signGroup)) {
            return;
        }
        WfTask patch = new WfTask();
        patch.setStatus(TASK_DONE);
        patch.setAction(ACTION_CANCEL);
        patch.setHandleTime(now);
        LambdaUpdateWrapper<WfTask> wrapper = new LambdaUpdateWrapper<WfTask>()
                .eq(WfTask::getInstanceId, instance.getId())
                .eq(WfTask::getSignGroup, signGroup)
                .eq(WfTask::getStatus, TASK_TODO);
        if (exceptTaskId != null) {
            wrapper.ne(WfTask::getId, exceptTaskId);
        }
        taskMapper.update(patch, wrapper);
    }

    /** 计算本次激活的会签分组：<nodeKey>#<activationSeq>（同实例该 nodeKey 第 N 次激活，从 1 起）。 */
    private String nextSignGroup(WfInstance instance, String nodeKey) {
        List<String> existing = taskMapper.selectDistinctSignGroups(instance.getId(), nodeKey);
        int seq = (existing == null ? 0 : existing.size()) + 1;
        return nodeKey + "#" + seq;
    }

    private void passInstance(WfInstance instance, LocalDateTime now) {
        instance.setStatus(INST_PASSED);
        notifyStarter(instance, true);
        instance.setEndTime(now);
        instanceMapper.updateById(instance);
        callback(instance.getId(), true);
        log.info("流程通过并结束 instanceId={}", instance.getId());
    }


    /** 审批结果通知发起人（事件发给消息模块；失败不影响流程推进） */
    private void notifyStarter(WfInstance instance, boolean passed) {
        try {
            if (instance.getStartBy() == null) {
                return;
            }
            String title = (passed ? "审批通过：" : "审批驳回：")
                    + (instance.getTitle() == null ? "您的单据" : instance.getTitle());
            eventPublisher.publishEvent(new MessageNotify(instance.getStartBy(), title,
                    passed ? "流程已结束" : "请修改后重新提交",
                    "wf_instance", instance.getId(), "/oa/apply"));
        } catch (Exception e) {
            log.warn("审批结果消息发送失败 instanceId={}：{}", instance.getId(), e.getMessage());
        }
    }
    private void rejectInstance(WfInstance instance, LocalDateTime now) {
        instance.setStatus(INST_REJECTED);
        instance.setEndTime(now);
        instanceMapper.updateById(instance);
        notifyStarter(instance, false);
        callback(instance.getId(), false);
    }

    /**
     * 处理人解析的**审计包装**：不改解析口径，只在显式拒绝 {@code superior/form} 时记一条 warn。
     *
     * <p>M3 §14.7 三护栏之一（CEO 21:0x 终裁，随 U1 落）：每次 400 必须留痕
     * {@code defKey} / {@code nodeKey} / {@code nodeType} / {@code assigneeType} / {@code requestId}，
     * 供上线后复算「有多少在途流程会被这条拒绝挡住」。其余两条（上线后复算、可逆声明）为文字声明。</p>
     *
     * <p>注意：这里**只加观测，不改判定**——是否拒绝仍由 {@link #resolveAssignees(GraphNode)} 决定；
     * 也不得据此推断「不存在 superior/form 形态的流程」（定义不在库内，结构上无法证明）。</p>
     */
    private List<Long> resolveAssigneesFor(WfInstance instance, GraphNode node) {
        try {
            return resolveAssignees(node);
        } catch (BizException e) {
            GraphNode.Assignee assignee = node == null ? null : node.getAssignee();
            String assigneeType = assignee == null ? null : assignee.getType();
            if (e.getCode() == 400 && (ASSIGNEE_SUPERIOR.equals(assigneeType) || ASSIGNEE_FORM.equals(assigneeType))) {
                Map<String, Object> audit = superiorRejectionAudit(instance, node, e.getMessage());
                log.warn("[M3-§14.7] 显式拒绝 superior/form 处理人 defKey={} nodeKey={} nodeType={} assigneeType={} requestId={} reason={}",
                        audit.get("defKey"), audit.get("nodeKey"), audit.get("nodeType"),
                        audit.get("assigneeType"), audit.get("requestId"), audit.get("reason"));
            }
            throw e;
        }
    }

    /**
     * 拒绝 {@code superior/form} 时的审计字段（§14.7 护栏一）。
     *
     * <p>protected 便于单测直接断言字段齐全，不必依赖日志框架绑定（不同日志实现抓 appender 不稳）。</p>
     */
    protected Map<String, Object> superiorRejectionAudit(WfInstance instance, GraphNode node, String reason) {
        GraphNode.Assignee assignee = node == null ? null : node.getAssignee();
        Map<String, Object> audit = new LinkedHashMap<>();
        audit.put("defKey", instance == null ? null : instance.getDefKey());
        audit.put("nodeKey", node == null ? null : node.getKey());
        audit.put("nodeType", node == null ? null : node.getType());
        audit.put("assigneeType", assignee == null ? null : assignee.getType());
        audit.put("requestId", currentRequestId());
        audit.put("reason", reason);
        return audit;
    }

    /** 当前请求标识：优先进程内 MDC，其次 HTTP 头；单测/异步线程无请求上下文时返回 "-"。 */
    private String currentRequestId() {
        try {
            for (String key : new String[]{"requestId", "traceId", "trace_id"}) {
                String v = MDC.get(key);
                if (StringUtils.hasText(v)) {
                    return v;
                }
            }
            ServletRequestAttributes attrs =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs != null && attrs.getRequest() != null) {
                String v = attrs.getRequest().getHeader("X-Trace-Id");
                if (!StringUtils.hasText(v)) {
                    v = attrs.getRequest().getHeader("X-Request-Id");
                }
                if (StringUtils.hasText(v)) {
                    return v;
                }
            }
        } catch (RuntimeException ignore) {
            // 取不到不影响主流程：审计字段缺失不得把业务错误变成 500
        }
        return "-";
    }

    /**
     * 解析节点处理人集合（M3 唯一接线点）。
     *
     * <p>口径（M3 §14.7）：<b>禁止静默兜底管理员</b>——配置错误一律显式失败，宁可发起失败，
     * 也不产出「管理员替你审」的安静失败。</p>
     * <ul>
     *   <li>{@code user}：取 {@code assignee.value}；缺值 400。</li>
     *   <li>{@code superior} / {@code form}：本期未开放 → 400「本期不支持的处理人类型」。</li>
     *   <li>{@code role} / {@code dept_leader} / {@code dept}：待 dev 的 {@code AssigneeResolver} 落地，
     *       当前显式 500（能力缺口，不静默降级）。</li>
     *   <li>其它：400「未知的处理人类型」。</li>
     * </ul>
     *
     * <p>protected 便于单测用子类覆盖以构造多签署人会签场景。</p>
     */
    protected List<Long> resolveAssignees(GraphNode node) {
        if (node == null) {
            throw new BizException(500, "流程定义节点缺失");
        }
        GraphNode.Assignee assignee = node.getAssignee();
        if (assignee == null) {
            throw new BizException(400, "节点未配置处理人：" + node.getName());
        }
        String type = assignee.getType();
        if (!StringUtils.hasText(type)) {
            throw new BizException(400, "节点处理人类型为空：" + node.getName());
        }
        if (ASSIGNEE_SUPERIOR.equals(type) || ASSIGNEE_FORM.equals(type)) {
            // 文案即对外口径：前端灰化提示与本句同源
            throw new BizException(400, "本期不支持的处理人类型：" + type
                    + "（" + ASSIGNEE_SUPERIOR + "/" + ASSIGNEE_FORM + " 本期未开放）");
        }
        if (ASSIGNEE_USER.equals(type)) {
            if (assignee.getValue() == null) {
                throw new BizException(400, "user 类型处理人缺少用户ID：" + node.getName());
            }
            return Collections.singletonList(assignee.getValue());
        }
        if (ASSIGNEE_ROLE.equals(type) || ASSIGNEE_DEPT_LEADER.equals(type) || ASSIGNEE_DEPT.equals(type)) {
            // TODO(M3-wire): AssigneeResolver 落地后，本段替换为
            //  assigneeResolver.resolve(assignee, buildAssigneeContext(instance))，签名见分工卡 §七。
            throw new BizException(500, "处理人类型 " + type
                    + " 尚未接入组织解析（AssigneeResolver 未落地），已拒绝兜底管理员：" + node.getName());
        }
        throw new BizException(400, "未知的处理人类型：" + type + "（节点 " + node.getName() + "）");
    }

    /** 允许出现在条件表达式里的字段集合（M1：交由 dev 的 evaluator/validator 兜；此处不强加白名单）。 */
    private Set<String> allowedFields(WfInstance instance) {
        return null;
    }

    /** 流程变量快照 → ctx（用于条件求值）。 */
    private Map<String, Object> ctxOf(WfInstance instance) {
        if (instance == null || !StringUtils.hasText(instance.getVarsJson())) {
            return new LinkedHashMap<>();
        }
        try {
            Map<String, Object> vars = JSON.readValue(instance.getVarsJson(),
                    new TypeReference<LinkedHashMap<String, Object>>() {
                    });
            return vars == null ? new LinkedHashMap<>() : vars;
        } catch (Exception e) {
            log.error("实例 {} 的 vars_json 解析失败", instance.getId(), e);
            return new LinkedHashMap<>();
        }
    }

    /**
     * 组装 {@code vars_json}：丢弃客户端传入的整棵 {@code _sys} 子树，再覆盖写服务端快照。
     *
     * <p>按前缀整树丢弃（而不是逐个键名排除），以后再加保留键不用逐个记，避免漏一个。
     * {@code _sys.startByDeptId} 取服务端查得的发起人部门，客户端伪造同键一律无效。</p>
     */
    private String writeVars(Map<String, Object> variables, Long startBy) {
        Map<String, Object> merged = new LinkedHashMap<>();
        if (variables != null) {
            for (Map.Entry<String, Object> e : variables.entrySet()) {
                String k = e.getKey();
                if (k == null || SYS_VAR_PREFIX.equals(k) || k.startsWith(SYS_VAR_PREFIX + ".")) {
                    continue;
                }
                merged.put(k, e.getValue());
            }
        }
        Map<String, Object> sys = new LinkedHashMap<>();
        Long deptId = resolveStartDeptId(startBy);
        if (deptId != null) {
            sys.put(VAR_START_BY_DEPT_ID, deptId);
            merged.put(SYS_VAR_PREFIX, sys);
        }
        if (merged.isEmpty()) {
            return null;
        }
        try {
            return JSON.writeValueAsString(merged);
        } catch (Exception e) {
            log.error("流程变量序列化失败，忽略", e);
            return null;
        }
    }

    /** 服务端侧的发起人部门：查库得，查不到 / 未接用户表时返回 null（宁缺不填假值）。 */
    private Long resolveStartDeptId(Long startBy) {
        if (startBy == null || wfUserMapper == null) {
            return null;
        }
        try {
            return wfUserMapper.selectDeptIdByUserId(startBy);
        } catch (Exception e) {
            log.warn("发起人部门查询失败，跳过 _sys.startByDeptId 快照 startBy={}", startBy, e);
            return null;
        }
    }

    /** 当前实例对应的定义（版本锁优先）。 */
    private WfDef currentDef(WfInstance instance) {
        return (instance.getDefVersion() == null)
                ? findLatestPublishedDef(instance.getDefKey())
                : findDef(instance.getDefKey(), instance.getDefVersion());
    }

    /**
     * 定义是否缺失（孤儿实例）。
     *
     * <p>判据 = {@code def_id IS NULL} <b>且</b> 按 {@code (def_key,def_version)} 也取不到定义行。
     * 两层同时成立才是孤儿：存量历史单是「def_id 空 + 定义行已不存在」；
     * 只要库里还查得到定义，就不算缺失（避免把能正常推进的单子误判为只读）。</p>
     *
     * <p><b>边界（tech 2026-10-20 裁定）：</b>{@code def_id} <b>非空</b>、但该 id 对应的定义行已被删的实例，
     * <b>不在本笔判定内</b>（另案再裁）。本笔只覆盖 {@code def_id IS NULL} 的存量孤儿，不要读成「定义缺失已全盖」。</p>
     */
    private boolean defMissing(WfInstance instance, WfDef def) {
        return instance == null || (instance.getDefId() == null && def == null);
    }

    /**
     * 写口守卫：定义缺失 → 409 {@code DEF_MISSING}（{@link TaskActionPolicy#DENY_CODES} 第 8 值，append-only）。
     *
     * <p>只拦依赖图的写动作（{@code agree}/{@code transfer}，以及后续退回/加签）；
     * {@code reject}/{@code revoke} 不拦——它们不读图，L7 明确 revoke 不拦。</p>
     *
     * <p><b>收尾出口（main 2026-10-20 裁3）：</b>孤儿单保留 {@code reject}/{@code revoke}
     * 作为收尾出口，<b>仅封依赖图的写动作</b>；全封死会产生永远关不掉的死单。</p>
     */
    private void assertDefPresent(WfInstance instance, WfDef def) {
        if (defMissing(instance, def)) {
            throw new BizException(409, TaskActionPolicy.MSG_DEF_MISSING,
                    Map.of("denyCode", TaskActionPolicy.DENY_DEF_MISSING));
        }
    }

    private GraphModel graphOf(WfDef def) {
        if (graphCodec == null || def == null) {
            return null;
        }
        try {
            return graphCodec.parse(def.getGraphJson(), def.getNodeJson());
        } catch (Exception e) {
            log.error("流程定义 {}#{} 图解析失败，退回线性兼容", def.getDefKey(), def.getVersion(), e);
            return null;
        }
    }

    /** 解析任务所在节点 key：优先任务自带 nodeKey，退而按 nodeName 匹配。 */
    private String resolveNodeKey(GraphModel graph, WfTask task) {
        if (graph == null || task == null) {
            return null;
        }
        if (StringUtils.hasText(task.getNodeKey())) {
            return task.getNodeKey();
        }
        if (graph.getNodes() != null) {
            for (GraphNode n : graph.getNodes()) {
                if (StringUtils.hasText(n.getName()) && n.getName().equals(task.getNodeName())) {
                    return n.getKey();
                }
            }
        }
        return null;
    }

    // ---------- 内部方法 ----------

    private PageResult<WfTaskVO> pageTasks(TodoQuery query, Long userId, int taskStatus) {
        if (userId == null) {
            throw new BizException(401, "未获取到登录用户");
        }
        int pageNum = query.getPageNum() == null ? 1 : query.getPageNum();
        int pageSize = query.getPageSize() == null ? 10 : query.getPageSize();

        // 标题/业务类型在实例表上，先按条件捞实例 ID；一条都没命中就别查任务了
        List<Long> instanceIds = null;
        if (StringUtils.hasText(query.getKeyword()) || StringUtils.hasText(query.getBizType())) {
            LambdaQueryWrapper<WfInstance> iw = new LambdaQueryWrapper<>();
            if (StringUtils.hasText(query.getBizType())) {
                iw.eq(WfInstance::getBizType, query.getBizType());
            }
            if (StringUtils.hasText(query.getKeyword())) {
                iw.like(WfInstance::getTitle, query.getKeyword());
            }
            iw.select(WfInstance::getId);
            List<WfInstance> matched = instanceMapper.selectList(iw);
            if (matched == null || matched.isEmpty()) {
                return PageResult.of(0, pageNum, pageSize, Collections.emptyList());
            }
            instanceIds = matched.stream().map(WfInstance::getId).collect(Collectors.toList());
        }

        LambdaQueryWrapper<WfTask> tw = new LambdaQueryWrapper<WfTask>()
                .eq(WfTask::getAssigneeId, userId)
                // 状态走白名单（SQL where 内），知会任务(4)不得混进待办/已办：
                // 只断 rows 会被 PageHelper 的 total 假绿，故此处必须是 SQL 级过滤。
                .in(WfTask::getStatus, pageStatusFilter(taskStatus))
                // 双保险：即使上游误传含 5/6 的白名单，知会（含已读预留）也进不来
                .notIn(WfTask::getStatus, TASK_CC_STATUSES)
                .in(instanceIds != null, WfTask::getInstanceId, instanceIds)
                .orderByDesc(WfTask::getCreateTime)
                .orderByDesc(WfTask::getId);
        Page<WfTask> page = taskMapper.selectPage(new Page<>(pageNum, pageSize), tw);

        List<WfTask> rows = page.getRecords();
        if (rows == null || rows.isEmpty()) {
            return PageResult.of(page.getTotal(), pageNum, pageSize, Collections.emptyList());
        }
        List<Long> ids = rows.stream().map(WfTask::getInstanceId).distinct().collect(Collectors.toList());
        Map<Long, WfInstance> instanceMap = instanceMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(WfInstance::getId, Function.identity(), (a, b) -> a));

        List<WfTaskVO> voList = new ArrayList<>(rows.size());
        for (WfTask task : rows) {
            voList.add(toVO(task, instanceMap.get(task.getInstanceId())));
        }
        return PageResult.of(page.getTotal(), pageNum, pageSize, voList);
    }

    /**
     * 待办/已办分页的状态白名单：只允许单值，且**永远不含知会(4)**。
     *
     * <p>把「哪些状态进哪个列表」收敛到一处，避免以后有人加状态时漏排。</p>
     */
    private static List<Integer> pageStatusFilter(int taskStatus) {
        if (taskStatus == TASK_TODO) {
            return Collections.singletonList(TASK_TODO);
        }
        if (taskStatus == TASK_DONE) {
            return Collections.singletonList(TASK_DONE);
        }
        throw new BizException(500, "未知的任务列表状态：" + taskStatus);
    }

    private WfTaskVO toVO(WfTask task, WfInstance instance) {
        WfTaskVO vo = new WfTaskVO();
        vo.setId(task.getId());
        vo.setInstanceId(task.getInstanceId());
        vo.setNodeName(task.getNodeName());
        vo.setAssigneeId(task.getAssigneeId());
        vo.setStatus(task.getStatus());
        vo.setAction(task.getAction());
        vo.setOpinion(task.getOpinion());
        vo.setHandleTime(task.getHandleTime());
        vo.setDueTime(task.getDueTime());
        vo.setCreateTime(task.getCreateTime());
        if (instance != null) {
            vo.setTitle(instance.getTitle());
            vo.setBizType(instance.getBizType());
            vo.setBizId(instance.getBizId());
            vo.setInstanceStatus(instance.getStatus());
            vo.setStartBy(instance.getStartBy());
            vo.setStartTime(instance.getStartTime());
        }
        return vo;
    }

    /** v1 线性任务构造（兼容路径用）。 */
    private WfTask buildTask(WfInstance instance, FlowNode node, LocalDateTime now) {
        WfTask task = new WfTask();
        task.setInstanceId(instance.getId());
        task.setNodeName(node.getNodeName());
        task.setAssigneeType(node.getAssigneeType());
        task.setAssigneeId(resolveAssignee(node));
        task.setStatus(TASK_TODO);
        task.setCreateTime(now);
        return task;
    }

    /**
     * 解析 v1 节点处理人（兼容路径）。
     *
     * <p>与图引擎同口径（M3 §14.7）：缺具体人即显式失败，<b>不再兜底管理员</b>。</p>
     */
    private Long resolveAssignee(FlowNode node) {
        if (node == null) {
            throw new BizException(500, "流程定义节点缺失");
        }
        if (node.getAssigneeValue() != null) {
            return node.getAssigneeValue();
        }
        throw new BizException(400, "节点[" + node.getNodeName() + "]未配置具体处理人（类型="
                + node.getAssigneeType() + "），v1 线性定义请显式配置用户");
    }

    /** v1 线性：按节点名取下一个（兼容路径）。 */
    private FlowNode legacyNextNode(WfInstance instance, String currentNodeName) {
        WfDef def = currentDef(instance);
        List<FlowNode> nodes = nodesOf(def);
        for (int i = 0; i < nodes.size(); i++) {
            if (nodes.get(i).getNodeName() != null
                    && nodes.get(i).getNodeName().equals(currentNodeName)) {
                return i + 1 < nodes.size() ? nodes.get(i + 1) : null;
            }
        }
        log.warn("实例 {} 当前节点[{}]在新版流程定义里找不到，按末节点结束",
                instance.getId(), currentNodeName);
        return null;
    }

    private WfDef findLatestPublishedDef(String defKey) {
        if (!StringUtils.hasText(defKey)) {
            return null;
        }
        return defMapper.selectOne(new LambdaQueryWrapper<WfDef>()
                .eq(WfDef::getDefKey, defKey)
                .eq(WfDef::getStatus, 1)
                .orderByDesc(WfDef::getVersion)
                .last("limit 1"));
    }

    /** 按 (def_key, version) 精确取定义：版本锁下在途实例取自己那一版。 */
    private WfDef findDef(String defKey, Integer version) {
        if (!StringUtils.hasText(defKey) || version == null) {
            return null;
        }
        return defMapper.selectOne(new LambdaQueryWrapper<WfDef>()
                .eq(WfDef::getDefKey, defKey)
                .eq(WfDef::getVersion, version)
                .last("limit 1"));
    }

    private List<FlowNode> nodesOf(WfDef def) {
        List<FlowNode> nodes = parseNodes(def);
        if (nodes.isEmpty()) {
            FlowNode fallback = new FlowNode();
            fallback.setNodeName(DEFAULT_NODE_NAME);
            fallback.setAssigneeType("dept_leader");
            nodes.add(fallback);
        }
        return nodes;
    }

    private List<FlowNode> parseNodes(WfDef def) {
        List<FlowNode> nodes = new ArrayList<>();
        if (def == null || !StringUtils.hasText(def.getNodeJson())) {
            return nodes;
        }
        try {
            List<FlowNode> parsed = JSON.readValue(def.getNodeJson(), new TypeReference<List<FlowNode>>() {
            });
            if (parsed != null) {
                for (FlowNode node : parsed) {
                    if (node != null && StringUtils.hasText(node.getNodeName())) {
                        nodes.add(node);
                    }
                }
            }
        } catch (Exception e) {
            // 定义存坏了不能把线上审批带崩，退回默认单节点并告警
            log.error("流程定义 {}#{} 的 node_json 解析失败，退回默认单节点", def.getDefKey(), def.getVersion(), e);
        }
        return nodes;
    }

    /**
     * 「撤销时的当前节点」：在途待办（status=0）所在节点，按任务 id 取最早一条。
     *
     * <p><b>必须在把待办批量置已办之前调用</b>，否则查不到。若已无在途待办（会签收敛间隙等），
     * 回退到时间线最后一条带 {@code node_key} 的记录，保证 revoke 记录不出现空值
     * （CEO 19:4x 令：撤销也要能按节点归因）。两者皆无才返回 null。</p>
     */
    private String currentNodeKeyOf(Long instanceId) {
        List<WfTask> pending = taskMapper.selectList(new LambdaQueryWrapper<WfTask>()
                .eq(WfTask::getInstanceId, instanceId)
                .eq(WfTask::getStatus, TASK_TODO)
                .orderByAsc(WfTask::getId));
        if (pending != null) {
            for (WfTask t : pending) {
                if (StringUtils.hasText(t.getNodeKey())) {
                    return t.getNodeKey();
                }
            }
        }
        List<WfRecord> latest = recordMapper.selectList(new LambdaQueryWrapper<WfRecord>()
                .eq(WfRecord::getInstanceId, instanceId)
                .isNotNull(WfRecord::getNodeKey)
                .orderByDesc(WfRecord::getId)
                .last("LIMIT 1"));
        if (latest != null && !latest.isEmpty()) {
            return latest.get(0).getNodeKey();
        }
        return null;
    }

    /**
     * 写流转记录。
     *
     * <p>{@code nodeKey} 必须传：时间线按节点归类、退回计数（{@code COALESCE(record.node_key, task.node_key)}）
     * 都依赖它；列 {@code yc_wf_record.node_key} 在 M1 迁移里已建，实体此前漏字段导致「有列无值」。</p>
     *
     * <p><b>各动作的 node_key 口径（CEO 19:4x 令，冻结）</b>：
     * {@code submit="start"}；{@code agree}/{@code reject}/{@code transfer} = 任务所在节点；
     * {@code revoke} = 撤销时的当前节点；<b>{@code return} = 来源节点（被退回的那一个），
     * 不是退回目标父节点</b>——「按节点计 3 次」数的是被退回次数。</p>
     */
    private void writeRecord(Long instanceId, Long taskId, String nodeName, String nodeKey,
                             Long operatorId, String action, String opinion) {
        WfRecord record = new WfRecord();
        record.setInstanceId(instanceId);
        record.setTaskId(taskId);
        record.setNodeName(nodeName);
        record.setNodeKey(nodeKey);
        record.setOperatorId(operatorId);
        record.setAction(action);
        record.setOpinion(opinion);
        record.setRecordTime(LocalDateTime.now());
        recordMapper.insert(record);
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Long) {
            return (Long) auth.getPrincipal();
        }
        return SYSTEM_OPERATOR_ID;
    }

    /** 只取已登录用户；无会话返回 null（读口归属判定用，无会话→非参与人） */
    private Long currentUserIdOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (auth != null && auth.getPrincipal() instanceof Long) ? (Long) auth.getPrincipal() : null;
    }

    /** 是否超管（role_key=admin）；数据源未装配时按非超管处理（保守） */
    private boolean isAdmin(Long userId) {
        DataScopeProvider provider = dataScopeProviderHolder == null ? null : dataScopeProviderHolder.getIfAvailable();
        return provider != null && provider.isAdmin(userId);
    }
}
