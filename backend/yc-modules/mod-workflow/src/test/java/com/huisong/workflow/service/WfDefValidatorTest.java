package com.huisong.workflow.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * WfDefValidator 单测（v1 回归 + v2 图语义校验）。
 *
 * @author feishu-dev
 * @since 2026-10-14
 */
class WfDefValidatorTest {

    private static final String NODE_JSON = "[{\"nodeName\":\"A\",\"assigneeType\":\"user\",\"assigneeValue\":12}]";

    /** 合法 v2 图：start->a1->s1(会签)->c1(条件: amount>=50000 -> a2 / default end)->{a2->end} */
    private static String validGraph() {
        return "{"
                + "\"version\":2,"
                + "\"vars\":[{\"name\":\"amount\",\"type\":\"number\"}],"
                + "\"nodes\":["
                + "{\"key\":\"start\",\"type\":\"start\",\"name\":\"开始\",\"next\":\"a1\"},"
                + "{\"key\":\"a1\",\"type\":\"approve\",\"name\":\"部门审批\",\"assignee\":{\"type\":\"user\",\"value\":12},\"next\":\"s1\"},"
                + "{\"key\":\"s1\",\"type\":\"countersign\",\"name\":\"会签\",\"assignee\":{\"type\":\"role\",\"value\":5},\"next\":\"c1\",\"countersign\":{\"mode\":\"ratio\",\"ratio\":0.5}},"
                + "{\"key\":\"c1\",\"type\":\"condition\",\"name\":\"金额分支\",\"condition\":{\"branches\":[{\"expr\":\"amount >= 50000\",\"target\":\"a2\"}],\"default\":\"end\"}},"
                + "{\"key\":\"a2\",\"type\":\"approve\",\"name\":\"财务复核\",\"assignee\":{\"type\":\"user\",\"value\":13},\"next\":\"end\"},"
                + "{\"key\":\"end\",\"type\":\"end\",\"name\":\"结束\"}"
                + "],"
                + "\"edges\":["
                + "{\"from\":\"start\",\"to\":\"a1\"},{\"from\":\"a1\",\"to\":\"s1\"},{\"from\":\"s1\",\"to\":\"c1\"},"
                + "{\"from\":\"c1\",\"to\":\"a2\"},{\"from\":\"c1\",\"to\":\"end\"},{\"from\":\"a2\",\"to\":\"end\"}"
                + "]}";
    }

    private static List<String> validate(String graphJson) {
        return WfDefValidator.validate("oa_apply", "流程", NODE_JSON, graphJson, null);
    }

    @Test
    @DisplayName("v1 回归：仅 nodeJson（无 graphJson）仍通过")
    void v1OnlyStillOk() {
        assertTrue(WfDefValidator.validate("oa_apply", "流程", NODE_JSON, null, null).isEmpty());
        assertTrue(WfDefValidator.validate("oa_apply", "流程", NODE_JSON, "{\"nodes\":[],\"edges\":[]}", null).isEmpty());
    }

    @Test
    @DisplayName("v2 合法图：零错误")
    void validV2() {
        List<String> errors = validate(validGraph());
        assertTrue(errors.isEmpty(), "期望零错误，实际：" + errors);
    }

    @Test
    @DisplayName("唯一 start/end：重复 start 报错")
    void duplicateStart() {
        String g = validGraph().replace("{\"key\":\"end\",\"type\":\"end\",\"name\":\"结束\"}",
                "{\"key\":\"end\",\"type\":\"end\",\"name\":\"结束\"},{\"key\":\"start2\",\"type\":\"start\",\"name\":\"开始2\",\"next\":\"end\"}");
        assertContains(validate(g), "只能有一个 start");
    }

    @Test
    @DisplayName("condition 必须有 default")
    void conditionMissingDefault() {
        String g = validGraph().replace("\"default\":\"end\"", "\"default\":\"\"");
        assertContains(validate(g), "default");
    }

    @Test
    @DisplayName("condition 的 target 必须存在")
    void conditionBadTarget() {
        String g = validGraph().replace("\"target\":\"a2\"", "\"target\":\"nope\"");
        assertContains(validate(g), "指向不存在的节点");
    }

    @Test
    @DisplayName("无环：指向形成环时报错")
    void cyclic() {
        String g = validGraph().replace(
                "{\"key\":\"a2\",\"type\":\"approve\",\"name\":\"财务复核\",\"assignee\":{\"type\":\"user\",\"value\":13},\"next\":\"end\"}",
                "{\"key\":\"a2\",\"type\":\"approve\",\"name\":\"财务复核\",\"assignee\":{\"type\":\"user\",\"value\":13},\"next\":\"a1\"}");
        assertContains(validate(g), "环");
    }

    @Test
    @DisplayName("连通：孤立节点从 start 不可达")
    void unreachable() {
        String g = validGraph().replace("{\"key\":\"end\",\"type\":\"end\",\"name\":\"结束\"}",
                "{\"key\":\"end\",\"type\":\"end\",\"name\":\"结束\"},{\"key\":\"o1\",\"type\":\"approve\",\"name\":\"孤儿\",\"assignee\":{\"type\":\"user\",\"value\":9},\"next\":\"end\"}");
        assertContains(validate(g), "不可达");
    }

    @Test
    @DisplayName("assignee：类型非白名单报错")
    void badAssigneeType() {
        String g = validGraph().replace("\"type\":\"user\",\"value\":12", "\"type\":\"boss\",\"value\":12");
        assertContains(validate(g), "处理人类型非法");
    }

    @Test
    @DisplayName("assignee：M1 强校验 user/role 必须有 value")
    void userWithoutValue() {
        String g = validGraph().replace("\"type\":\"user\",\"value\":12", "\"type\":\"user\"");
        assertContains(validate(g), "必须指定 value");
    }

    @Test
    @DisplayName("会签：mode 非白名单报错")
    void badCountersignMode() {
        String g = validGraph().replace("\"mode\":\"ratio\",\"ratio\":0.5", "\"mode\":\"most\"");
        assertContains(validate(g), "mode 非法");
    }

    @Test
    @DisplayName("会签：ratio 超范围报错")
    void badCountersignRatio() {
        String g = validGraph().replace("\"ratio\":0.5", "\"ratio\":1.5");
        assertContains(validate(g), "ratio 必须落在");
    }

    @Test
    @DisplayName("表达式：注入样本被拒（R5）")
    void expressionInjection() {
        String g = validGraph().replace("\"expr\":\"amount >= 50000\"", "\"expr\":\"eval(1) == 1\"");
        assertContains(validate(g), "表达式非法");
    }

    @Test
    @DisplayName("表达式：字段越出 vars 白名单被拒")
    void expressionFieldNotDeclared() {
        // vars 只声明 amount，表达式用 secret
        String g = validGraph().replace("\"expr\":\"amount >= 50000\"", "\"expr\":\"secret >= 50000\"");
        assertContains(validate(g), "白名单");
    }

    @Test
    @DisplayName("边引用：连线指向不存在节点报错")
    void edgeBadRef() {
        String g = validGraph().replace("{\"from\":\"a2\",\"to\":\"end\"}", "{\"from\":\"a2\",\"to\":\"ghost\"}");
        assertContains(validate(g), "连线 to 指向不存在的节点");
    }

    private static void assertContains(List<String> errors, String keyword) {
        assertTrue(errors.stream().anyMatch(e -> e.contains(keyword)),
                "期望错误含[" + keyword + "]，实际：" + errors);
    }
}
