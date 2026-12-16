package com.huisong.workflow.engine;

import com.huisong.workflow.service.WfDefValidator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link WfGraphV2Gate} 单测（令 CEO-20261019-02 硬验收第 1/3/4 条）。
 *
 * <p>三组断言：</p>
 * <ol>
 *   <li><b>G1</b>：edges 与 next/branches+default 派生集不一致 → 报错且文案命中边与节点 key；</li>
 *   <li><b>G3</b>：version 缺失/≠2/非数字 → 「仅支持 version=2」；</li>
 *   <li><b>等价性</b>：合法图上门禁零错时，{@code WfGraphV2Gate.validate} 与
 *       {@code WfDefValidator.validate} 返回**逐字相等**（证明门禁不改既有语义）；v1-only / 空图不介入。</li>
 * </ol>
 *
 * @since 2026-10-19
 */
class WfGraphV2GateTest {

    private static final String NODE_JSON =
            "[{\"nodeName\":\"A\",\"assigneeType\":\"user\",\"assigneeValue\":12}]";

    /** 合法 v2 图：start→a1→c1(amount>=50000→a2 / default end)→a2→end。 */
    private static String validGraph() {
        return "{"
                + "\"version\":2,"
                + "\"vars\":[{\"name\":\"amount\",\"type\":\"number\"}],"
                + "\"nodes\":["
                + "{\"key\":\"start\",\"type\":\"start\",\"name\":\"开始\",\"next\":\"a1\"},"
                + "{\"key\":\"a1\",\"type\":\"approve\",\"name\":\"部门审批\",\"assignee\":{\"type\":\"user\",\"value\":12},\"next\":\"c1\"},"
                + "{\"key\":\"c1\",\"type\":\"condition\",\"name\":\"金额分支\",\"condition\":{\"branches\":[{\"expr\":\"amount >= 50000\",\"target\":\"a2\"}],\"default\":\"end\"}},"
                + "{\"key\":\"a2\",\"type\":\"approve\",\"name\":\"财务复核\",\"assignee\":{\"type\":\"user\",\"value\":13},\"next\":\"end\"},"
                + "{\"key\":\"end\",\"type\":\"end\",\"name\":\"结束\"}"
                + "],"
                + "\"edges\":["
                + "{\"from\":\"start\",\"to\":\"a1\"},{\"from\":\"a1\",\"to\":\"c1\"},"
                + "{\"from\":\"c1\",\"to\":\"a2\"},{\"from\":\"c1\",\"to\":\"end\"},"
                + "{\"from\":\"a2\",\"to\":\"end\"}"
                + "]}";
    }

    private static List<String> check(String graphJson) {
        return WfGraphV2Gate.check(graphJson);
    }

    // ---------------------------------------------------------------- 等价性（门禁零错 = 行为不变）

    @Test
    @DisplayName("合法图：门禁零错误，且合并结果与 validator 逐字相等")
    void validGraphPassthrough() {
        assertTrue(check(validGraph()).isEmpty(), "合法图不应产生门禁错误");
        List<String> viaGate = WfGraphV2Gate.validate("oa_apply", "流程", NODE_JSON, validGraph(), null);
        List<String> direct = WfDefValidator.validate("oa_apply", "流程", NODE_JSON, validGraph(), null);
        assertEquals(direct, viaGate, "门禁零错时必须与 validator 返回逐字相等");
    }

    @Test
    @DisplayName("v1-only：graphJson 为空 → 门禁不介入")
    void v1OnlyUntouched() {
        assertTrue(check(null).isEmpty());
        assertTrue(check("").isEmpty());
        assertTrue(check("   ").isEmpty());
    }

    @Test
    @DisplayName("空图 / 无 version 的空节点数组 → 门禁不介入（与 validator 空图口径一致）")
    void emptyGraphUntouched() {
        assertTrue(check("{\"nodes\":[],\"edges\":[]}").isEmpty());
    }

    @Test
    @DisplayName("非法 JSON / 非对象 → 不抢 validator 口径")
    void malformedUntouched() {
        assertTrue(check("{not-json").isEmpty());
        assertTrue(check("[]").isEmpty());
    }

    // ---------------------------------------------------------------- G3：version 严格 = 2

    @Test
    @DisplayName("G3：version=3 → 拒绝，文案含「仅支持 version=2」")
    void versionThreeRejected() {
        List<String> errors = check(validGraph().replace("\"version\":2", "\"version\":3"));
        assertEquals(1, errors.size(), errors.toString());
        assertTrue(errors.get(0).contains("仅支持 version=2"), errors.get(0));
        assertTrue(errors.get(0).contains("3"), errors.get(0));
    }

    @Test
    @DisplayName("G3：version 缺失（nodes 非空）→ 拒绝")
    void versionMissingRejected() {
        List<String> errors = check(validGraph().replace("\"version\":2,", ""));
        assertEquals(1, errors.size(), errors.toString());
        assertTrue(errors.get(0).contains("仅支持 version=2"), errors.get(0));
    }

    @Test
    @DisplayName("G3：version 为字符串 \"2\" → 拒绝（严格要求数字 2）")
    void versionStringRejected() {
        List<String> errors = check(validGraph().replace("\"version\":2", "\"version\":\"2\""));
        assertEquals(1, errors.size(), errors.toString());
        assertTrue(errors.get(0).contains("仅支持 version=2"), errors.get(0));
    }

    @Test
    @DisplayName("G3 错误排在 validator 错误之前，且 validator 结果不被吞")
    void gateErrorsPrecedeValidator() {
        String graph = validGraph()
                .replace("\"version\":2", "\"version\":3")
                .replace("\"type\":\"approve\",\"name\":\"部门审批\"", "\"type\":\"timer\",\"name\":\"部门审批\"");
        List<String> errors = WfGraphV2Gate.validate("oa_apply", "流程", NODE_JSON, graph, null);
        assertTrue(errors.size() >= 2, errors.toString());
        assertTrue(errors.get(0).contains("仅支持 version=2"), errors.toString());
        assertTrue(errors.stream().anyMatch(e -> e.contains("类型非法：timer")), errors.toString());
    }

    // ---------------------------------------------------------------- G1：edges 派生一致性

    @Test
    @DisplayName("G1：edges 缺一条（漏 c1→end）→ 报错命中边与节点 key")
    void missingEdgeRejected() {
        String graph = validGraph().replace("{\"from\":\"c1\",\"to\":\"end\"},", "");
        List<String> errors = check(graph);
        assertEquals(1, errors.size(), errors.toString());
        assertTrue(errors.get(0).contains("缺少连线 c1→end"), errors.get(0));
        assertTrue(errors.get(0).contains("next/branches/default"), errors.get(0));
    }

    @Test
    @DisplayName("G1：edges 多一条（start→end）→ 报错命中边与节点 key")
    void extraEdgeRejected() {
        String graph = validGraph().replace("\"edges\":[", "\"edges\":[{\"from\":\"start\",\"to\":\"end\"},");
        List<String> errors = check(graph);
        assertEquals(1, errors.size(), errors.toString());
        assertTrue(errors.get(0).contains("多余连线 start→end"), errors.get(0));
    }

    @Test
    @DisplayName("G1：condition 的 default 边未进 edges → 拒绝")
    void conditionDefaultEdgeRequired() {
        String graph = validGraph().replace("{\"from\":\"c1\",\"to\":\"end\"},", "");
        assertTrue(check(graph).stream().anyMatch(e -> e.contains("c1→end")), check(graph).toString());
    }

    @Test
    @DisplayName("G1：只写 edges、next 没同步（前端画得出、后端跑不通的典型）→ 拒绝")
    void edgeOnlyButNextMissingRejected() {
        // a1 的 next 置空，但 edges 仍保留 a1→c1
        String graph = validGraph().replace("\"next\":\"c1\"", "\"next\":null");
        List<String> errors = check(graph);
        assertFalse(errors.isEmpty(), "edges 多出 a1→c1，应被门禁拒绝");
        assertTrue(errors.stream().anyMatch(e -> e.contains("a1→c1")), errors.toString());
    }

    @Test
    @DisplayName("G1：condition 的 branches 与 default 指向同一节点 → 派生集去重，不误报")
    void duplicateDerivedEdgeDeduped() {
        String graph = validGraph().replace("\"default\":\"end\"", "\"default\":\"a2\"");
        // c1→a2 同时来自 branch 与 default，派生集只算一条；edges 里有 c1→end 则成为多余
        List<String> errors = check(graph);
        assertTrue(errors.stream().noneMatch(e -> e.contains("缺少连线 c1→a2")), errors.toString());
        assertTrue(errors.stream().anyMatch(e -> e.contains("多余连线 c1→end")), errors.toString());
    }
}
