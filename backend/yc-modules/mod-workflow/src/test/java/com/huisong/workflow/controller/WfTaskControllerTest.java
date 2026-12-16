package com.huisong.workflow.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.huisong.common.exception.BizException;
import com.huisong.framework.handler.GlobalExceptionHandler;
import com.huisong.workflow.service.WorkflowService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * U3 return 接口层测试（standalone MockMvc）。
 *
 * <p>只验证路由/参数绑定/业务 code 透传；404/403/409 的语义由
 * {@code WorkflowU3ReturnVisibilityTest} 服务层用例锁定。本类不启动 Spring 安全链，
 * {@code @PreAuthorize} 不在 standalone 中执行。</p>
 *
 * @author 老周
 * @since 2026-10-20
 */
class WfTaskControllerTest {

    private WorkflowService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = Mockito.mock(WorkflowService.class);
        ObjectMapper json = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mockMvc = MockMvcBuilders.standaloneSetup(new WfTaskController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(json))
                .build();
    }

    @Test
    @DisplayName("POST /tasks/{id}/return：正常透传 opinion")
    void return_ok() throws Exception {
        mockMvc.perform(post("/api/v1/wf/tasks/5/return")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"opinion\":\"材料不全\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(service).returnTask(5L, "材料不全");
    }

    @Test
    @DisplayName("POST /tasks/{id}/return：404 可见性文案透传")
    void return_404() throws Exception {
        doThrow(new BizException(404, "流程实例不存在或无权查看"))
                .when(service).returnTask(5L, "退回");

        mockMvc.perform(post("/api/v1/wf/tasks/5/return")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"opinion\":\"退回\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(404))
                .andExpect(jsonPath("$.msg").value("流程实例不存在或无权查看"));
    }

    @Test
    @DisplayName("POST /tasks/{id}/return：403 非处理人透传")
    void return_403() throws Exception {
        doThrow(new BizException(403, "无权处理该待办（非当前处理人）"))
                .when(service).returnTask(5L, null);

        mockMvc.perform(post("/api/v1/wf/tasks/5/return")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    @DisplayName("POST /tasks/{id}/return：409 DEF_MISSING 透传")
    void return_409() throws Exception {
        doThrow(new BizException(409, "流程定义缺失（历史单据），仅可查看"))
                .when(service).returnTask(5L, "退回");

        mockMvc.perform(post("/api/v1/wf/tasks/5/return")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"opinion\":\"退回\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(409));
    }
}
