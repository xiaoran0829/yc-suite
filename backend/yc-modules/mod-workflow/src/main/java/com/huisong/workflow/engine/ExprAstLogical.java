package com.huisong.workflow.engine;

/**
 * 逻辑连接 AST 内部节点：{@code 左 AND/OR 右}。
 *
 * AND 优先级高于 OR；求值短路（AND 左假即假、OR 左真即真）。
 *
 * @author feishu-dev
 * @since 2026-10-14
 */
public class ExprAstLogical extends ExprAst {

    private final String operator;
    private final ExprAst left;
    private final ExprAst right;

    public ExprAstLogical(String operator, ExprAst left, ExprAst right) {
        this.operator = operator;
        this.left = left;
        this.right = right;
    }

    @Override
    public int depth() {
        return 1 + Math.max(left.depth(), right.depth());
    }

    public String getOperator() {
        return operator;
    }

    public ExprAst getLeft() {
        return left;
    }

    public ExprAst getRight() {
        return right;
    }
}
