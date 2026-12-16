package com.huisong.workflow.engine;

import com.huisong.common.exception.BizException;
import com.huisong.workflow.dto.GraphModel;
import com.huisong.workflow.dto.GraphNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * graph_json v2 编解码 + v1 兼容读单测。
 *
 * @author feishu-dev
 * @since 2026-10-14
 */
class WfGraphCodecTest {

    private final WfGraphCodec codec = new WfGraphCodec();

    private static final String V2 = "{"
            + "\"version\":2,\"vars\":[{\"name\":\"amount\",\"type\":\"number\"}],"
            + "\"nodes\":["
            + "{\"key\":\"start\",\"type\":\"start\",\"name\":\"开始\",\"assignee\":null,\"next\":\"a1\"},"
            + "{\"key\":\"a1\",\"type\":\"approve\",\"name\":\"部门审批\",\"assignee\":{\"type\":\"user\",\"value\":12},\"next\":\"end\"},"
            + "{\"key\":\"end\",\"type\":\"end\",\"name\":\"结束\",\"assignee\":null,\"next\":null}"
            + "],"
            + "\"edges\":[{\"from\":\"start\",\"to\":\"a1\"},{\"from\":\"a1\",\"to\":\"end\"}]"
            + "}";

    private static final String V1 = "["
            + "{\"nodeName\":\"A\",\"assigneeType\":\"user\",\"assigneeValue\":12},"
            + "{\"nodeName\":\"B\",\"assigneeType\":\"dept_leader\",\"assigneeValue\":null}]";

    @Test
    @DisplayName("parse：v2 优先，字段/edges 解析正确")
    void parseV2() {
        GraphModel m = codec.parse(V2, V1);
        assertEquals(2, m.getVersion());
        assertEquals(3, m.getNodes().size());
        assertEquals(2, m.getEdges().size());
        assertEquals("start", m.getEdges().get(0).getFrom());
        assertEquals("a1", m.getEdges().get(0).getTo());
        assertEquals(1, m.getVars().size());
        GraphNode a1 = m.getNodes().get(1);
        assertEquals("user", a1.getAssignee().getType());
        assertEquals(12L, a1.getAssignee().getValue());
    }

    @Test
    @DisplayName("parse：graphJson 为空 → 回退 v1，补 start/end 锚点 + 稳定 key + 线性边")
    void parseFallbackV1() {
        GraphModel m = codec.parse(null, V1);
        assertEquals(2, m.getVersion());
        // start + 2 审批 + end
        assertEquals(4, m.getNodes().size());
        assertEquals("start", m.getNodes().get(0).getKey());
        assertEquals("n1", m.getNodes().get(1).getKey());
        assertEquals("A", m.getNodes().get(1).getName());
        assertEquals("n2", m.getNodes().get(2).getKey());
        assertEquals("end", m.getNodes().get(3).getKey());
        // 3 条线性边
        assertEquals(3, m.getEdges().size());
        assertEquals("end", m.getNodes().get(2).getNext());
        assertEquals("n2", m.getNodes().get(1).getNext());
        assertNull(m.getNodes().get(3).getNext());
    }

    @Test
    @DisplayName("parse：graphJson 损坏 → 回退 v1")
    void parseBrokenGraphFallbackV1() {
        GraphModel m = codec.parse("{不是合法json", V1);
        assertEquals(4, m.getNodes().size());
    }

    @Test
    @DisplayName("parse：graphJson 无节点 → 回退 v1")
    void parseEmptyNodesFallbackV1() {
        GraphModel m = codec.parse("{\"version\":2,\"nodes\":[],\"edges\":[]}", V1);
        assertEquals(4, m.getNodes().size());
    }

    @Test
    @DisplayName("fromV1：空数组 → start->end 单边")
    void fromV1Empty() {
        GraphModel m = codec.fromV1("[]");
        assertEquals(2, m.getNodes().size());
        assertEquals(1, m.getEdges().size());
        assertEquals("start", m.getEdges().get(0).getFrom());
        assertEquals("end", m.getEdges().get(0).getTo());
        assertEquals("end", m.getNodes().get(0).getNext());
    }

    @Test
    @DisplayName("两者皆空/非法 → 显式报错")
    void bothBlankReject() {
        assertThrows(BizException.class, () -> codec.parse(null, null));
        assertThrows(BizException.class, () -> codec.parse("", "  "));
        assertThrows(BizException.class, () -> codec.fromV1(null));
        assertThrows(BizException.class, () -> codec.fromV1("{不是数组"));
    }

    @Test
    @DisplayName("fromV1：assigneeValue 原样保留")
    void fromV1AssigneeValue() {
        GraphModel m = codec.fromV1(V1);
        assertNotNull(m.getNodes().get(1).getAssignee());
        assertEquals(12L, m.getNodes().get(1).getAssignee().getValue());
        assertTrue(m.getNodes().get(2).getAssignee().getValue() == null);
    }
}
