package com.huisong.workflow.engine;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.huisong.common.exception.BizException;
import com.huisong.workflow.dto.FlowNode;
import com.huisong.workflow.dto.GraphModel;
import com.huisong.workflow.dto.GraphNode;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * graph_json v2 编解码（含 v1 {@code node_json} 兼容读）。
 *
 * 冻结签名（契约 §五.3）：
 * <pre>
 *   GraphModel parse(String graphJson, String nodeJson); // v2 优先；空/坏→v1 转换
 *   GraphModel fromV1(String nodeJson);
 * </pre>
 *
 * 解析口径（契约 §三 / §四）：
 * 1) graphJson 非空且为合法 v2（version 缺省或 2，且 nodes 非空）→ 直接返回；
 * 2) graphJson 空 / 非法 / 无节点 → 回退 v1 nodeJson 转换；
 * 3) 两者皆空或 v1 也非法 → **显式报错**（不静默兜底）。
 *
 * 无状态纯组件，可被编排层 Spring 注入，也可直接 new 用于单测。
 *
 * @author feishu-dev
 * @since 2026-10-14
 */
@Component
public class WfGraphCodec {

    private static final ObjectMapper JSON = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    /**
     * 解析流程定义内容为图模型。
     *
     * @param graphJson v2 图 JSON（可空）
     * @param nodeJson  v1 线性节点 JSON（可空，作兜底）
     * @return 图模型（恒为非空；含 start/end 锚点）
     */
    public GraphModel parse(String graphJson, String nodeJson) {
        GraphModel v2 = tryParseV2(graphJson);
        if (v2 != null) {
            return v2;
        }
        // 回退 v1：graphJson 空/坏时用 nodeJson 转换
        if (StringUtils.hasText(nodeJson)) {
            return fromV1(nodeJson);
        }
        throw new BizException(400, "流程图(graph_json)与节点配置(node_json)均为空或非法，无法解析流程定义");
    }

    /**
     * v1 {@code node_json} → v2 图模型：补 start/end 锚点、生成稳定 key、线性连线。
     *
     * v1 节点 {@code [{nodeName,assigneeType,assigneeValue}]} 只存审批节点，顺序即顺序，
     * 故补 {@code start} 锚点打头、{@code end} 锚点收尾，审批节点 key 按序生成 {@code n1,n2,...}。
     *
     * @param nodeJson v1 节点数组 JSON
     * @return 图模型
     */
    public GraphModel fromV1(String nodeJson) {
        if (!StringUtils.hasText(nodeJson)) {
            throw new BizException(400, "节点配置(node_json)为空，无法转换为流程图");
        }
        List<FlowNode> v1;
        try {
            v1 = JSON.readValue(nodeJson, new TypeReference<List<FlowNode>>() {
            });
        } catch (Exception e) {
            throw new BizException(400, "节点配置(node_json)不是合法 JSON 数组：" + e.getMessage());
        }
        if (v1 == null) {
            v1 = Collections.emptyList();
        }

        List<GraphNode> nodes = new ArrayList<>();
        List<GraphModel.GraphEdge> edges = new ArrayList<>();

        // 审批节点 key：n1..nk（稳定、按序）
        List<String> approveKeys = new ArrayList<>();
        for (int i = 0; i < v1.size(); i++) {
            approveKeys.add("n" + (i + 1));
        }

        GraphNode start = new GraphNode();
        start.setKey(GraphNode.START_KEY);
        start.setType("start");
        start.setName("开始");
        start.setNext(approveKeys.isEmpty() ? GraphNode.END_KEY : approveKeys.get(0));
        nodes.add(start);

        for (int i = 0; i < v1.size(); i++) {
            FlowNode src = v1.get(i);
            GraphNode node = new GraphNode();
            node.setKey(approveKeys.get(i));
            node.setType("approve");
            node.setName(src != null && StringUtils.hasText(src.getNodeName())
                    ? src.getNodeName() : ("节点" + (i + 1)));
            if (src != null && StringUtils.hasText(src.getAssigneeType())) {
                GraphNode.Assignee assignee = new GraphNode.Assignee();
                assignee.setType(src.getAssigneeType());
                assignee.setValue(src.getAssigneeValue());
                node.setAssignee(assignee);
            }
            node.setNext(i + 1 < approveKeys.size() ? approveKeys.get(i + 1) : GraphNode.END_KEY);
            nodes.add(node);
            edges.add(edge(i == 0 ? GraphNode.START_KEY : approveKeys.get(i - 1), approveKeys.get(i)));
        }

        GraphNode end = new GraphNode();
        end.setKey(GraphNode.END_KEY);
        end.setType("end");
        end.setName("结束");
        end.setNext(null);
        nodes.add(end);

        if (approveKeys.isEmpty()) {
            edges.add(edge(GraphNode.START_KEY, GraphNode.END_KEY));
        } else {
            edges.add(edge(approveKeys.get(approveKeys.size() - 1), GraphNode.END_KEY));
        }

        GraphModel model = new GraphModel();
        model.setVersion(2);
        model.setVars(new ArrayList<>());
        model.setNodes(nodes);
        model.setEdges(edges);
        return model;
    }

    /** 尝试按 v2 解析：空/非法/无节点返回 null（交由 v1 兜底）。 */
    private GraphModel tryParseV2(String graphJson) {
        if (!StringUtils.hasText(graphJson)) {
            return null;
        }
        try {
            GraphModel model = JSON.readValue(graphJson, GraphModel.class);
            if (model == null) {
                return null;
            }
            if (model.getVersion() != null && model.getVersion() != 2) {
                // 版本不是 2：非 v2 结构，交 v1 兜底
                return null;
            }
            if (model.getNodes() == null || model.getNodes().isEmpty()) {
                return null;
            }
            if (model.getVars() == null) {
                model.setVars(new ArrayList<>());
            }
            return model;
        } catch (Exception e) {
            return null;
        }
    }

    private GraphModel.GraphEdge edge(String from, String to) {
        GraphModel.GraphEdge e = new GraphModel.GraphEdge();
        e.setFrom(from);
        e.setTo(to);
        return e;
    }
}
