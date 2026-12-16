package com.huisong.workflow.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.huisong.framework.handler.GlobalExceptionHandler;
import com.huisong.workflow.engine.ConditionEvaluatorImpl;
import com.huisong.workflow.engine.CounterSignConvergerImpl;
import com.huisong.workflow.engine.WfGraphCodec;
import com.huisong.workflow.entity.WfDef;
import com.huisong.workflow.entity.WfInstance;
import com.huisong.workflow.entity.WfTask;
import com.huisong.workflow.mapper.WfDefMapper;
import com.huisong.workflow.mapper.WfInstanceMapper;
import com.huisong.workflow.mapper.WfRecordMapper;
import com.huisong.workflow.mapper.WfTaskMapper;
import com.huisong.workflow.service.impl.WorkflowServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.util.Collection;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * U3 H-4 第 1/2/3 格 HTTP 取证：三格 404 的响应体/header 必须逐字节一致。
 *
 * <p>用真实 {@link WorkflowServiceImpl} + standalone MockMvc，跑完整
 * controller → service → GlobalExceptionHandler → JSON 链路；不启动安全链。</p>
 *
 * @author 老周
 * @since 2026-10-20
 */
class WfTaskH4HttpTest {

    private WfInstanceMapper instanceMapper;
    private WfTaskMapper taskMapper;
    private WfDefMapper defMapper;
    private WfRecordMapper recordMapper;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        instanceMapper = Mockito.mock(WfInstanceMapper.class);
        taskMapper = Mockito.mock(WfTaskMapper.class);
        defMapper = Mockito.mock(WfDefMapper.class);
        recordMapper = Mockito.mock(WfRecordMapper.class);
        ApplicationEventPublisher publisher = Mockito.mock(ApplicationEventPublisher.class);
        WorkflowServiceImpl service = new WorkflowServiceImpl(instanceMapper, taskMapper, defMapper,
                recordMapper, publisher, null, new ConditionEvaluatorImpl(),
                new CounterSignConvergerImpl(), new WfGraphCodec());
        ObjectMapper json = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mockMvc = MockMvcBuilders.standaloneSetup(new WfTaskController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(json))
                .build();
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("八格-1/2/3 HTTP：非干系人(存在+def存在)/(存在+def缺失)/(实例不存在) 响应逐字节一致")
    void rows1to3HttpAreByteIdentical() throws Exception {
        loginAs(9L);

        // 第 1 格：实例存在 + def 存在 + 非干系人
        when(taskMapper.selectById(51L)).thenReturn(task(51L, 350L, 8L));
        when(instanceMapper.selectById(350L)).thenReturn(instance(350L, 7L, 0, 7L));
        when(taskMapper.selectCount(any())).thenReturn(0L);
        when(defMapper.selectOne(any())).thenReturn(def());
        long s1 = System.nanoTime();
        MvcResult r1 = perform(51L);
        long d1 = (System.nanoTime() - s1) / 1_000_000;

        // 第 2 格：实例存在 + def 缺失 + 非干系人
        when(taskMapper.selectById(52L)).thenReturn(task(52L, 351L, 8L));
        when(instanceMapper.selectById(351L)).thenReturn(instance(351L, 7L, 0, null));
        when(defMapper.selectOne(any())).thenReturn(null);
        long s2 = System.nanoTime();
        MvcResult r2 = perform(52L);
        long d2 = (System.nanoTime() - s2) / 1_000_000;

        // 第 3 格：实例不存在 + 非干系人
        when(taskMapper.selectById(53L)).thenReturn(task(53L, 352L, 8L));
        when(instanceMapper.selectById(352L)).thenReturn(null);
        long s3 = System.nanoTime();
        MvcResult r3 = perform(53L);
        long d3 = (System.nanoTime() - s3) / 1_000_000;

        byte[] b1 = r1.getResponse().getContentAsByteArray();
        byte[] b2 = r2.getResponse().getContentAsByteArray();
        byte[] b3 = r3.getResponse().getContentAsByteArray();
        assertNotNull(b1);
        assertArrayEquals(b1, b2);
        assertArrayEquals(b2, b3);
        assertEquals(r1.getResponse().getContentType(), r2.getResponse().getContentType());
        assertEquals(r2.getResponse().getContentType(), r3.getResponse().getContentType());

        Collection<String> h1 = r1.getResponse().getHeaderNames();
        Collection<String> h2 = r2.getResponse().getHeaderNames();
        Collection<String> h3 = r3.getResponse().getHeaderNames();
        assertEquals(h1, h2);
        assertEquals(h2, h3);

        // 断言确实走 404 + 统一文案，而不是 403/500
        assertTrue(d1 < 1000, "row1 " + d1 + "ms");
        assertTrue(d2 < 1000, "row2 " + d2 + "ms");
        assertTrue(d3 < 1000, "row3 " + d3 + "ms");

        String body = new String(b1, StandardCharsets.UTF_8);
        assertTrue(body.contains("\"code\":404"), body);
        assertTrue(body.contains("流程实例不存在或无权查看"), body);
    }

    private MvcResult perform(Long taskId) throws Exception {
        return mockMvc.perform(post("/api/v1/wf/tasks/" + taskId + "/approve")
                        .header("X-Trace-Id", "trace-u3-http")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"opinion\":\"同意\"}"))
                .andReturn();
    }

    private void loginAs(Long uid) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(uid, null));
    }

    private WfTask task(Long id, Long instanceId, Long assigneeId) {
        WfTask task = new WfTask();
        task.setId(id);
        task.setInstanceId(instanceId);
        task.setNodeKey("n2");
        task.setNodeName("财务复核");
        task.setParentNodeKey("n1");
        task.setAssigneeId(assigneeId);
        task.setStatus(0);
        return task;
    }

    private WfInstance instance(Long id, Long startBy, Integer status, Long defId) {
        WfInstance instance = new WfInstance();
        instance.setId(id);
        instance.setDefId(defId);
        instance.setDefKey("k");
        instance.setDefVersion(1);
        instance.setBizType("oa_apply");
        instance.setBizId(9L);
        instance.setTitle("测试单");
        instance.setStartBy(startBy);
        instance.setStatus(status);
        return instance;
    }

    private WfDef def() {
        WfDef def = new WfDef();
        def.setId(7L);
        def.setDefKey("k");
        def.setVersion(1);
        def.setStatus(1);
        def.setGraphJson("{\"version\":2,\"nodes\":[{\"key\":\"start\",\"type\":\"start\",\"next\":\"n2\"},"
                + "{\"key\":\"n2\",\"type\":\"approve\",\"name\":\"财务复核\",\"assignee\":{\"type\":\"user\",\"value\":7}}]}");
        return def;
    }
}
