package com.huisong.workflow.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 比较表达式 AST 叶子：{@code 字段 算子 值}。
 *
 * 算子来自 {@link ConditionEvaluator#OPERATORS} 白名单：
 * {@code == != > >= < <= IN NOT_IN BETWEEN}。
 * {@code IN}/{@code NOT_IN} 多值；{@code BETWEEN} 两值（下界、上界）。
 *
 * @author feishu-dev
 * @since 2026-10-14
 */
public class ExprAstComparison extends ExprAst {

    private final String field;
    private final String operator;
    private final List<Object> values;

    public ExprAstComparison(String field, String operator, List<Object> values) {
        this.field = field;
        this.operator = operator;
        this.values = values == null ? Collections.emptyList() : Collections.unmodifiableList(new ArrayList<>(values));
    }

    @Override
    public int depth() {
        return 1;
    }

    public String getField() {
        return field;
    }

    public String getOperator() {
        return operator;
    }

    public List<Object> getValues() {
        return values;
    }
}
