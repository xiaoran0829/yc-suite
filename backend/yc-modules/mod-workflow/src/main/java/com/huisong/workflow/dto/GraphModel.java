package com.huisong.workflow.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.io.Serializable;
import java.util.List;

/**
 * 图模型（graph_json v2 整体：{@code {version,vars,nodes,edges}}）。
 *
 * 与 P1 前端 {@code frontend/src/utils/wfGraph.ts} 的 {@code WfGraphV2} 对齐：
 * {@code edges} 内层 key 为 {@code {from,to}}（**不是** source/target）。
 *
 * @author feishu-dev
 * @since 2026-10-14
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class GraphModel implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 恒为 2。 */
    private Integer version;

    /** 流程变量声明（M1 预留，可空）。 */
    private List<GraphVar> vars;

    private List<GraphNode> nodes;

    private List<GraphEdge> edges;

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }

    public List<GraphVar> getVars() {
        return vars;
    }

    public void setVars(List<GraphVar> vars) {
        this.vars = vars;
    }

    public List<GraphNode> getNodes() {
        return nodes;
    }

    public void setNodes(List<GraphNode> nodes) {
        this.nodes = nodes;
    }

    public List<GraphEdge> getEdges() {
        return edges;
    }

    public void setEdges(List<GraphEdge> edges) {
        this.edges = edges;
    }

    /**
     * 按 key 取节点；未命中返回 {@code null}（不抛异常，交给编排层决定提示）。
     * tmp-wf-be 的 advance 依赖此便捷方法。
     */
    public GraphNode node(String key) {
        if (key == null || nodes == null) {
            return null;
        }
        for (GraphNode n : nodes) {
            if (key.equals(n.getKey())) {
                return n;
            }
        }
        return null;
    }

    /** 起始节点（key == {@link GraphNode#START_KEY}）；未命中返回 {@code null}。 */
    public GraphNode startNode() {
        return node(GraphNode.START_KEY);
    }

    /** 流程变量声明：{name, type}。 */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class GraphVar implements Serializable {

        private static final long serialVersionUID = 1L;

        private String name;
        private String type;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getType() {
            return type;
        }

        public void setType(String type) {
            this.type = type;
        }
    }

    /** 连线：{from,to}（对齐 P1 wfGraph.ts，勿用 source/target）。 */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class GraphEdge implements Serializable {

        private static final long serialVersionUID = 1L;

        private String from;
        private String to;

        public String getFrom() {
            return from;
        }

        public void setFrom(String from) {
            this.from = from;
        }

        public String getTo() {
            return to;
        }

        public void setTo(String to) {
            this.to = to;
        }
    }
}
