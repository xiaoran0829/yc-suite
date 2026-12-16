package com.huisong.workflow.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 图节点模型（graph_json v2 的 {@code nodes[]}）。
 *
 * 与 P1 前端 {@code frontend/src/utils/wfGraph.ts} 的 {@code WfNode} 对齐：
 * {@code {key,type,name,assignee,next}}，另扩展 {@code countersign} / {@code condition}
 * 两个条件字段（仅对应 type 上才有值）。字段名一经冻结不得改（引擎/前端/编排三方共用）。
 *
 * @author feishu-dev
 * @since 2026-10-14
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class GraphNode implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 节点类型白名单（冻结常量，M2 meta 端点单一来源）。 */
    public static final Set<String> NODE_TYPES = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
            "start", "approve", "countersign", "condition", "cc", "end")));

    /**
     * 处理人类型白名单（冻结常量，M2 meta 端点单一来源）。
     * M1 仅强校验 {@code user}/{@code role}；org 类（{@code dept_leader}/{@code dept}/{@code superior}/{@code form}）
     * 的 value 允许为空，交 M3 的 AssigneeResolver。
     */
    public static final Set<String> ASSIGNEE_TYPES = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
            "user", "role", "dept_leader", "dept", "superior", "form")));

    /** 起始锚点 key（固定）。 */
    public static final String START_KEY = "start";
    /** 结束锚点 key（固定）。 */
    public static final String END_KEY = "end";

    /** 稳定唯一 key（引擎按 key 定位，修 W7）。 */
    private String key;

    /** 节点类型，见 {@link #NODE_TYPES}。 */
    private String type;

    /** 展示名。 */
    private String name;

    /** 处理人，可为 null（start/end/condition 无处理人）。 */
    private Assignee assignee;

    /** 线性后继节点 key；condition 节点置 null（走 branches）。 */
    private String next;

    /** 会签配置，仅 type=countersign。 */
    private CounterSign countersign;

    /** 条件分支配置，仅 type=condition。 */
    private Condition condition;

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Assignee getAssignee() {
        return assignee;
    }

    public void setAssignee(Assignee assignee) {
        this.assignee = assignee;
    }

    public String getNext() {
        return next;
    }

    public void setNext(String next) {
        this.next = next;
    }

    public CounterSign getCountersign() {
        return countersign;
    }

    public void setCountersign(CounterSign countersign) {
        this.countersign = countersign;
    }

    public Condition getCondition() {
        return condition;
    }

    public void setCondition(Condition condition) {
        this.condition = condition;
    }

    /** 处理人：{type,value}。 */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Assignee implements Serializable {

        private static final long serialVersionUID = 1L;

        private String type;
        private Long value;

        public String getType() {
            return type;
        }

        public void setType(String type) {
            this.type = type;
        }

        public Long getValue() {
            return value;
        }

        public void setValue(Long value) {
            this.value = value;
        }
    }

    /** 会签配置：{mode ∈ all|any|ratio, ratio ∈ (0,1]}。 */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CounterSign implements Serializable {

        private static final long serialVersionUID = 1L;

        private String mode;
        private BigDecimal ratio;

        public String getMode() {
            return mode;
        }

        public void setMode(String mode) {
            this.mode = mode;
        }

        public BigDecimal getRatio() {
            return ratio;
        }

        public void setRatio(BigDecimal ratio) {
            this.ratio = ratio;
        }
    }

    /** 条件配置：{branches:[{expr,target}], default}；default 为节点 key。 */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Condition implements Serializable {

        private static final long serialVersionUID = 1L;

        private List<Branch> branches;

        /** JSON key 为 {@code default}（Java 关键字，故映射到 defaultTarget）。 */
        @JsonProperty("default")
        private String defaultTarget;

        public List<Branch> getBranches() {
            return branches;
        }

        public void setBranches(List<Branch> branches) {
            this.branches = branches;
        }

        public String getDefaultTarget() {
            return defaultTarget;
        }

        @JsonProperty("default")
        public void setDefaultTarget(String defaultTarget) {
            this.defaultTarget = defaultTarget;
        }
    }

    /** 条件分支：{expr, target}。 */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Branch implements Serializable {

        private static final long serialVersionUID = 1L;

        private String expr;
        private String target;

        public String getExpr() {
            return expr;
        }

        public void setExpr(String expr) {
            this.expr = expr;
        }

        public String getTarget() {
            return target;
        }

        public void setTarget(String target) {
            this.target = target;
        }
    }
}
