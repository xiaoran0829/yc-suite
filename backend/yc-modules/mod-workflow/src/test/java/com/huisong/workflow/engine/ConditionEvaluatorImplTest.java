package com.huisong.workflow.engine;

import com.huisong.common.exception.BizException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 条件表达式求值器单测（受限语法 · 白名单 AST · R5）。
 *
 * 覆盖：白名单算子、AND/OR、IN/NOT_IN/BETWEEN、字符串/数值/布尔、
 *       字段白名单与未命中字段显式报错、**注入样本（函数/脚本/属性访问）一律拒绝**、
 *       类型不可归一转显式报错、深度上限、validateExpression。
 *
 * @author feishu-dev
 * @since 2026-10-14
 */
class ConditionEvaluatorImplTest {

    private final ConditionEvaluator evaluator = new ConditionEvaluatorImpl();

    private Map<String, Object> ctx() {
        Map<String, Object> m = new HashMap<>();
        m.put("amount", 60000);
        m.put("level", 1);
        m.put("dept", "研发");
        m.put("vip", true);
        return m;
    }

    // ---------- 正常 ----------

    @Test
    @DisplayName("AND + IN：复合表达式命中")
    void andIn_true() {
        assertTrue(evaluator.eval("amount >= 50000 AND level IN [1,2]", ctx()));
    }

    @Test
    @DisplayName("AND + IN：分支不命中")
    void andIn_false() {
        Map<String, Object> c = ctx();
        c.put("level", 9);
        assertFalse(evaluator.eval("amount >= 50000 AND level IN [1,2]", c));
    }

    @Test
    @DisplayName("OR 优先级低于 AND：a AND b OR c")
    void orPrecedence() {
        Map<String, Object> c = new HashMap<>();
        c.put("a", 1);
        c.put("b", 2);
        c.put("c", 3);
        // (a==1 AND b==99) OR c==3 -> true
        assertTrue(evaluator.eval("a == 1 AND b == 99 OR c == 3", c));
    }

    @Test
    @DisplayName("括号分组 + 比较算子")
    void parenGroup() {
        Map<String, Object> c = new HashMap<>();
        c.put("a", 5);
        assertTrue(evaluator.eval("(a > 3 AND a < 10)", c));
        assertFalse(evaluator.eval("(a > 30 AND a < 10)", c));
    }

    @Test
    @DisplayName("BETWEEN / NOT_IN / != / 字符串 / 布尔")
    void variousOperators() {
        Map<String, Object> c = ctx();
        assertTrue(evaluator.eval("amount BETWEEN 50000 AND 70000", c));
        assertFalse(evaluator.eval("amount BETWEEN 70000 AND 80000", c));
        assertTrue(evaluator.eval("level NOT_IN [3,4]", c));
        assertTrue(evaluator.eval("dept != '财务'", c));
        assertTrue(evaluator.eval("dept == '研发'", c));
        assertTrue(evaluator.eval("vip == true", c));
        assertFalse(evaluator.eval("vip == false", c));
    }

    @Test
    @DisplayName("== null 判定")
    void eqNull() {
        Map<String, Object> c = new HashMap<>();
        c.put("x", null);
        assertTrue(evaluator.eval("x == null", c));
    }

    // ---------- 白名单 ----------

    @Test
    @DisplayName("字段白名单：越界字段显式报错")
    void fieldWhitelist_reject() {
        Set<String> allowed = new HashSet<>();
        allowed.add("amount");
        BizException ex = assertThrows(BizException.class,
                () -> evaluator.eval("secret == 1", ctx(), allowed));
        assertTrue(ex.getMessage().contains("白名单"));
    }

    @Test
    @DisplayName("字段白名单：命中字段放行")
    void fieldWhitelist_pass() {
        Set<String> allowed = new HashSet<>();
        allowed.add("amount");
        allowed.add("level");
        assertTrue(evaluator.eval("amount >= 50000 AND level IN [1,2]", ctx(), allowed));
    }

    @Test
    @DisplayName("未命中字段（ctx 不存在）显式报错")
    void missingField_reject() {
        BizException ex = assertThrows(BizException.class, () -> evaluator.eval("nope == 1", ctx()));
        assertTrue(ex.getMessage().contains("不存在"));
    }

    @Test
    @DisplayName("白名单为空 ≠ 任意字段：字段不在 ctx 仍显式报错")
    void emptyWhitelist_fieldAbsent_reject() {
        BizException ex = assertThrows(BizException.class,
                () -> evaluator.eval("secret == 1", ctx(), Collections.emptySet()));
        assertTrue(ex.getMessage().contains("不存在"));
    }

    @Test
    @DisplayName("白名单为空：字段确实存在于 ctx 时正常求值")
    void emptyWhitelist_fieldPresent_ok() {
        assertTrue(evaluator.eval("amount >= 50000", ctx(), Collections.emptySet()));
    }

    @Test
    @DisplayName("白名单非空：字段在 ctx 但未声明为白名单 → 仍拒")
    void nonEmptyWhitelist_declaredOnly() {
        Set<String> allowed = new HashSet<>();
        allowed.add("amount");
        assertThrows(BizException.class, () -> evaluator.eval("dept == '研发'", ctx(), allowed));
    }

    // ---------- R5 注入拒绝 ----------

    @Test
    @DisplayName("注入：函数调用一律拒绝")
    void injection_functionCall() {
        assertThrows(BizException.class, () -> evaluator.eval("eval(1) == 1", ctx()));
        assertThrows(BizException.class, () -> evaluator.eval("T(java.lang.Runtime) == 1", ctx()));
    }

    @Test
    @DisplayName("注入：属性访问（点号）一律拒绝")
    void injection_propertyAccess() {
        assertThrows(BizException.class, () -> evaluator.eval("a.b == 1", ctx()));
        assertThrows(BizException.class, () -> evaluator.eval("class.forName == 1", ctx()));
    }

    @Test
    @DisplayName("注入：脚本/分号/美元符号一律拒绝")
    void injection_script() {
        assertThrows(BizException.class, () -> evaluator.eval("a == 1; drop table x", ctx()));
        assertThrows(BizException.class, () -> evaluator.eval("${x} == 1", ctx()));
    }

    @Test
    @DisplayName("非法算子（单等号/未闭合）拒绝")
    void badOperator() {
        assertThrows(BizException.class, () -> evaluator.eval("a = 1", ctx()));
        assertThrows(BizException.class, () -> evaluator.eval("a IN [1,2", ctx()));
    }

    // ---------- 类型归一 ----------

    @Test
    @DisplayName("类型不可归一：数值 vs 字符串 → 显式报错")
    void typeMismatch() {
        assertThrows(BizException.class, () -> evaluator.eval("amount == '60000'", ctx()));
        assertThrows(BizException.class, () -> evaluator.eval("amount > '1'", ctx()));
    }

    @Test
    @DisplayName("整数/小数可归一比较")
    void numericNormalize() {
        Map<String, Object> c = new HashMap<>();
        c.put("n", 5);
        assertTrue(evaluator.eval("n == 5.0", c));
        assertTrue(evaluator.eval("n > 4.9", c));
    }

    // ---------- 深度 ----------

    @Test
    @DisplayName("深度上限：超长 AND 链拒绝")
    void depthLimit() {
        StringBuilder sb = new StringBuilder("a == 1");
        for (int i = 0; i < 20; i++) {
            sb.append(" AND a == 1");
        }
        assertThrows(BizException.class, () -> evaluator.eval(sb.toString(), ctx()));
    }

    @Test
    @DisplayName("空表达式拒绝")
    void emptyExpr() {
        assertThrows(BizException.class, () -> evaluator.eval("  ", ctx()));
    }

    // ---------- validateExpression ----------

    @Test
    @DisplayName("validateExpression：合法通过 / 非法算子报错 / 白名单越界报错")
    void validateExpression() {
        evaluator.validateExpression("amount >= 50000 AND level IN [1,2]", null);

        assertThrows(BizException.class, () -> evaluator.validateExpression("amount ~ 1", null));

        Set<String> allowed = new HashSet<>();
        allowed.add("amount");
        assertThrows(BizException.class, () -> evaluator.validateExpression("level IN [1]", allowed));
    }
}
