package com.huisong.crm.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.exception.BizException;
import com.huisong.crm.dto.OpportunityQuery;
import com.huisong.crm.entity.CrmCustomer;
import com.huisong.crm.entity.CrmOpportunity;
import com.huisong.crm.mapper.CrmCustomerMapper;
import com.huisong.crm.mapper.CrmOpportunityMapper;
import com.huisong.crm.service.impl.OpportunityServiceImpl;
import com.huisong.framework.datascope.DataScopeContext;
import com.huisong.framework.datascope.DataScopeProvider;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 商机业务单元测试。
 *
 * @author 小林
 * @since 2026-10-24
 */
class OpportunityServiceImplTest {

    private CrmOpportunityMapper opportunityMapper;
    private CrmCustomerMapper customerMapper;
    private OpportunityServiceImpl service;

    @BeforeEach
    void setUp() {
        opportunityMapper = Mockito.mock(CrmOpportunityMapper.class);
        customerMapper = Mockito.mock(CrmCustomerMapper.class);
        service = new OpportunityServiceImpl(opportunityMapper, customerMapper, null);
        login(101L);
        // 纯单测无 Spring 容器：LambdaWrapper 渲染列名时需实体元数据，手动初始化
        if (TableInfoHelper.getTableInfo(CrmOpportunity.class) == null) {
            TableInfoHelper.initTableInfo(
                    new MapperBuilderAssistant(new MybatisConfiguration(), "crm-test"), CrmOpportunity.class);
        }
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        DataScopeContext.clear();
    }

    @Test
    @DisplayName("新建商机：客户不存在要拦住")
    void createWithMissingCustomer() {
        when(customerMapper.selectById(88L)).thenReturn(null);

        CrmOpportunity form = new CrmOpportunity();
        form.setOppName("华驰三期产线改造");
        form.setCustomerId(88L);

        BizException ex = assertThrows(BizException.class, () -> service.create(form));
        assertEquals(404, ex.getCode());
        verify(opportunityMapper, never()).insert(any(CrmOpportunity.class));
    }

    @Test
    @DisplayName("新建商机：补编号、默认金额0、赢单率10")
    void createOpportunityFillsDefaults() {
        CrmCustomer customer = new CrmCustomer();
        customer.setId(88L);
        when(customerMapper.selectById(88L)).thenReturn(customer);
        when(opportunityMapper.selectCount(any())).thenReturn(4L);
        when(opportunityMapper.insert(any(CrmOpportunity.class))).thenAnswer(invocation -> {
            CrmOpportunity o = invocation.getArgument(0);
            o.setId(12L);
            return 1;
        });

        CrmOpportunity form = new CrmOpportunity();
        form.setOppName("华驰三期产线改造");
        form.setCustomerId(88L);

        Long id = service.create(form);

        assertEquals(12L, id);
        ArgumentCaptor<CrmOpportunity> captor = ArgumentCaptor.forClass(CrmOpportunity.class);
        verify(opportunityMapper).insert(captor.capture());
        String month = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        assertEquals("OPP" + month + "-0005", captor.getValue().getOppNo());
        assertEquals(0, captor.getValue().getStage());
        assertEquals(0, captor.getValue().getAmount().compareTo(BigDecimal.ZERO));
        assertEquals(10, captor.getValue().getWinRate());
        assertEquals(101L, captor.getValue().getOwnerId());
    }

    @Test
    @DisplayName("新建商机：金额为负拦掉")
    void createWithNegativeAmount() {
        CrmCustomer customer = new CrmCustomer();
        customer.setId(88L);
        when(customerMapper.selectById(88L)).thenReturn(customer);

        CrmOpportunity form = new CrmOpportunity();
        form.setOppName("华驰三期产线改造");
        form.setCustomerId(88L);
        form.setAmount(new BigDecimal("-1"));

        BizException ex = assertThrows(BizException.class, () -> service.create(form));
        assertEquals(400, ex.getCode());
    }

    @Test
    @DisplayName("赢单：赢单率自动锁 100")
    void changeStageToWon() {
        when(opportunityMapper.selectById(12L)).thenReturn(opportunity(12L, 3));
        when(opportunityMapper.selectCount(any())).thenReturn(1L);

        service.changeStage(12L, 5, null);

        ArgumentCaptor<CrmOpportunity> captor = ArgumentCaptor.forClass(CrmOpportunity.class);
        verify(opportunityMapper).updateById(captor.capture());
        assertEquals(5, captor.getValue().getStage());
        assertEquals(100, captor.getValue().getWinRate());
    }

    @Test
    @DisplayName("阶段非法值拦掉")
    void changeStageWithIllegalValue() {
        when(opportunityMapper.selectById(12L)).thenReturn(opportunity(12L, 3));
        when(opportunityMapper.selectCount(any())).thenReturn(1L);

        BizException ex = assertThrows(BizException.class, () -> service.changeStage(12L, 9, null));
        assertEquals(400, ex.getCode());
        verify(opportunityMapper, never()).updateById(any(CrmOpportunity.class));
    }

    @Test
    @DisplayName("已赢单是终态：不给再改阶段（防 stage 与 winRate 自相矛盾）")
    void changeStageFromWon() {
        when(opportunityMapper.selectById(12L)).thenReturn(opportunity(12L, 5));
        when(opportunityMapper.selectCount(any())).thenReturn(1L);

        BizException ex = assertThrows(BizException.class, () -> service.changeStage(12L, 3, 60));

        assertEquals(409, ex.getCode());
        verify(opportunityMapper, never()).updateById(any(CrmOpportunity.class));
    }

    @Test
    @DisplayName("已赢单的商机不给删")
    void deleteWonOpportunity() {
        when(opportunityMapper.selectById(12L)).thenReturn(opportunity(12L, 5));
        when(opportunityMapper.selectCount(any())).thenReturn(1L);

        BizException ex = assertThrows(BizException.class, () -> service.delete(12L));
        assertEquals(409, ex.getCode());
        verify(opportunityMapper, never()).deleteById(anyLong());
    }

    // ---------- 缺口 A：商机全路径 @DataScope（dept_id/owner_id） ----------

    @Test
    @DisplayName("列表：数据范围片段注入查询条件（脱敏后仍按范围过滤）")
    void page_appliesScopeFragment() {
        DataScopeContext.set(" (dept_id = 3 OR owner_id = 101)");
        try {
            when(opportunityMapper.selectPage(any(), any())).thenReturn(new Page<>());
            service.page(new OpportunityQuery());
            ArgumentCaptor<Wrapper<CrmOpportunity>> cap = ArgumentCaptor.forClass(Wrapper.class);
            verify(opportunityMapper).selectPage(any(), cap.capture());
            assertTrue(cap.getValue().getSqlSegment().contains("owner_id = 101"));
        } finally {
            DataScopeContext.clear();
        }
    }

    @Test
    @DisplayName("列表：拒绝档位 ' 1 = 0' 原样下发（取不到范围=看不到，不是全量）")
    void page_deniesWhenScopeIsDenyFragment() {
        DataScopeContext.set(" 1 = 0");
        try {
            when(opportunityMapper.selectPage(any(), any())).thenReturn(new Page<>());
            service.page(new OpportunityQuery());
            ArgumentCaptor<Wrapper<CrmOpportunity>> cap = ArgumentCaptor.forClass(Wrapper.class);
            verify(opportunityMapper).selectPage(any(), cap.capture());
            assertTrue(cap.getValue().getSqlSegment().contains("1 = 0"));
        } finally {
            DataScopeContext.clear();
        }
    }

    @Test
    @DisplayName("详情：越权与不存在一律 404（不泄露存在性，不落业务 SQL）")
    void getDetail_outOfScopeIs404() {
        DataScopeContext.set(" 1 = 0");
        try {
            when(opportunityMapper.selectOne(any())).thenReturn(null);
            BizException ex = assertThrows(BizException.class, () -> service.getDetail(88L));
            assertEquals(404, ex.getCode());
        } finally {
            DataScopeContext.clear();
        }
    }

    @Test
    @DisplayName("动作：非归属/范围外商机 → 403，且不打写 SQL")
    void update_outOfScopeIs403() {
        when(opportunityMapper.selectById(12L)).thenReturn(opportunity(12L, 3));
        when(opportunityMapper.selectCount(any())).thenReturn(0L);

        CrmOpportunity form = new CrmOpportunity();
        form.setId(12L);
        form.setOppName("越权修改");
        BizException ex = assertThrows(BizException.class, () -> service.update(form));
        assertEquals(403, ex.getCode());
        verify(opportunityMapper, never()).updateById(any(CrmOpportunity.class));
    }

    @Test
    @DisplayName("动作：非归属/范围外商机 changeStage → 403，且不打写 SQL")
    void changeStage_outOfScopeIs403() {
        when(opportunityMapper.selectById(12L)).thenReturn(opportunity(12L, 3));
        when(opportunityMapper.selectCount(any())).thenReturn(0L);

        BizException ex = assertThrows(BizException.class, () -> service.changeStage(12L, 3, 60));
        assertEquals(403, ex.getCode());
        verify(opportunityMapper, never()).updateById(any(CrmOpportunity.class));
    }

    @Test
    @DisplayName("动作：非归属/范围外商机 delete → 403，且不打写 SQL（含删除前状态校验不被绕过）")
    void delete_outOfScopeIs403() {
        when(opportunityMapper.selectById(12L)).thenReturn(opportunity(12L, 5));
        when(opportunityMapper.selectCount(any())).thenReturn(0L);

        BizException ex = assertThrows(BizException.class, () -> service.delete(12L));
        assertEquals(403, ex.getCode());
        verify(opportunityMapper, never()).deleteById(anyLong());
    }

    @Test
    @DisplayName("写路径：新建时按归属人部门落 dept_id")
    void create_fillsDeptIdFromOwnerDept() {
        service = new OpportunityServiceImpl(opportunityMapper, customerMapper,
                providerOf(provider(false, List.of(4), 7L)));
        CrmCustomer customer = new CrmCustomer();
        customer.setId(88L);
        when(customerMapper.selectById(88L)).thenReturn(customer);
        when(opportunityMapper.selectCount(any())).thenReturn(0L);
        when(opportunityMapper.insert(any(CrmOpportunity.class))).thenAnswer(inv -> {
            ((CrmOpportunity) inv.getArgument(0)).setId(12L);
            return 1;
        });

        CrmOpportunity form = new CrmOpportunity();
        form.setOppName("华驰三期");
        form.setCustomerId(88L);
        service.create(form);

        ArgumentCaptor<CrmOpportunity> captor = ArgumentCaptor.forClass(CrmOpportunity.class);
        verify(opportunityMapper).insert(captor.capture());
        assertEquals(7L, captor.getValue().getDeptId());
    }

    @Test
    @DisplayName("写路径：变更归属人时 dept_id 同步到新归属人部门")
    void update_syncsDeptIdWhenOwnerChanged() {
        service = new OpportunityServiceImpl(opportunityMapper, customerMapper,
                providerOf(provider(false, List.of(4), 3L)));
        when(opportunityMapper.selectById(12L)).thenReturn(opportunity(12L, 3));
        when(opportunityMapper.selectCount(any())).thenReturn(1L);

        CrmOpportunity form = new CrmOpportunity();
        form.setId(12L);
        form.setOwnerId(202L);
        service.update(form);

        ArgumentCaptor<CrmOpportunity> captor = ArgumentCaptor.forClass(CrmOpportunity.class);
        verify(opportunityMapper).updateById(captor.capture());
        assertEquals(3L, captor.getValue().getDeptId());
    }

    private CrmOpportunity opportunity(Long id, int stage) {
        CrmOpportunity o = new CrmOpportunity();
        o.setId(id);
        o.setOppNo("OPP202610-0001");
        o.setOppName("华驰三期产线改造");
        o.setCustomerId(88L);
        o.setStage(stage);
        o.setWinRate(60);
        return o;
    }

    private void login(Long userId) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, null));
    }

    @SuppressWarnings("unchecked")
    private ObjectProvider<DataScopeProvider> providerOf(DataScopeProvider p) {
        ObjectProvider<DataScopeProvider> op = (ObjectProvider<DataScopeProvider>) Mockito.mock(ObjectProvider.class);
        when(op.getIfAvailable()).thenReturn(p);
        return op;
    }

    private DataScopeProvider provider(boolean admin, List<Integer> scopes, Long deptId) {
        return new DataScopeProvider() {
            @Override
            public boolean isAdmin(Long userId) {
                return admin;
            }

            @Override
            public List<Integer> dataScopesOf(Long userId) {
                return scopes;
            }

            @Override
            public Long deptIdOf(Long userId) {
                return deptId;
            }

            @Override
            public Set<Long> deptAndDescendantIdsOf(Long deptId) {
                return Set.of();
            }

            @Override
            public Set<Long> customDeptIdsOf(Long userId) {
                return Set.of();
            }
        };
    }
}
