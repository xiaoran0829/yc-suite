package com.huisong.workflow.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.framework.handler.GlobalExceptionHandler;
import com.huisong.workflow.dto.WfDefQuery;
import com.huisong.workflow.dto.WfDefSaveCmd;
import com.huisong.workflow.dto.WfDefValidateResult;
import com.huisong.workflow.entity.WfDef;
import com.huisong.workflow.service.WfDefService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * WfDefController 接口层测试（standalone MockMvc）。
 *
 * 7 个接口各覆盖「正常 1 + 异常 1」；只验证路由/参数绑定/返回体包装，
 * 业务语义由 {@code WfDefServiceImplTest} 覆盖。
 * 挂上全局异常处理器，保证业务异常以 code 透传（HTTP 200，前端约定）。
 *
 * @author 老周
 * @since 2026-10-14
 */
class WfDefControllerTest {

    private WfDefService service;
    private MockMvc mockMvc;
    private ObjectMapper json;

    @BeforeEach
    void setUp() {
        service = Mockito.mock(WfDefService.class);
        json = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mockMvc = MockMvcBuilders.standaloneSetup(new WfDefController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(json))
                .build();
    }

    // ---------- 正常 ----------

    @Test
    @DisplayName("GET /defs：列表正常")
    void page_ok() throws Exception {
        when(service.page(any(WfDefQuery.class)))
                .thenReturn(PageResult.of(1, 1, 10, Collections.singletonList(def(1L, 1, 1))));

        mockMvc.perform(get("/api/v1/wf/defs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.rows[0].defKey").value("k"));
    }

    @Test
    @DisplayName("GET /defs：异常（业务异常按 code 透传）")
    void page_error() throws Exception {
        when(service.page(any(WfDefQuery.class))).thenThrow(new BizException(400, "分页参数非法"));

        mockMvc.perform(get("/api/v1/wf/defs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    @DisplayName("GET /defs/{defKey}：详情正常（带 version）")
    void detail_ok() throws Exception {
        when(service.detail(eq("k"), eq(2))).thenReturn(def(2L, 2, 1));

        mockMvc.perform(get("/api/v1/wf/defs/k").param("version", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.version").value(2));

        verify(service).detail("k", 2);
    }

    @Test
    @DisplayName("GET /defs/{defKey}：异常 404")
    void detail_error() throws Exception {
        when(service.detail(eq("nope"), isNull())).thenThrow(new BizException(404, "流程定义不存在"));

        mockMvc.perform(get("/api/v1/wf/defs/nope"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(404));
    }

    @Test
    @DisplayName("GET /defs/{defKey}/versions：版本历史正常")
    void versions_ok() throws Exception {
        when(service.versions("k")).thenReturn(Arrays.asList(def(2L, 2, 1), def(1L, 1, 0)));

        mockMvc.perform(get("/api/v1/wf/defs/k/versions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.length()").value(2));
    }

    @Test
    @DisplayName("GET /defs/{defKey}/versions：异常 404")
    void versions_error() throws Exception {
        when(service.versions("nope")).thenThrow(new BizException(404, "流程定义不存在"));

        mockMvc.perform(get("/api/v1/wf/defs/nope/versions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(404));
    }

    @Test
    @DisplayName("POST /defs：新建正常")
    void create_ok() throws Exception {
        when(service.create(any(WfDefSaveCmd.class))).thenReturn(def(9L, 1, 0));

        mockMvc.perform(post("/api/v1/wf/defs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"defKey\":\"k\",\"defName\":\"流程\",\"nodeJson\":\"[]\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.defKey").value("k"));

        verify(service).create(ArgumentMatchers.<WfDefSaveCmd>argThat(c -> "k".equals(c.getDefKey())));
    }

    @Test
    @DisplayName("POST /defs：异常 409（key 重复）")
    void create_error() throws Exception {
        when(service.create(any(WfDefSaveCmd.class))).thenThrow(new BizException(409, "流程标识已存在"));

        mockMvc.perform(post("/api/v1/wf/defs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"defKey\":\"k\",\"defName\":\"流程\",\"nodeJson\":\"[]\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(409));
    }

    @Test
    @DisplayName("PUT /defs/{defKey}：编辑正常")
    void update_ok() throws Exception {
        when(service.update(eq("k"), any(WfDefSaveCmd.class))).thenReturn(def(1L, 2, 0));

        mockMvc.perform(put("/api/v1/wf/defs/k")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"defName\":\"改名\",\"nodeJson\":\"[]\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.version").value(2));
    }

    @Test
    @DisplayName("PUT /defs/{defKey}：异常 404")
    void update_error() throws Exception {
        when(service.update(eq("nope"), any(WfDefSaveCmd.class))).thenThrow(new BizException(404, "流程定义不存在"));

        mockMvc.perform(put("/api/v1/wf/defs/nope")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"defName\":\"x\",\"nodeJson\":\"[]\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(404));
    }

    @Test
    @DisplayName("POST /defs/{defKey}/publish：发布正常（带 version）")
    void publish_ok() throws Exception {
        when(service.publish(eq("k"), eq(1))).thenReturn(def(3L, 2, 1));

        mockMvc.perform(post("/api/v1/wf/defs/k/publish")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.status").value(1));

        verify(service).publish("k", 1);
    }

    @Test
    @DisplayName("POST /defs/{defKey}/publish：异常 409（无草稿）")
    void publish_error() throws Exception {
        when(service.publish(eq("k"), isNull())).thenThrow(new BizException(409, "没有待发布的草稿，请先保存"));

        mockMvc.perform(post("/api/v1/wf/defs/k/publish"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(409));
    }

    @Test
    @DisplayName("POST /defs/{defKey}/validate：预检正常（返回 valid=false + 错误列表）")
    void validate_ok() throws Exception {
        when(service.validate(eq("k"), any(WfDefSaveCmd.class)))
                .thenReturn(WfDefValidateResult.of(Collections.singletonList("第 1 个节点缺少节点名称(nodeName)")));

        mockMvc.perform(post("/api/v1/wf/defs/k/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nodeJson\":\"[{}]\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.valid").value(false))
                .andExpect(jsonPath("$.data.errors[0]").exists());
    }

    @Test
    @DisplayName("POST /defs/{defKey}/validate：异常 404")
    void validate_error() throws Exception {
        when(service.validate(eq("nope"), isNull())).thenThrow(new BizException(404, "流程定义不存在"));

        mockMvc.perform(post("/api/v1/wf/defs/nope/validate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(404));
    }

    private WfDef def(Long id, Integer version, Integer status) {
        WfDef def = new WfDef();
        def.setId(id);
        def.setDefKey("k");
        def.setDefName("流程");
        def.setBizType("oa_apply");
        def.setVersion(version);
        def.setStatus(status);
        def.setNodeJson("[]");
        def.setCreateTime(LocalDateTime.of(2026, 10, 14, 9, 30));
        return def;
    }
}
