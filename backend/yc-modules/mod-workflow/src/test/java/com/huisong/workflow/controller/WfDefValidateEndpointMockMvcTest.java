package com.huisong.workflow.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.huisong.framework.handler.GlobalExceptionHandler;
import com.huisong.workflow.mapper.WfDefMapper;
import com.huisong.workflow.mapper.WfInstanceMapper;
import com.huisong.workflow.service.impl.WfDefServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * B03 / B04 / C08 后端证据：**绕过前端**直发流程定义的校验接口与保存接口。
 *
 * <p><b>MockMvc 代执行 · 非端到端。</b>不起 Spring 容器、不连数据库：
 * 装配真实 {@link WfDefServiceImpl}（validator 走真实代码，不用 mock），
 * {@link WfDefMapper} / {@link WfInstanceMapper} 传 Mockito mock 并断言零调用，
 * 以证明「校验失败时不写库」。
 *
 * <p>为什么能不用库：{@code WfDefServiceImpl#validate} 在 {@code override.nodeJson} 非空时
 * 直接走内存校验，不查 def 表；{@code create} 在 {@code throwIfInvalid} 之前不碰库。
 *
 * <p>覆盖：
 * <ul>
 *   <li>B03 — 前端不拦截、直发环形图 → {@code valid=false}，errors 含「流程图存在环」，零写库</li>
 *   <li>B04 — 双保险：同一非法图走**保存**接口同样被拒（400），且零写库，证明前端不是唯一防线</li>
 *   <li>C08 — end 配 next → {@code valid=false}，errors 含「不应有 next」；对照组合法线性图 → {@code valid=true}</li>
 * </ul>
 *
 * <p>局限：不验 Flyway、事务回滚、DB 唯一索引（这些需要真实库，见证据文档）。不改
 * {@code WfDefValidator} 语义，只加测试。
 *
 * @author feishu-dev
 * @since 2026-10-19
 */
class WfDefValidateEndpointMockMvcTest {

    private static final String DEF_KEY = "oa_apply";

    private static final String DEF_NAME = "OA 申请";

    /** 合法 v1 节点数组（B03/C08 用 nodeJson 触发「不查库」分支）。 */
    private static final String NODE_JSON =
            "[{\"nodeName\":\"部门负责人审批\",\"assigneeType\":\"dept_leader\"}]";

    /** 环形图：start→a1→a2→a1（a1 处在环上）；end 存在但不可达。 */
    private static final String CYCLE_GRAPH = """
            {
              "version": 2,
              "nodes": [
                {"key":"start","type":"start","name":"开始","next":"a1"},
                {"key":"a1","type":"approve","name":"审批A","assignee":{"type":"user","value":12},"next":"a2"},
                {"key":"a2","type":"approve","name":"审批B","assignee":{"type":"user","value":13},"next":"a1"},
                {"key":"end","type":"end","name":"结束"}
              ],
              "edges": [
                {"from":"start","to":"a1"},
                {"from":"a1","to":"a2"},
                {"from":"a2","to":"a1"}
              ]
            }
            """;

    /** end 配 next 的图（next 指向不存在的节点，避免与环校验混在一起）。 */
    private static final String END_WITH_NEXT_GRAPH = """
            {
              "version": 2,
              "nodes": [
                {"key":"start","type":"start","name":"开始","next":"a1"},
                {"key":"a1","type":"approve","name":"审批","assignee":{"type":"user","value":12},"next":"end"},
                {"key":"end","type":"end","name":"结束","next":"ghost"}
              ],
              "edges": [
                {"from":"start","to":"a1"},
                {"from":"a1","to":"end"}
              ]
            }
            """;

    /** 合法线性图：start→a1→end（对照组，防「一律拒绝」假绿）。 */
    private static final String LINEAR_GRAPH = """
            {
              "version": 2,
              "nodes": [
                {"key":"start","type":"start","name":"开始","next":"a1"},
                {"key":"a1","type":"approve","name":"审批","assignee":{"type":"user","value":12},"next":"end"},
                {"key":"end","type":"end","name":"结束"}
              ],
              "edges": [
                {"from":"start","to":"a1"},
                {"from":"a1","to":"end"}
              ]
            }
            """;

    private ObjectMapper json;
    private WfDefMapper defMapper;
    private WfInstanceMapper instanceMapper;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        json = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        defMapper = Mockito.mock(WfDefMapper.class);
        instanceMapper = Mockito.mock(WfInstanceMapper.class);
        // 真实 service（真实 validator），mapper 全 mock：不连库
        WfDefServiceImpl service = new WfDefServiceImpl(defMapper, instanceMapper);
        mockMvc = MockMvcBuilders.standaloneSetup(new WfDefController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(json))
                .build();
    }

    @Test
    @DisplayName("B03 直发环形图：valid=false + errors 含「流程图存在环」，且零写库（MockMvc 代执行 · 非端到端）")
    void b03_cycleGraphRejectedDirectly() throws Exception {
        JsonNode resp = postJson("/api/v1/wf/defs/" + DEF_KEY + "/validate",
                validateBody(NODE_JSON, CYCLE_GRAPH));

        assertEquals(200, resp.path("code").asInt(), "HTTP 层应 200（业务码在 body），实际：" + resp);
        assertFalse(resp.path("data").path("valid").asBoolean(true), "期望 valid=false，实际：" + resp);
        assertErrorsContain(resp, "流程图存在环");
        // 环上节点：从 start 起深度遍历，第一个进环的节点被报出
        assertErrorsContain(resp, "处在环上");

        // 关键：校验路径完全不碰库
        verifyNoInteractions(defMapper, instanceMapper);
    }

    @Test
    @DisplayName("B04 双保险：同一非法图走保存接口也被拒（400），且零写库（MockMvc 代执行 · 非端到端）")
    void b04_createPathAlsoRejectsIllegalGraph() throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("defKey", DEF_KEY);
        body.put("defName", DEF_NAME);
        body.put("nodeJson", NODE_JSON);
        body.put("graphJson", CYCLE_GRAPH);

        JsonNode resp = postJson("/api/v1/wf/defs", json.writeValueAsString(body));

        // 业务异常走 GlobalExceptionHandler：HTTP 200，业务码在 body.code
        assertEquals(400, resp.path("code").asInt(), "保存接口应返回业务码 400，实际：" + resp);
        assertTrue(resp.path("msg").asText().contains("流程图存在环"),
                "期望拒绝原因含「流程图存在环」，实际：" + resp.path("msg").asText());

        // create() 先校验后 existsKey/insert，校验失败时对 mapper 零调用 → 无写库
        verifyNoInteractions(defMapper, instanceMapper);

        // 同一份非法图，预检接口（设计器提交前调的那条）与保存接口结论一致：
        // 即使前端拦不住/被绕过，后端两条路径都是同一套 validator 口径 → 前端不是唯一防线
        JsonNode precheck = postJson("/api/v1/wf/defs/" + DEF_KEY + "/validate",
                validateBody(NODE_JSON, CYCLE_GRAPH));
        assertFalse(precheck.path("data").path("valid").asBoolean(true), "期望 valid=false，实际：" + precheck);
        assertErrorsContain(precheck, "流程图存在环");

        verifyNoInteractions(defMapper, instanceMapper);
    }

    @Test
    @DisplayName("C08 end 配 next：valid=false + errors 含「不应有 next」（MockMvc 代执行 · 非端到端）")
    void c08_endWithNextRejected() throws Exception {
        JsonNode resp = postJson("/api/v1/wf/defs/" + DEF_KEY + "/validate",
                validateBody(NODE_JSON, END_WITH_NEXT_GRAPH));

        assertEquals(200, resp.path("code").asInt(), "实际：" + resp);
        assertFalse(resp.path("data").path("valid").asBoolean(true), "期望 valid=false，实际：" + resp);
        assertErrorsContain(resp, "end 节点[end]不应有 next");
        assertErrorsContain(resp, "不应有 next");

        verifyNoInteractions(defMapper, instanceMapper);
    }

    @Test
    @DisplayName("C08 对照组：合法线性图 valid=true、errors 为空（防「一律拒绝」假绿）")
    void c08_legalLinearGraphPasses() throws Exception {
        JsonNode resp = postJson("/api/v1/wf/defs/" + DEF_KEY + "/validate",
                validateBody(NODE_JSON, LINEAR_GRAPH));

        assertEquals(200, resp.path("code").asInt(), "实际：" + resp);
        assertTrue(resp.path("data").path("valid").asBoolean(false), "期望 valid=true，实际：" + resp);
        assertTrue(resp.path("data").path("errors").isArray(), "errors 应为数组，实际：" + resp);
        assertEquals(0, resp.path("data").path("errors").size(),
                "期望 errors=[]，实际：" + resp.path("data").path("errors"));

        verifyNoInteractions(defMapper, instanceMapper);
    }

    // ---------- 工具 ----------

    private String validateBody(String nodeJson, String graphJson) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("defName", DEF_NAME);
        body.put("nodeJson", nodeJson);
        body.put("graphJson", graphJson);
        return json.writeValueAsString(body);
    }

    private JsonNode postJson(String path, String body) throws Exception {
        String content = mockMvc.perform(post(path)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return json.readTree(content);
    }

    private static void assertErrorsContain(JsonNode resp, String keyword) {
        JsonNode errors = resp.path("data").path("errors");
        assertTrue(errors.isArray() && !errors.isEmpty(),
                "期望 errors 非空，实际响应：" + resp);
        List<String> list = new ArrayList<>();
        errors.forEach(n -> list.add(n.asText()));
        assertTrue(list.stream().anyMatch(e -> e.contains(keyword)),
                "期望 errors 含「" + keyword + "」，实际：" + list);
    }
}
