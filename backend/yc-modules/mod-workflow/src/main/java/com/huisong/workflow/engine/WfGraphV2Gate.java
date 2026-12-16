package com.huisong.workflow.engine;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.huisong.workflow.service.WfDefValidator;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * v2 图门禁（M2 · A 级 · 令 CEO-20261019-02）。
 *
 * <p>定位：在 {@link WfDefValidator} 之前**先**跑一道门禁，补齐两项 M1 遗留缺口——
 * <b>G1</b>（{@code edges} 必须由 {@code next}/{@code condition.branches[].target}+{@code default}
 * 派生，二者不一致即拒绝）与 <b>G3</b>（{@code version} 必须严格等于 2）。
 * 门禁无错时，下游 {@code WfDefValidator.validate} 的入参与返回**与今日逐字等价**。</p>
 *
 * <p>为什么不改 {@code WfDefValidator}：它是 M1 已上线冻结件（令号明令 {@code git diff} 为空）。
 * 故本类为**新文件**，唯一挂钩点是 {@code WfDefServiceImpl} 的四处校验调用改为走本类。</p>
 *
 * <p>边界（与契约 v0.2 §A4/A10 一致）：</p>
 * <ul>
 *   <li>{@code graphJson} 为空 → 不介入（v1-only 路径零影响）；</li>
 *   <li>{@code graphJson} 非对象 / 非法 JSON → 不介入（结构错误仍由 validator 报，避免重复报错）；</li>
 *   <li>{@code nodes} 缺失、空数组或非数组 → 不介入（空图视作未配置，与 validator 同口径）；</li>
 *   <li>只做「版本」与「边派生一致性」两件事，不重复 validator 的语义校验。</li>
 * </ul>
 *
 * @since 2026-10-19
 */
public final class WfGraphV2Gate {

    private static final ObjectMapper JSON = new ObjectMapper();

    /** 版式错误统一文案（令号硬验收第 3 条：必须命中「仅支持 version=2」）。 */
    static final String VERSION_UNSUPPORTED = "流程图(graphJson)版本不受支持：仅支持 version=2";

    private WfGraphV2Gate() {
    }

    /**
     * 门禁 + 原校验器（挂钩点用）。
     *
     * <p>签名与 {@link WfDefValidator#validate(String, String, String, String, String)} 完全一致，
     * 便于 Service 层一处替换；门禁错误排在前，validator 结果原样追加，**不吞、不改写**。</p>
     *
     * @return 门禁错误 + validator 错误的合并列表；门禁无错时与单独调用 validator 逐字相等
     */
    public static List<String> validate(String defKey, String defName, String nodeJson,
                                        String graphJson, String remark) {
        List<String> errors = new ArrayList<>(check(graphJson));
        errors.addAll(WfDefValidator.validate(defKey, defName, nodeJson, graphJson, remark));
        return errors;
    }

    /**
     * 门禁本体（纯函数，便于单测直接跑）。
     *
     * @param graphJson 可视化图形 JSON（可空）
     * @return 错误列表；不适用时返回空列表
     */
    public static List<String> check(String graphJson) {
        List<String> errors = new ArrayList<>();
        if (!StringUtils.hasText(graphJson)) {
            return errors;
        }
        JsonNode root;
        try {
            root = JSON.readTree(graphJson);
        } catch (Exception e) {
            // 非法 JSON 属结构错误，归 validator 报，门禁不抢口径
            return errors;
        }
        if (root == null || !root.isObject()) {
            return errors;
        }
        JsonNode nodes = root.get("nodes");
        if (nodes == null || !nodes.isArray() || nodes.isEmpty()) {
            // 空图 / 非数组：与 validator「空图视作未配置」同口径，门禁不介入
            return errors;
        }

        checkVersion(root, errors);
        checkEdges(nodes, root.get("edges"), errors);
        return errors;
    }

    /** G3：version 必须存在且严格 = 2（缺失、null、非数字、≠2 一律拒绝）。 */
    private static void checkVersion(JsonNode root, List<String> errors) {
        JsonNode version = root.get("version");
        if (version == null || version.isNull()) {
            errors.add(VERSION_UNSUPPORTED + "（实际：缺失）");
            return;
        }
        if (!version.isIntegralNumber() || version.asInt() != 2) {
            errors.add(VERSION_UNSUPPORTED + "（实际 " + version.asText() + "）");
        }
    }

    /** G1：edges 集必须与 next/branches/default 派生集完全相等（缺一条、多一条都拒）。 */
    private static void checkEdges(JsonNode nodes, JsonNode edges, List<String> errors) {
        Set<String> derived = new LinkedHashSet<>();
        for (JsonNode node : nodes) {
            if (node == null || !node.isObject()) {
                continue;
            }
            String from = text(node.get("key"));
            if (!StringUtils.hasText(from)) {
                // key 缺失归 validator 报
                continue;
            }
            if ("condition".equals(text(node.get("type")))) {
                JsonNode condition = node.get("condition");
                if (condition != null && condition.isObject()) {
                    JsonNode branches = condition.get("branches");
                    if (branches != null && branches.isArray()) {
                        for (JsonNode branch : branches) {
                            if (branch != null && branch.isObject()) {
                                addEdge(derived, from, text(branch.get("target")));
                            }
                        }
                    }
                    addEdge(derived, from, text(condition.get("default")));
                }
            } else {
                addEdge(derived, from, text(node.get("next")));
            }
        }

        Set<String> actual = new LinkedHashSet<>();
        if (edges != null && edges.isArray()) {
            for (JsonNode edge : edges) {
                if (edge != null && edge.isObject()) {
                    addEdge(actual, text(edge.get("from")), text(edge.get("to")));
                }
            }
        }

        for (String id : derived) {
            if (!actual.contains(id)) {
                errors.add("流程图 edges 与节点关系不一致：缺少连线 " + id
                        + "（该边由 next/branches/default 派生，未出现在 edges）");
            }
        }
        for (String id : actual) {
            if (!derived.contains(id)) {
                errors.add("流程图 edges 与节点关系不一致：多余连线 " + id
                        + "（未由 next/branches/default 派生）");
            }
        }
    }

    private static void addEdge(Set<String> target, String from, String to) {
        if (StringUtils.hasText(from) && StringUtils.hasText(to)) {
            target.add(from + "→" + to);
        }
    }

    private static String text(JsonNode node) {
        return (node == null || node.isNull()) ? null : node.asText();
    }
}
