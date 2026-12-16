package com.huisong.workflow.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.huisong.common.exception.BizException;
import com.huisong.workflow.dto.GraphModel;
import com.huisong.workflow.dto.GraphNode;
import com.huisong.workflow.engine.ConditionEvaluator;
import com.huisong.workflow.engine.ConditionEvaluatorImpl;
import com.huisong.workflow.engine.CounterSignConverger;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 流程定义内容校验（纯函数，无外部依赖，便于单测直接跑）。
 *
 * 校验口径同时服务于：1) 保存草稿（失败抛 400）；2) 发布前校验；3) {@code POST /defs/{defKey}/validate} 预检。
 *
 * M1 在既有 v1（node_json 线性）校验之上，新增 **graph_json v2 图校验**：
 * 唯一 start/end、节点 key 唯一、连通性（可达 + 可到 end）、无环、
 * condition 必有 default 与合法 target、assignee 合法（M1 强校验 user/role）、
 * countersign.mode/ratio 合法、表达式在算子/字段白名单内（R5）。
 *
 * @author 老周
 * @since 2026-10-14
 */
public final class WfDefValidator {

    private WfDefValidator() {
    }

    private static final ObjectMapper JSON = new ObjectMapper();

    /** def_key 作用在 node_json 的节点名与 url 上，限制成安全字符集 */
    private static final String DEF_KEY_PATTERN = "^[A-Za-z][A-Za-z0-9_]{1,63}$";

    /** v1 处理人类型白名单（v1 只支持这四类） */
    private static final Set<String> ASSIGNEE_TYPES = Set.of("user", "role", "dept_leader", "dept");

    private static final int DEF_NAME_MAX = 100;

    private static final int NODE_NAME_MAX = 100;

    private static final int REMARK_MAX = 255;

    /** 图校验用的条件求值器（纯解析/白名单校验，无状态） */
    private static final ConditionEvaluator EVALUATOR = new ConditionEvaluatorImpl();

    /**
     * 校验一份流程定义内容。
     *
     * @param defKey    流程标识（新建时必填；编辑时可传 null，跳过该项校验）
     * @param defName   流程名称
     * @param nodeJson  线性节点 JSON 数组
     * @param graphJson 可视化图形 JSON（可空）
     * @param remark    备注（可空）
     * @return 错误列表，空表示通过
     */
    public static List<String> validate(String defKey, String defName, String nodeJson,
                                        String graphJson, String remark) {
        List<String> errors = new ArrayList<>();

        if (defKey != null) {
            if (!StringUtils.hasText(defKey)) {
                errors.add("流程标识不能为空");
            } else if (!defKey.matches(DEF_KEY_PATTERN)) {
                errors.add("流程标识须字母开头，仅允许字母/数字/下划线，长度 2-64");
            }
        }

        if (!StringUtils.hasText(defName)) {
            errors.add("流程名称不能为空");
        } else if (defName.length() > DEF_NAME_MAX) {
            errors.add("流程名称不能超过 " + DEF_NAME_MAX + " 字");
        }

        if (remark != null && remark.length() > REMARK_MAX) {
            errors.add("备注不能超过 " + REMARK_MAX + " 字");
        }

        validateNodeJson(nodeJson, errors);
        validateGraphJson(graphJson, errors);
        return errors;
    }

    private static void validateNodeJson(String nodeJson, List<String> errors) {
        if (!StringUtils.hasText(nodeJson)) {
            errors.add("节点配置(nodeJson)不能为空");
            return;
        }
        JsonNode root;
        try {
            root = JSON.readTree(nodeJson);
        } catch (Exception e) {
            errors.add("节点配置(nodeJson)不是合法 JSON");
            return;
        }
        if (root == null || !root.isArray()) {
            errors.add("节点配置(nodeJson)必须是节点数组");
            return;
        }
        if (root.isEmpty()) {
            errors.add("节点配置至少包含一个节点");
            return;
        }
        for (int i = 0; i < root.size(); i++) {
            JsonNode node = root.get(i);
            String label = "第 " + (i + 1) + " 个节点";
            if (!node.isObject()) {
                errors.add(label + "必须是对象");
                continue;
            }
            JsonNode name = node.get("nodeName");
            if (name == null || !StringUtils.hasText(name.asText())) {
                errors.add(label + "缺少节点名称(nodeName)");
            } else if (name.asText().length() > NODE_NAME_MAX) {
                errors.add(label + "名称不能超过 " + NODE_NAME_MAX + " 字");
            }
            JsonNode type = node.get("assigneeType");
            if (type != null && StringUtils.hasText(type.asText())
                    && !ASSIGNEE_TYPES.contains(type.asText())) {
                errors.add(label + "处理人类型(assigneeType)只能是 " + ASSIGNEE_TYPES);
            }
        }
    }

    private static void validateGraphJson(String graphJson, List<String> errors) {
        if (!StringUtils.hasText(graphJson)) {
            // 图形对线性流程非必填：PC 老定义只有 node_json，兼容放行
            return;
        }
        JsonNode root;
        try {
            root = JSON.readTree(graphJson);
        } catch (Exception e) {
            errors.add("流程图(graphJson)不是合法 JSON");
            return;
        }
        if (root == null || !root.isObject()) {
            errors.add("流程图(graphJson)必须是对象({nodes,edges})");
            return;
        }
        JsonNode nodes = root.get("nodes");
        if (nodes != null && !nodes.isArray()) {
            errors.add("流程图(graphJson).nodes 必须是数组");
            return;
        }
        JsonNode edges = root.get("edges");
        if (edges != null && !edges.isArray()) {
            errors.add("流程图(graphJson).edges 必须是数组");
            return;
        }
        // 结构性通过后，做 v2 图语义校验（仅当确为 v2：有 version=2 或节点带 key/type）
        validateGraphV2(graphJson, root, errors);
    }

    /** graph_json v2 图语义校验（唯一 start/end、连通、无环、condition 有 default、白名单）。 */
    private static void validateGraphV2(String graphJson, JsonNode root, List<String> errors) {
        JsonNode nodesNode = root.get("nodes");
        boolean v2 = root.hasNonNull("version") && root.get("version").asInt() == 2;
        if (!v2 && nodesNode != null && nodesNode.isArray()) {
            for (JsonNode n : nodesNode) {
                if (n.hasNonNull("key") || n.hasNonNull("type")) {
                    v2 = true;
                    break;
                }
            }
        }
        if (!v2) {
            // 非 v2 结构（如 P1 早期只有 nodes/edges 数组），只做上面的结构校验
            return;
        }

        GraphModel model;
        try {
            model = JSON.readValue(graphJson, GraphModel.class);
        } catch (Exception e) {
            errors.add("流程图(graphJson)解析为 v2 模型失败：" + e.getMessage());
            return;
        }
        List<GraphNode> nodes = model.getNodes();
        if (nodes == null || nodes.isEmpty()) {
            // 空图视作未配置（与 v1 兼容：老定义可不配图），不做图校验
            return;
        }

        // 1) key 唯一非空
        Map<String, GraphNode> byKey = new LinkedHashMap<>();
        for (int i = 0; i < nodes.size(); i++) {
            GraphNode node = nodes.get(i);
            String label = "第 " + (i + 1) + " 个节点";
            if (node == null) {
                errors.add(label + "不能为空");
                continue;
            }
            if (!StringUtils.hasText(node.getKey())) {
                errors.add(label + "缺少节点 key");
                continue;
            }
            if (byKey.containsKey(node.getKey())) {
                errors.add("节点 key 重复：" + node.getKey());
            } else {
                byKey.put(node.getKey(), node);
            }
            if (!StringUtils.hasText(node.getType())) {
                errors.add("节点[" + node.getKey() + "]缺少类型(type)");
            } else if (!GraphNode.NODE_TYPES.contains(node.getType())) {
                errors.add("节点[" + node.getKey() + "]类型非法：" + node.getType() + "，白名单 " + GraphNode.NODE_TYPES);
            }
        }

        // 2) 唯一 start / end
        long starts = nodes.stream().filter(n -> n != null && "start".equals(n.getType())).count();
        long ends = nodes.stream().filter(n -> n != null && "end".equals(n.getType())).count();
        if (starts != 1) {
            errors.add("流程图必须且只能有一个 start 节点，实际 " + starts + " 个");
        }
        if (ends != 1) {
            errors.add("流程图必须且只能有一个 end 节点，实际 " + ends + " 个");
        }

        // 3) 字段白名单（vars 声明）。
        //    静态白名单仅在 vars 非空时生效；vars 为空时不限制静态字段，但运行期强制
        //    「被引用字段必须存在于 ctx」（见 ConditionEvaluator.eval），故并非放行任意字段。
        //    定义期无 ctx，只能做语法/算子/深度校验（契约 §七·3 / Q1）。
        Set<String> allowedFields = new HashSet<>();
        if (model.getVars() != null) {
            for (GraphModel.GraphVar v : model.getVars()) {
                if (v != null && StringUtils.hasText(v.getName())) {
                    allowedFields.add(v.getName());
                }
            }
        }

        // 4) 逐节点语义校验 + 后继引用完整性
        for (GraphNode node : byKey.values()) {
            if (node.getType() == null) {
                continue;
            }
            switch (node.getType()) {
                case "countersign":
                    validateCounterSign(node, errors);
                    validateNextExistence(node, byKey, errors);
                    break;
                case "condition":
                    validateCondition(node, byKey, allowedFields, errors);
                    break;
                case "end":
                    if (StringUtils.hasText(node.getNext())) {
                        errors.add("end 节点[" + node.getKey() + "]不应有 next");
                    }
                    break;
                default:
                    validateNextExistence(node, byKey, errors);
                    break;
            }
            // start/approve/countersign/cc 的 assignee（countersign 也需处理人）
            if ("start".equals(node.getType()) && node.getAssignee() != null) {
                errors.add("start 节点[" + node.getKey() + "]不应配置处理人");
            }
            if ("approve".equals(node.getType()) || "countersign".equals(node.getType())
                    || "cc".equals(node.getType())) {
                validateAssignee(node, errors, node.getType());
            }
        }

        // 5) 边引用完整性
        if (model.getEdges() != null) {
            for (GraphModel.GraphEdge edge : model.getEdges()) {
                if (edge == null) {
                    errors.add("流程图存在空连线");
                    continue;
                }
                if (!StringUtils.hasText(edge.getFrom()) || !byKey.containsKey(edge.getFrom())) {
                    errors.add("连线 from 指向不存在的节点：" + edge.getFrom());
                }
                if (!StringUtils.hasText(edge.getTo()) || !byKey.containsKey(edge.getTo())) {
                    errors.add("连线 to 指向不存在的节点：" + edge.getTo());
                }
            }
        }

        // 6) 连通性（start 可达全部）+ 可到 end
        if (starts == 1 && ends == 1) {
            validateReachability(nodes, byKey, errors);
        }

        // 7) 无环
        if (starts == 1) {
            validateAcyclic(nodes, byKey, errors);
        }
    }

    private static void validateCounterSign(GraphNode node, List<String> errors) {
        GraphNode.CounterSign cs = node.getCountersign();
        if (cs == null) {
            errors.add("会签节点[" + node.getKey() + "]缺少 countersign 配置");
            return;
        }
        if (!StringUtils.hasText(cs.getMode()) || !CounterSignConverger.MODES.contains(cs.getMode())) {
            errors.add("会签节点[" + node.getKey() + "]mode 非法：" + cs.getMode() + "，白名单 " + CounterSignConverger.MODES);
            return;
        }
        if ("ratio".equals(cs.getMode())) {
            BigDecimal ratio = cs.getRatio();
            if (ratio == null) {
                errors.add("会签节点[" + node.getKey() + "]mode=ratio 必须指定 ratio");
            } else if (ratio.compareTo(BigDecimal.ZERO) <= 0 || ratio.compareTo(BigDecimal.ONE) > 0) {
                errors.add("会签节点[" + node.getKey() + "]ratio 必须落在 (0,1]，实际 " + ratio.toPlainString());
            }
        }
    }

    private static void validateCondition(GraphNode node, Map<String, GraphNode> byKey,
                                          Set<String> allowedFields, List<String> errors) {
        GraphNode.Condition cond = node.getCondition();
        if (cond == null) {
            errors.add("条件节点[" + node.getKey() + "]缺少 condition 配置");
            return;
        }
        if (!StringUtils.hasText(cond.getDefaultTarget())) {
            errors.add("条件节点[" + node.getKey() + "]必须配置 default 分支");
        } else if (!byKey.containsKey(cond.getDefaultTarget())) {
            errors.add("条件节点[" + node.getKey() + "]default 指向不存在的节点：" + cond.getDefaultTarget());
        }
        if (StringUtils.hasText(node.getNext())) {
            errors.add("条件节点[" + node.getKey() + "]应走 branches，不应同时配置 next");
        }
        List<GraphNode.Branch> branches = cond.getBranches();
        if (branches == null || branches.isEmpty()) {
            errors.add("条件节点[" + node.getKey() + "]至少需要一个分支");
            return;
        }
        for (int i = 0; i < branches.size(); i++) {
            GraphNode.Branch b = branches.get(i);
            String label = "条件节点[" + node.getKey() + "]第 " + (i + 1) + " 个分支";
            if (b == null) {
                errors.add(label + "为空");
                continue;
            }
            if (!StringUtils.hasText(b.getExpr())) {
                errors.add(label + "缺少表达式(expr)");
            } else {
                try {
                    EVALUATOR.validateExpression(b.getExpr(), allowedFields);
                } catch (BizException e) {
                    errors.add(label + "表达式非法：" + e.getMessage());
                }
            }
            if (!StringUtils.hasText(b.getTarget())) {
                errors.add(label + "缺少目标(target)");
            } else if (!byKey.containsKey(b.getTarget())) {
                errors.add(label + "target 指向不存在的节点：" + b.getTarget());
            }
        }
    }

    private static void validateAssignee(GraphNode node, List<String> errors, String nodeType) {
        GraphNode.Assignee assignee = node.getAssignee();
        if (assignee == null) {
            // approve 节点必须有处理人；countersign 同理
            if (!"cc".equals(nodeType)) {
                errors.add("节点[" + node.getKey() + "]缺少处理人(assignee)");
            }
            return;
        }
        String type = assignee.getType();
        if (!StringUtils.hasText(type) || !GraphNode.ASSIGNEE_TYPES.contains(type)) {
            errors.add("节点[" + node.getKey() + "]处理人类型非法：" + type + "，白名单 " + GraphNode.ASSIGNEE_TYPES);
            return;
        }
        // M1 仅强校验 user/role 必须有 value；org 类（dept_leader/dept/superior/form）value 允许为空（M3 AssigneeResolver）
        if (("user".equals(type) || "role".equals(type)) && assignee.getValue() == null) {
            errors.add("节点[" + node.getKey() + "]处理人类型 " + type + " 必须指定 value");
        }
    }

    private static void validateNextExistence(GraphNode node, Map<String, GraphNode> byKey, List<String> errors) {
        if (StringUtils.hasText(node.getNext()) && !byKey.containsKey(node.getNext())) {
            errors.add("节点[" + node.getKey() + "]next 指向不存在的节点：" + node.getNext());
        }
    }

    private static void validateReachability(List<GraphNode> nodes, Map<String, GraphNode> byKey, List<String> errors) {
        Set<String> fromStart = bfs(GraphNode.START_KEY, byKey, true);
        Set<String> toEnd = bfs(GraphNode.END_KEY, byKey, false);
        for (GraphNode node : nodes) {
            if (node == null || !StringUtils.hasText(node.getKey())) {
                continue;
            }
            if (!fromStart.contains(node.getKey())) {
                errors.add("节点[" + node.getKey() + "]从 start 不可达");
            }
            if (!toEnd.contains(node.getKey())) {
                errors.add("节点[" + node.getKey() + "]无法到达 end");
            }
        }
    }

    /**
     * 图遍历。
     *
     * @param startKey 起点
     * @param forward  true=按后继正向；false=按前驱反向（用于「可到 end」判定）
     */
    private static Set<String> bfs(String startKey, Map<String, GraphNode> byKey, boolean forward) {
        Set<String> visited = new HashSet<>();
        if (!byKey.containsKey(startKey)) {
            return visited;
        }
        Deque<String> queue = new ArrayDeque<>();
        queue.add(startKey);
        visited.add(startKey);
        while (!queue.isEmpty()) {
            String key = queue.poll();
            List<String> nexts = forward ? successors(byKey.get(key)) : predecessors(key, byKey);
            for (String nx : nexts) {
                if (nx != null && byKey.containsKey(nx) && visited.add(nx)) {
                    queue.add(nx);
                }
            }
        }
        return visited;
    }

    private static List<String> successors(GraphNode node) {
        List<String> out = new ArrayList<>();
        if (node == null) {
            return out;
        }
        if ("condition".equals(node.getType()) && node.getCondition() != null) {
            if (node.getCondition().getBranches() != null) {
                for (GraphNode.Branch b : node.getCondition().getBranches()) {
                    if (b != null && StringUtils.hasText(b.getTarget())) {
                        out.add(b.getTarget());
                    }
                }
            }
            if (StringUtils.hasText(node.getCondition().getDefaultTarget())) {
                out.add(node.getCondition().getDefaultTarget());
            }
            return out;
        }
        if (StringUtils.hasText(node.getNext())) {
            out.add(node.getNext());
        }
        return out;
    }

    private static List<String> predecessors(String key, Map<String, GraphNode> byKey) {
        List<String> out = new ArrayList<>();
        for (GraphNode node : byKey.values()) {
            if (node != null && successors(node).contains(key)) {
                out.add(node.getKey());
            }
        }
        return out;
    }

    private static void validateAcyclic(List<GraphNode> nodes, Map<String, GraphNode> byKey, List<String> errors) {
        Set<String> visiting = new HashSet<>();
        Set<String> done = new HashSet<>();
        for (GraphNode node : byKey.values()) {
            if (node != null && StringUtils.hasText(node.getKey()) && hasCycle(node.getKey(), byKey, visiting, done)) {
                errors.add("流程图存在环（节点[" + node.getKey() + "]处在环上）");
                return;
            }
        }
    }

    private static boolean hasCycle(String key, Map<String, GraphNode> byKey,
                                    Set<String> visiting, Set<String> done) {
        if (done.contains(key)) {
            return false;
        }
        if (!visiting.add(key)) {
            return true;
        }
        for (String nx : successors(byKey.get(key))) {
            if (nx != null && byKey.containsKey(nx) && hasCycle(nx, byKey, visiting, done)) {
                return true;
            }
        }
        visiting.remove(key);
        done.add(key);
        return false;
    }

    /** 供自测/日志展示的合法处理人类型（只读） */
    public static List<String> assigneeTypes() {
        return Arrays.asList("user", "role", "dept_leader", "dept");
    }
}
