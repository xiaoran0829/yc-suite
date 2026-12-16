package com.huisong.workflow.engine;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * 条件表达式求值器（受限语法 · 白名单 AST · R5）。
 *
 * 冻结签名（契约 §五.1）：
 * <pre>
 *   boolean eval(String expr, Map&lt;String,Object&gt; ctx);
 *   boolean eval(String expr, Map&lt;String,Object&gt; ctx, Set&lt;String&gt; allowedFields);
 *   void validateExpression(String expr, Set&lt;String&gt; allowedFields); // 仅解析+白名单/深度校验（新增，供预检）
 * </pre>
 *
 * 语法：{@code 字段 算子 值 [AND|OR ...]}，支持括号分组；AND 优先级高于 OR。
 * **只判单表达式**（多分支遍历 + default 选择由编排层做）。
 * **禁 eval / 脚本 / 函数调用 / 任意属性访问**；AST 深度上限 {@link #MAX_DEPTH}。
 *
 * 类型归一（契约 §六）：按字面量与 ctx 值类型归一；**不可归一到可比值 → 显式报错**（不静默 false）。
 *
 * @author feishu-dev
 * @since 2026-10-14
 */
public interface ConditionEvaluator {

    /** 算子白名单（冻结常量，M2 meta 端点单一来源）。 */
    Set<String> OPERATORS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
            "==", "!=", ">", ">=", "<", "<=", "IN", "NOT_IN", "BETWEEN")));

    /** AST 最大深度（冻结常量）。 */
    int MAX_DEPTH = 16;

    /**
     * 求值单条条件表达式（无静态字段白名单）。
     *
     * 注意：即便不传白名单，**被引用字段仍必须实际存在于 {@code ctx}**，否则显式报错——
     * 不存在从「静态白名单」降级为「任意字段」的情况（契约 §七·3 / Q1）。
     *
     * @param expr 表达式
     * @param ctx  字段值上下文
     * @return 布尔结果
     */
    boolean eval(String expr, Map<String, Object> ctx);

    /**
     * 求值单条条件表达式（显式字段白名单）。
     *
     * 双层约束：
     * <ol>
     *   <li>静态白名单：{@code allowedFields} 非空时，越界字段显式报错；</li>
     *   <li>运行期存在性：无论白名单是否为空，被引用字段必须在 {@code ctx} 中实际存在，否则显式报错。</li>
     * </ol>
     * 即：{@code allowedFields} 为 null/空**只意味着不做静态白名单限制**，
     * **不等于「任意字段放行」**——运行期仍以 {@code ctx} 为准逐字段校验（契约 §七·3 / Q1）。
     *
     * @param expr          表达式
     * @param ctx           字段值上下文
     * @param allowedFields 静态字段白名单；null/空＝不做静态限制（但字段仍须存在于 ctx）
     * @return 布尔结果
     */
    boolean eval(String expr, Map<String, Object> ctx, Set<String> allowedFields);

    /**
     * 仅解析并校验（不求值）：语法、算子白名单、深度、静态字段白名单。
     *
     * 说明：本方法无 {@code ctx}，**无法**做「字段存在性」校验；存在性由 {@code eval} 运行期强制。
     * 因此 {@code allowedFields} 为 null/空时，本方法只做语法/算子/深度校验。
     *
     * @param expr          表达式
     * @param allowedFields 静态字段白名单；null/空＝不做静态限制
     * @throws com.huisong.common.exception.BizException 语法/算子/深度/字段越界时
     */
    void validateExpression(String expr, Set<String> allowedFields);
}
