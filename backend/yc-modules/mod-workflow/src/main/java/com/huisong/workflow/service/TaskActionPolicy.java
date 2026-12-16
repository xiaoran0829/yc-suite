package com.huisong.workflow.service;

import com.huisong.workflow.dto.GraphModel;
import com.huisong.workflow.dto.GraphNode;
import com.huisong.workflow.entity.WfInstance;
import com.huisong.workflow.entity.WfTask;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 任务可用动作判定 —— <b>单一真源</b>（M3 分工卡 §14.4 / §16 #4）。
 *
 * <p>列表内联布尔（{@code WfTaskVO}）与审批台 {@code GET /wf/tasks/{id}/actions} 必须由本类算出，
 * 前端不得再用「状态 + 节点位置 + 权限」自行推导按钮可见性（防 M2「画得出、跑不通」重演）。
 * 与 403 拦截同源：本类判 {@code NOT_ASSIGNEE} 的口径与 {@code WorkflowServiceImpl} 的归属硬拦一致。</p>
 *
 * <p><b>孤儿实例（{@code def_id IS NULL} 或按版本锁取不到定义行）首判</b>（令单 L7-2 / 卡 §19.10.1）：
 * 直接返回 {@code DEF_MISSING}、全部 {@code can*} = false、{@code actions} = 空数组，
 * <b>不抛 409</b>（查询口不抛错，写口才抛）。</p>
 *
 * <p>{@code denyCode} 八值 <b>只追加、不改义、不复用</b>（卡 §14.6）：原七值字面不动，
 * 第 8 值 {@link #DENY_DEF_MISSING} 追加在末尾。</p>
 *
 * @author 老周
 * @since 2026-10-20
 */
public final class TaskActionPolicy {

    /** 无拒绝原因。 */
    public static final String DENY_NONE = "NONE";
    /** 非当前处理人。 */
    public static final String DENY_NOT_ASSIGNEE = "NOT_ASSIGNEE";
    /** 实例已结束。 */
    public static final String DENY_INSTANCE_CLOSED = "INSTANCE_CLOSED";
    /** 任务已处理。 */
    public static final String DENY_TASK_HANDLED = "TASK_HANDLED";
    /** 无可退回的上级节点。 */
    public static final String DENY_NO_PARENT_NODE = "NO_PARENT_NODE";
    /** 退回次数到顶。 */
    public static final String DENY_RETURN_LIMIT = "RETURN_LIMIT";
    /** 非审批节点，不可加签。 */
    public static final String DENY_NOT_APPROVE_NODE = "NOT_APPROVE_NODE";
    /**
     * 第 8 值（追加）：流程定义缺失（历史单据）。
     *
     * <p>append-only：前七值字面与顺序不得改（卡 §14.6 纪律：只追加、不改义、不复用）。</p>
     */
    public static final String DENY_DEF_MISSING = "DEF_MISSING";

    /** 八值全集（顺序即登记顺序；新增只许往后加）。 */
    public static final List<String> DENY_CODES = Collections.unmodifiableList(List.of(
            DENY_NONE,
            DENY_NOT_ASSIGNEE,
            DENY_INSTANCE_CLOSED,
            DENY_TASK_HANDLED,
            DENY_NO_PARENT_NODE,
            DENY_RETURN_LIMIT,
            DENY_NOT_APPROVE_NODE,
            DENY_DEF_MISSING));

    /** 孤儿实例的中文提示（令单 L7 / 卡 §19.10.1，前端 tooltip 与 409 文案同一句）。 */
    public static final String MSG_DEF_MISSING = "流程定义缺失（历史单据），仅可查看";

    /** 退回次数上限（卡 §14.4：{@code returnCount < 3}）。 */
    public static final int RETURN_LIMIT = 3;

    /** 动作码：与接口动作名同字面（approve/reject/return/addsign/transfer）。 */
    public static final String ACTION_APPROVE = "approve";
    public static final String ACTION_REJECT = "reject";
    public static final String ACTION_RETURN = "return";
    public static final String ACTION_ADDSIGN = "addsign";
    public static final String ACTION_TRANSFER = "transfer";

    private static final int TASK_TODO = 0;
    private static final int TASK_CC_UNREAD = 5;
    private static final int TASK_CC_READ = 6;
    private static final int INST_APPROVING = 0;

    private static final String TYPE_START = "start";
    private static final String TYPE_APPROVE = "approve";
    private static final String TYPE_COUNTERSIGN = "countersign";

    private TaskActionPolicy() {
    }

    /**
     * 判定一条任务的可执行动作。
     *
     * @param task         任务（非空；为空由调用方先回 404）
     * @param instance     实例（可为空，视为不可操作）
     * @param graph        实例锁定版本的图；孤儿/解析失败为 {@code null}
     * @param viewerId     当前用户
     * @param defMissing   定义缺失（孤儿）标记，<b>首判</b>
     * @param returnCount  该任务所在节点已退回次数（孤儿场景可不查，传 0）
     * @return 判定结果（不返回 null）
     */
    public static Evaluation evaluate(WfTask task, WfInstance instance, GraphModel graph,
                                      Long viewerId, boolean defMissing, int returnCount) {
        Evaluation e = new Evaluation();
        e.taskKind = taskKind(task);

        // ① 孤儿实例首判：查询口不抛错，全空 + DEF_MISSING（卡 §19.10.1-2）
        if (defMissing) {
            e.denyCode = DENY_DEF_MISSING;
            e.denyReason = MSG_DEF_MISSING;
            e.actions = Collections.emptyList();
            return e;
        }

        // ② 实例已结束
        if (instance == null || instance.getStatus() == null
                || instance.getStatus() != INST_APPROVING) {
            e.denyCode = DENY_INSTANCE_CLOSED;
            e.denyReason = "流程已结束，仅可查看";
            e.actions = Collections.emptyList();
            return e;
        }

        // ③ 任务已处理（知会任务同属「非待办」）
        if (task.getStatus() == null || task.getStatus() != TASK_TODO) {
            e.denyCode = DENY_TASK_HANDLED;
            e.denyReason = "该待办已被处理，请刷新列表";
            e.actions = Collections.emptyList();
            return e;
        }

        // ④ 归属硬拦（与 WorkflowServiceImpl 的 403 同源）
        if (viewerId == null || !Objects.equals(task.getAssigneeId(), viewerId)) {
            e.denyCode = DENY_NOT_ASSIGNEE;
            e.denyReason = "无权处理该待办（非当前处理人）";
            e.actions = Collections.emptyList();
            return e;
        }

        GraphNode node = resolveNode(graph, task);
        String nodeType = node == null ? null : node.getType();
        boolean approveNode = TYPE_APPROVE.equals(nodeType) || TYPE_COUNTERSIGN.equals(nodeType);

        e.canApprove = approveNode;
        e.canReject = approveNode;
        e.canTransfer = true;
        e.canAddSign = approveNode;

        // 退回：父节点非空且不是 start，且退回次数 < 3（卡 §14.4 / Q5）
        String parentKey = task.getParentNodeKey();
        GraphNode parent = graph == null ? null : graph.node(parentKey);
        if (!StringUtils.hasText(parentKey) || parent == null
                || TYPE_START.equals(parent.getType())) {
            e.canReturn = false;
            e.denyCode = approveNode ? DENY_NONE : DENY_NO_PARENT_NODE;
            e.denyReason = "当前节点无可退回的上级节点";
        } else if (returnCount >= RETURN_LIMIT) {
            e.canReturn = false;
            e.denyCode = approveNode ? DENY_NONE : DENY_RETURN_LIMIT;
            e.denyReason = "退回次数已达上限（" + RETURN_LIMIT + " 次）";
        } else {
            e.canReturn = true;
            e.returnTargets = List.of(new ReturnTarget(parentKey, parent.getName(),
                    parent.getType(), "prev"));
        }

        if (approveNode) {
            // 已能审批：denyCode=NONE；denyReason 只承载「某按钮为何不可用」的 tooltip
            e.denyCode = DENY_NONE;
        } else {
            e.denyCode = DENY_NOT_APPROVE_NODE;
            e.denyReason = "当前节点非审批节点";
        }

        e.actions = allowedActions(e);
        return e;
    }

    /** 允许的动作码列表（空场景返回不可变空表，不返回 null）。 */
    public static List<String> allowedActions(Evaluation e) {
        List<String> actions = new ArrayList<>(5);
        if (Boolean.TRUE.equals(e.canApprove)) {
            actions.add(ACTION_APPROVE);
        }
        if (Boolean.TRUE.equals(e.canReject)) {
            actions.add(ACTION_REJECT);
        }
        if (Boolean.TRUE.equals(e.canReturn)) {
            actions.add(ACTION_RETURN);
        }
        if (Boolean.TRUE.equals(e.canAddSign)) {
            actions.add(ACTION_ADDSIGN);
        }
        if (Boolean.TRUE.equals(e.canTransfer)) {
            actions.add(ACTION_TRANSFER);
        }
        return actions.isEmpty() ? Collections.emptyList() : List.copyOf(actions);
    }

    /**
     * taskKind（卡 §14.5 四值）：cc → cc；有 sign_group → countersign；其余 approve。
     *
     * <p><b>addsign 的口径留给 U2 后续提交</b>：卡 §14.5 要求按「同 sign_group 内 create_time 最早 /
     * id 最小的非 addsign 任务」推导原任务，纯函数拿不到库内同组任务，
     * 这里<b>不猜</b>（猜错会让前端把加签任务画成会签）。</p>
     */
    public static String taskKind(WfTask task) {
        if (task == null) {
            return TYPE_APPROVE;
        }
        Integer status = task.getStatus();
        if (status != null && (status == TASK_CC_UNREAD || status == TASK_CC_READ)) {
            return "cc";
        }
        if (StringUtils.hasText(task.getSignGroup())) {
            return "countersign";
        }
        return TYPE_APPROVE;
    }

    /** 任务所在节点 key：优先任务自带 nodeKey，退而按 nodeName 匹配（与引擎 resolveNodeKey 同口径）。 */
    public static String resolveNodeKey(GraphModel graph, WfTask task) {
        if (graph == null || task == null) {
            return StringUtils.hasText(task == null ? null : task.getNodeKey())
                    ? task.getNodeKey() : null;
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

    private static GraphNode resolveNode(GraphModel graph, WfTask task) {
        String key = resolveNodeKey(graph, task);
        return graph == null || key == null ? null : graph.node(key);
    }

    /** 退回候选（卡 §14.3：M3 只产 prev）。 */
    public static final class ReturnTarget {

        private final String nodeKey;
        private final String nodeName;
        private final String nodeType;
        private final String kind;

        public ReturnTarget(String nodeKey, String nodeName, String nodeType, String kind) {
            this.nodeKey = nodeKey;
            this.nodeName = nodeName;
            this.nodeType = nodeType;
            this.kind = kind;
        }

        public String getNodeKey() {
            return nodeKey;
        }

        public String getNodeName() {
            return nodeName;
        }

        public String getNodeType() {
            return nodeType;
        }

        public String getKind() {
            return kind;
        }
    }

    /** 判定结果（纯数据，不依赖 Spring / DB）。 */
    public static final class Evaluation {

        private String taskKind;
        private Boolean canApprove = Boolean.FALSE;
        private Boolean canReject = Boolean.FALSE;
        private Boolean canTransfer = Boolean.FALSE;
        private Boolean canReturn = Boolean.FALSE;
        private Boolean canAddSign = Boolean.FALSE;
        private String denyCode = DENY_NONE;
        private String denyReason;
        private List<ReturnTarget> returnTargets = Collections.emptyList();
        private List<String> actions = Collections.emptyList();

        public String getTaskKind() {
            return taskKind;
        }

        public Boolean getCanApprove() {
            return canApprove;
        }

        public Boolean getCanReject() {
            return canReject;
        }

        public Boolean getCanTransfer() {
            return canTransfer;
        }

        public Boolean getCanReturn() {
            return canReturn;
        }

        public Boolean getCanAddSign() {
            return canAddSign;
        }

        public String getDenyCode() {
            return denyCode;
        }

        public String getDenyReason() {
            return denyReason;
        }

        public List<ReturnTarget> getReturnTargets() {
            return returnTargets;
        }

        public List<String> getActions() {
            return actions;
        }
    }
}
