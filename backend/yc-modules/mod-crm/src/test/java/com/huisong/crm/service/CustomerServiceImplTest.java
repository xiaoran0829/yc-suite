package com.huisong.crm.service;

import com.huisong.common.exception.BizException;
import com.huisong.crm.entity.CrmCustomer;
import com.huisong.crm.entity.CrmOpportunity;
import com.huisong.crm.mapper.CrmCustomerMapper;
import com.huisong.crm.mapper.CrmOpportunityMapper;
import com.huisong.crm.service.impl.CustomerServiceImpl;
import com.huisong.framework.datascope.DataScopeContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 客户业务单元测试。
 *
 * @author 小林
 * @since 2026-10-19
 */
class CustomerServiceImplTest {

    private CrmCustomerMapper customerMapper;
    private CrmOpportunityMapper opportunityMapper;
    private CustomerServiceImpl service;

    @BeforeEach
    void setUp() {
        customerMapper = Mockito.mock(CrmCustomerMapper.class);
        opportunityMapper = Mockito.mock(CrmOpportunityMapper.class);
        service = new CustomerServiceImpl(customerMapper, opportunityMapper, null);
        login(101L);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("新建客户：补编号、默认等级3、归属人取当前登录人")
    void createCustomerFillsDefaults() {
        when(customerMapper.selectCount(any())).thenReturn(0L);
        when(customerMapper.insert(any(CrmCustomer.class))).thenAnswer(invocation -> {
            CrmCustomer c = invocation.getArgument(0);
            c.setId(55L);
            return 1;
        });

        CrmCustomer form = new CrmCustomer();
        form.setCustomerName("宁波华驰机械");

        Long id = service.create(form);

        assertEquals(55L, id);
        ArgumentCaptor<CrmCustomer> captor = ArgumentCaptor.forClass(CrmCustomer.class);
        verify(customerMapper).insert(captor.capture());
        String month = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        assertEquals("CUS" + month + "-0001", captor.getValue().getCustomerNo());
        assertEquals(3, captor.getValue().getLevel());
        assertEquals(0, captor.getValue().getInSea());
        assertEquals(101L, captor.getValue().getOwnerId());
        assertNotNull(captor.getValue().getCustomerNo());
    }

    @Test
    @DisplayName("新建客户：名称空直接拦掉")
    void createCustomerWithoutName() {
        CrmCustomer form = new CrmCustomer();
        BizException ex = assertThrows(BizException.class, () -> service.create(form));
        assertEquals(400, ex.getCode());
        verify(customerMapper, never()).insert(any(CrmCustomer.class));
    }

    @Test
    @DisplayName("领取：私有客户不能重复领")
    void claimPrivateCustomer() {
        when(customerMapper.selectOne(any())).thenReturn(customer(9L, 0));

        BizException ex = assertThrows(BizException.class, () -> service.claim(9L, 101L));
        assertEquals(409, ex.getCode());
        verify(customerMapper, never()).takeFromSea(anyLong(), anyLong());
    }

    @Test
    @DisplayName("领取：并发被别人抢先，提示刷新")
    void claimRacedByOthers() {
        when(customerMapper.selectOne(any())).thenReturn(customer(9L, 1));
        when(customerMapper.takeFromSea(9L, 101L)).thenReturn(0);

        BizException ex = assertThrows(BizException.class, () -> service.claim(9L, 101L));
        assertEquals(409, ex.getCode());
    }

    @Test
    @DisplayName("退回公海：已在公海的不能再退")
    void toSeaTwice() {
        when(customerMapper.selectOne(any())).thenReturn(customer(9L, 1));

        BizException ex = assertThrows(BizException.class, () -> service.toSea(9L));
        assertEquals(409, ex.getCode());
        verify(customerMapper, never()).moveToSea(anyLong());
    }

    @Test
    @DisplayName("删除客户：名下有商机不给删")
    void deleteCustomerWithOpportunity() {
        when(customerMapper.selectOne(any())).thenReturn(customer(9L, 0));
        when(opportunityMapper.selectCount(any())).thenReturn(2L);

        BizException ex = assertThrows(BizException.class, () -> service.delete(9L));
        assertEquals(409, ex.getCode());
        verify(customerMapper, never()).deleteById(anyLong());
    }

    @Test
    @DisplayName("详情查不到：不存在与越权同为 404（不泄露存在性）")
    void getDetailNotFound() {
        when(customerMapper.selectOne(any())).thenReturn(null);
        BizException ex = assertThrows(BizException.class, () -> service.getDetail(9L));
        assertEquals(404, ex.getCode());
    }

    @Test
    @DisplayName("数据权限片段进查询：公海客户对任何登录人可见（OR in_sea = 1）")
    void dataScopeFragmentApplied() {
        DataScopeContext.set(" (dept_id = 11)");
        try {
            when(customerMapper.selectOne(any())).thenReturn(customer(9L, 0));
            assertNotNull(service.getDetail(9L));
            verify(customerMapper).selectOne(any());
        } finally {
            DataScopeContext.clear();
        }
    }

    private CrmCustomer customer(Long id, int inSea) {
        CrmCustomer c = new CrmCustomer();
        c.setId(id);
        c.setCustomerNo("CUS202610-0009");
        c.setCustomerName("宁波华驰机械");
        c.setInSea(inSea);
        c.setOwnerId(inSea == 0 ? 101L : null);
        return c;
    }

    private void login(Long userId) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, null));
    }
}
