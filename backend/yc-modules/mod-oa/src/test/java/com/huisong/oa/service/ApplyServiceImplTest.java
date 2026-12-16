package com.huisong.oa.service;

import com.huisong.common.exception.BizException;
import com.huisong.oa.entity.OaApply;
import com.huisong.oa.mapper.OaApplyMapper;
import com.huisong.oa.service.impl.ApplyServiceImpl;
import com.huisong.workflow.service.WorkflowService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 申请单服务单元测试。
 *
 * 重点看提交审批的联动（发起流程 + 回填实例ID）与状态守卫。
 *
 * @author 小林
 * @since 2026-10-20
 */
class ApplyServiceImplTest {

    private OaApplyMapper applyMapper;
    private WorkflowService workflowService;
    private ApplyServiceImpl service;

    @BeforeEach
    void setUp() {
        applyMapper = Mockito.mock(OaApplyMapper.class);
        workflowService = Mockito.mock(WorkflowService.class);
        service = new ApplyServiceImpl(applyMapper, workflowService, null);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    /** 模拟已登录用户 */
    private void loginAs(Long uid) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(uid, null));
    }

    @Test
    @DisplayName("提交审批：发起流程并回填实例ID、状态转审批中")
    void submit_startFlowAndFillInstance() {
        OaApply db = new OaApply();
        db.setId(11L);
        db.setStatus(0);
        db.setBizType("leave");
        db.setTitle("请假两天");
        when(applyMapper.selectById(11L)).thenReturn(db);
        when(workflowService.start(any())).thenReturn(88L);

        service.submit(11L, "oa_apply_leave");

        assertEquals(1, db.getStatus());
        assertEquals(88L, db.getInstanceId());
        verify(applyMapper).updateById(db);
    }

    @Test
    @DisplayName("撤销：草稿态不可撤销")
    void revoke_rejectWhenDraft() {
        OaApply db = new OaApply();
        db.setId(12L);
        db.setStatus(0);
        when(applyMapper.selectById(12L)).thenReturn(db);

        BizException ex = assertThrows(BizException.class, () -> service.revoke(12L));
        assertEquals(409, ex.getCode());
    }

    @Test
    @DisplayName("新增：单号按当月流水递增")
    void create_generatesMonthlyNo() {
        when(applyMapper.selectCount(any())).thenReturn(2L);
        OaApply apply = new OaApply();
        apply.setBizType("expense");
        apply.setTitle("差旅报销");

        service.create(apply);

        String month = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        assertEquals("OA" + month + "-0003", apply.getApplyNo());
        assertEquals(0, apply.getStatus());
        verify(applyMapper).insert(apply);
    }

    @Test
    @DisplayName("读取类越权：看他人申请单详情 → 404")
    void getDetail_otherUserIs404() {
        loginAs(1L);
        OaApply db = new OaApply();
        db.setId(21L);
        db.setCreateBy(99L);
        when(applyMapper.selectById(21L)).thenReturn(db);

        BizException ex = assertThrows(BizException.class, () -> service.getDetail(21L));
        assertEquals(404, ex.getCode());
    }

    @Test
    @DisplayName("本人详情：可见")
    void getDetail_ownOk() {
        loginAs(1L);
        OaApply db = new OaApply();
        db.setId(22L);
        db.setCreateBy(1L);
        when(applyMapper.selectById(22L)).thenReturn(db);

        assertEquals(22L, service.getDetail(22L).getId());
    }

    @Test
    @DisplayName("动作类越权：改他人草稿 → 403，不打写 SQL")
    void update_otherUserIs403() {
        loginAs(1L);
        OaApply db = new OaApply();
        db.setId(23L);
        db.setCreateBy(99L);
        db.setStatus(0);
        when(applyMapper.selectById(23L)).thenReturn(db);

        OaApply patch = new OaApply();
        patch.setId(23L);
        patch.setTitle("越权修改");
        BizException ex = assertThrows(BizException.class, () -> service.update(patch));
        assertEquals(403, ex.getCode());
        verify(applyMapper, never()).updateById(any(OaApply.class));
    }

    @Test
    @DisplayName("动作类越权：提交/撤销/删他人单 → 403")
    void writeActions_otherUserIs403() {
        loginAs(1L);
        OaApply db = new OaApply();
        db.setId(24L);
        db.setCreateBy(99L);
        db.setStatus(0);
        when(applyMapper.selectById(24L)).thenReturn(db);

        assertEquals(403, assertThrows(BizException.class, () -> service.submit(24L, "oa_apply_common")).getCode());
        assertEquals(403, assertThrows(BizException.class, () -> service.revoke(24L)).getCode());
        assertEquals(403, assertThrows(BizException.class, () -> service.delete(24L)).getCode());
        verify(applyMapper, never()).updateById(any(OaApply.class));
        verify(applyMapper, never()).deleteById(any(Long.class));
    }
}
