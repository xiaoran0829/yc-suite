package com.huisong.workflow.engine;

import com.huisong.common.exception.BizException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 条件表达式求值器实现：手写词法/语法分析 → AST → 短路求值。
 *
 * R5 硬约束（契约 §三）：只识别「字段 + 白名单算子 + 字面量」，
 * **禁 eval / 脚本 / 函数调用 / 任意属性访问**——非法字符（如 {@code . ( )} 之外的调用形态、
 * {@code =}、{@code ;}、{@code $} 等）在词法层即拒绝。AST 深度上限 {@link #MAX_DEPTH}。
 *
 * 类型归一（契约 §六）：数值之间按 {@link BigDecimal} 比较；字符串按字面比；布尔相等；
 * 跨类型（如数值 vs 字符串）**不可归一 → 显式报错**（不静默 false）。
 *
 * 字段约束为**双层**（契约 §七·3 / Q1）：
 * ① 静态白名单：{@code allowedFields} 非空时越界字段显式报错；
 * ② 运行期存在性：**无论白名单是否为空**，被引用字段必须在 {@code ctx} 中实际存在，否则显式报错。
 * 即 {@code allowedFields} 为 null/空**只表示不做静态白名单限制**，**不等于放行任意字段**。
 *
 * @author feishu-dev
 * @since 2026-10-14
 */
@Component
public class ConditionEvaluatorImpl implements ConditionEvaluator {

    @Override
    public boolean eval(String expr, Map<String, Object> ctx) {
        return eval(expr, ctx, null);
    }

    @Override
    public boolean eval(String expr, Map<String, Object> ctx, Set<String> allowedFields) {
        ExprAst ast = parse(expr, allowedFields);
        return evaluate(ast, ctx == null ? Collections.emptyMap() : ctx, allowedFields);
    }

    @Override
    public void validateExpression(String expr, Set<String> allowedFields) {
        parse(expr, allowedFields);
    }

    // ---------- 求值 ----------

    private boolean evaluate(ExprAst ast, Map<String, Object> ctx, Set<String> allowedFields) {
        if (ast instanceof ExprAstLogical) {
            ExprAstLogical logical = (ExprAstLogical) ast;
            boolean left = evaluate(logical.getLeft(), ctx, allowedFields);
            if ("AND".equals(logical.getOperator())) {
                return left && evaluate(logical.getRight(), ctx, allowedFields);
            }
            return left || evaluate(logical.getRight(), ctx, allowedFields);
        }

        ExprAstComparison cmp = (ExprAstComparison) ast;
        String field = cmp.getField();
        // 运行期存在性（双层约束之②）：白名单为空亦不放行任意字段。
        if (!ctx.containsKey(field)) {
            throw err("字段[" + field + "]在流程变量中不存在，拒绝求值（白名单为空亦不放行任意字段）");
        }
        Object cv = ctx.get(field);
        String op = cmp.getOperator();
        List<Object> vals = cmp.getValues();

        switch (op) {
            case "==":
                return eq(cv, vals.get(0), field);
            case "!=":
                return !eq(cv, vals.get(0), field);
            case ">":
                return ord(cv, vals.get(0), field) > 0;
            case ">=":
                return ord(cv, vals.get(0), field) >= 0;
            case "<":
                return ord(cv, vals.get(0), field) < 0;
            case "<=":
                return ord(cv, vals.get(0), field) <= 0;
            case "IN":
                for (Object v : vals) {
                    if (eq(cv, v, field)) {
                        return true;
                    }
                }
                return false;
            case "NOT_IN":
                for (Object v : vals) {
                    if (eq(cv, v, field)) {
                        return false;
                    }
                }
                return true;
            case "BETWEEN":
                return ord(cv, vals.get(0), field) >= 0 && ord(cv, vals.get(1), field) <= 0;
            default:
                throw err("不支持的算子：" + op);
        }
    }

    /** 相等判定（含类型归一；不可归一 → 显式报错）。 */
    private boolean eq(Object a, Object b, String field) {
        if (a == null) {
            return b == null;
        }
        if (b == null) {
            return false;
        }
        if (a instanceof Number && b instanceof Number) {
            return toBig((Number) a).compareTo(toBig((Number) b)) == 0;
        }
        if (a instanceof Boolean || b instanceof Boolean) {
            if (a instanceof Boolean && b instanceof Boolean) {
                return a.equals(b);
            }
            throw typeErr(field, a, b);
        }
        if (a instanceof CharSequence && b instanceof CharSequence) {
            return a.toString().equals(b.toString());
        }
        throw typeErr(field, a, b);
    }

    /** 大小比较；null 或不可归一 → 显式报错。 */
    private int ord(Object a, Object b, String field) {
        if (a == null || b == null) {
            throw err("字段[" + field + "]参与大小比较时不能为 null");
        }
        if (a instanceof Number && b instanceof Number) {
            return toBig((Number) a).compareTo(toBig((Number) b));
        }
        if (a instanceof CharSequence && b instanceof CharSequence) {
            return a.toString().compareTo(b.toString());
        }
        throw typeErr(field, a, b);
    }

    private BigDecimal toBig(Number n) {
        return n instanceof BigDecimal ? (BigDecimal) n : new BigDecimal(n.toString());
    }

    private BizException typeErr(String field, Object a, Object b) {
        return err("字段[" + field + "]的值类型不能与字面量比较（不可归一）："
                + typeName(a) + " vs " + typeName(b));
    }

    private String typeName(Object o) {
        return o == null ? "null" : o.getClass().getSimpleName();
    }

    // ---------- 解析 ----------

    private ExprAst parse(String expr, Set<String> allowedFields) {
        if (expr == null || expr.trim().isEmpty()) {
            throw err("条件表达式不能为空");
        }
        Cursor cursor = new Cursor(tokenize(expr));
        ExprAst ast = parseOr(cursor, allowedFields);
        if (cursor.peek().type != TokenType.EOF) {
            throw err("条件表达式存在无法解析的多余内容：'" + cursor.peek().text + "'");
        }
        if (ast.depth() > MAX_DEPTH) {
            throw err("条件表达式嵌套过深（>" + MAX_DEPTH + "）");
        }
        return ast;
    }

    private ExprAst parseOr(Cursor c, Set<String> allowed) {
        ExprAst left = parseAnd(c, allowed);
        while (c.peek().type == TokenType.OR) {
            c.next();
            left = new ExprAstLogical("OR", left, parseAnd(c, allowed));
        }
        return left;
    }

    private ExprAst parseAnd(Cursor c, Set<String> allowed) {
        ExprAst left = parsePrimary(c, allowed);
        while (c.peek().type == TokenType.AND) {
            c.next();
            left = new ExprAstLogical("AND", left, parsePrimary(c, allowed));
        }
        return left;
    }

    private ExprAst parsePrimary(Cursor c, Set<String> allowed) {
        if (c.peek().type == TokenType.LPAREN) {
            c.next();
            ExprAst inner = parseOr(c, allowed);
            expect(c, TokenType.RPAREN, "')'");
            return inner;
        }
        return parseComparison(c, allowed);
    }

    private ExprAstComparison parseComparison(Cursor c, Set<String> allowed) {
        Token fieldTok = c.next();
        if (fieldTok.type != TokenType.FIELD) {
            throw err("条件表达式语法错误：期望字段名，实际为 '" + fieldTok.text + "'");
        }
        String field = fieldTok.text;
        checkStaticWhitelist(field, allowed);

        Token opTok = c.next();
        if (opTok.type != TokenType.OP) {
            throw err("字段[" + field + "]之后缺少合法算子（白名单：" + OPERATORS + "）");
        }
        String operator = opTok.text;

        List<Object> values = new ArrayList<>();
        if ("BETWEEN".equals(operator)) {
            values.add(parseValue(c));
            expect(c, TokenType.AND, "AND");
            values.add(parseValue(c));
        } else if ("IN".equals(operator) || "NOT_IN".equals(operator)) {
            expect(c, TokenType.LBRACKET, "'['");
            if (c.peek().type != TokenType.RBRACKET) {
                values.add(parseValue(c));
                while (c.peek().type == TokenType.COMMA) {
                    c.next();
                    values.add(parseValue(c));
                }
            }
            expect(c, TokenType.RBRACKET, "']'");
        } else {
            values.add(parseValue(c));
        }
        return new ExprAstComparison(field, operator, values);
    }

    /**
     * 静态字段白名单校验（双层约束之①）：{@code allowed} 非空且越界 → 显式报错。
     * {@code allowed} 为 null/空＝不做静态限制；字段的存在性由 {@link #evaluate} 运行期强制，
     * **不放开为任意字段**。
     */
    private void checkStaticWhitelist(String field, Set<String> allowed) {
        if (allowed != null && !allowed.isEmpty() && !allowed.contains(field)) {
            throw err("表达式字段[" + field + "]不在白名单内");
        }
    }

    private Object parseValue(Cursor c) {
        Token t = c.next();
        if (t.type != TokenType.VALUE) {
            throw err("条件表达式语法错误：期望字面量值，实际为 '" + t.text + "'");
        }
        return t.value;
    }

    private void expect(Cursor c, TokenType type, String desc) {
        Token t = c.next();
        if (t.type != type) {
            throw err("条件表达式语法错误：期望 " + desc + "，实际为 '" + t.text + "'");
        }
    }

    private BizException err(String msg) {
        return new BizException(400, msg);
    }

    // ---------- 词法 ----------

    private List<Token> tokenize(String s) {
        List<Token> out = new ArrayList<>();
        int i = 0;
        int n = s.length();
        while (i < n) {
            char c = s.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
                continue;
            }
            switch (c) {
                case '(':
                    out.add(Token.of(TokenType.LPAREN, "("));
                    i++;
                    continue;
                case ')':
                    out.add(Token.of(TokenType.RPAREN, ")"));
                    i++;
                    continue;
                case '[':
                    out.add(Token.of(TokenType.LBRACKET, "["));
                    i++;
                    continue;
                case ']':
                    out.add(Token.of(TokenType.RBRACKET, "]"));
                    i++;
                    continue;
                case ',':
                    out.add(Token.of(TokenType.COMMA, ","));
                    i++;
                    continue;
                default:
                    break;
            }

            if (c == '\'' || c == '"') {
                StringBuilder sb = new StringBuilder();
                int j = i + 1;
                while (j < n && s.charAt(j) != c) {
                    sb.append(s.charAt(j));
                    j++;
                }
                if (j >= n) {
                    throw err("字符串字面量未闭合");
                }
                out.add(Token.value(sb.toString()));
                i = j + 1;
                continue;
            }

            if (c == '=' || c == '!' || c == '<' || c == '>') {
                if (i + 1 < n) {
                    String two = "" + c + s.charAt(i + 1);
                    if ("==".equals(two) || "!=".equals(two) || "<=".equals(two) || ">=".equals(two)) {
                        out.add(Token.of(TokenType.OP, two));
                        i += 2;
                        continue;
                    }
                }
                if (c == '<' || c == '>') {
                    out.add(Token.of(TokenType.OP, String.valueOf(c)));
                    i++;
                    continue;
                }
                throw err("非法算子：'" + c + "'");
            }

            if (Character.isDigit(c) || (c == '-' && i + 1 < n && Character.isDigit(s.charAt(i + 1)))) {
                int j = i;
                if (c == '-') {
                    j++;
                }
                while (j < n && (Character.isDigit(s.charAt(j)) || s.charAt(j) == '.')) {
                    j++;
                }
                out.add(Token.value(new BigDecimal(s.substring(i, j))));
                i = j;
                continue;
            }

            if (Character.isLetter(c) || c == '_') {
                int j = i;
                while (j < n && (Character.isLetterOrDigit(s.charAt(j)) || s.charAt(j) == '_')) {
                    j++;
                }
                String word = s.substring(i, j);
                i = j;
                switch (word) {
                    case "AND":
                        out.add(Token.of(TokenType.AND, word));
                        break;
                    case "OR":
                        out.add(Token.of(TokenType.OR, word));
                        break;
                    case "IN":
                        out.add(Token.of(TokenType.OP, word));
                        break;
                    case "NOT_IN":
                        out.add(Token.of(TokenType.OP, word));
                        break;
                    case "BETWEEN":
                        out.add(Token.of(TokenType.OP, word));
                        break;
                    case "true":
                    case "TRUE":
                        out.add(Token.value(Boolean.TRUE));
                        break;
                    case "false":
                    case "FALSE":
                        out.add(Token.value(Boolean.FALSE));
                        break;
                    case "null":
                    case "NULL":
                        out.add(Token.value(null));
                        break;
                    default:
                        out.add(Token.of(TokenType.FIELD, word));
                        break;
                }
                continue;
            }

            throw err("非法字符：'" + c + "'（禁用脚本 / 函数调用 / 属性访问）");
        }
        out.add(Token.of(TokenType.EOF, ""));
        return out;
    }

    // ---------- 词法/解析内部类型 ----------

    private enum TokenType {
        FIELD, OP, VALUE, AND, OR, LPAREN, RPAREN, LBRACKET, RBRACKET, COMMA, EOF
    }

    private static final class Token {
        private final TokenType type;
        private final String text;
        private final Object value;

        private Token(TokenType type, String text, Object value) {
            this.type = type;
            this.text = text;
            this.value = value;
        }

        /** 结构/关键字 token（无值）。 */
        private static Token of(TokenType type, String text) {
            return new Token(type, text, null);
        }

        /** 字面量值 token。 */
        private static Token value(Object value) {
            return new Token(TokenType.VALUE, String.valueOf(value), value);
        }
    }

    private static final class Cursor {
        private final List<Token> tokens;
        private int pos;

        private Cursor(List<Token> tokens) {
            this.tokens = tokens;
        }

        private Token peek() {
            return tokens.get(pos);
        }

        private Token next() {
            Token t = tokens.get(pos);
            if (t.type != TokenType.EOF) {
                pos++;
            }
            return t;
        }
    }
}
