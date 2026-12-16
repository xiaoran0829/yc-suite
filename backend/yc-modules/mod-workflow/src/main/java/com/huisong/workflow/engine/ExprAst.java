package com.huisong.workflow.engine;

/**
 * 条件表达式 AST 节点（受限语法）。
 *
 * 仅两种节点：比较（{@link ExprAstComparison}）与逻辑连接（{@link ExprAstLogical}）。
 * 契约 R5：**禁 eval/脚本/函数调用/任意属性访问**——语法层就只产出这两种节点。
 *
 * @author feishu-dev
 * @since 2026-10-14
 */
public abstract class ExprAst {

    /**
     * AST 深度（叶子=1，每层逻辑/括号 +1），供运行时限深（{@link ConditionEvaluator#MAX_DEPTH}）。
     *
     * @return 深度
     */
    public abstract int depth();
}
