package com.huisong.crm.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.huisong.common.exception.BizException;
import com.huisong.crm.entity.CrmCustomer;
import com.huisong.crm.entity.CrmFollow;
import com.huisong.crm.entity.CrmOpportunity;
import com.huisong.crm.mapper.CrmCustomerMapper;
import com.huisong.crm.mapper.CrmFollowMapper;
import com.huisong.crm.mapper.CrmOpportunityMapper;
import com.huisong.crm.service.impl.FollowServiceImpl;
import com.huisong.framework.datascope.DataScopeProvider;
import org.junit.jupiter.api.BeforeEach;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 跟进记录单元测试。
 *
 * @author 小林
 * @since 2026-10-24
 */
class FollowServiceImplTest {

    private CrmFollowMapper followMapper;
    private CrmCustomerMapper customerMapper;
    private CrmOpportunityMapper opportunityMapper;
    private FollowServiceImpl service;

    @BeforeEach
    void setUp() {
        followMapper = Mockito.mock(CrmFollowMapper.class);
        customerMapper = Mockito.mock(CrmCustomerMapper.class);
        opportunityMapper = Mockito.mock(CrmOpportunityMapper.class);
        service = new FollowServiceImpl(followMapper, customerMapper, opportunityMapper, null);
        SecurityContextHolder.clearContext();
        // 纯单测里没有 Spring 容器，LambdaUpdateWrapper 取不到实体列缓存，手动初始化一下
        if (TableInfoHelper.getTableInfo(CrmCustomer.class) == null) {
            TableInfoHelper.initTableInfo(
                    new MapperBuilderAssistant(new MybatisConfiguration(), "crm-test"), CrmCustomer.class);
        }
        if (TableInfoHelper.getTableInfo(CrmOpportunity.class) == null) {
            TableInfoHelper.initTableInfo(
                    new MapperBuilderAssistant(new MybatisConfiguration(), "crm-test"), CrmOpportunity.class);
        }
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void loginAs(Long uid) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(uid, null));
    }

    /** 可返回固定 provider 的 ObjectProvider 桩 */
    @SuppressWarnings("unchecked")
    private ObjectProvider<DataScopeProvider> providerOf(DataScopeProvider p) {
        ObjectProvider<DataScopeProvider> op = Mockito.mock(ObjectProvider.class);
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
            public java.util.Set<Long> deptAndDescendantIdsOf(Long deptId) {
                return java.util.Set.of();
            }

            @Override
            public java.util.Set<Long> customDeptIdsOf(Long userId) {
                return java.util.Set.of();
            }
        };
    }

    @Test
    @DisplayName("跟进对象类型不合法直接拦掉")
    void addWithIllegalBizType() {
        CrmFollow follow = new CrmFollow();
        follow.setBizType("order");
        follow.setBizId(1L);
        follow.setContent("电话沟通");

        BizException ex = assertThrows(BizException.class, () -> service.add(follow));
        assertEquals(400, ex.getCode());
        verify(followMapper, never()).insert(any(CrmFollow.class));
    }

    @Test
    @DisplayName("跟进客户：顺手刷新客户最后跟进时间")
    void addForCustomerRefreshesLastFollow() {
        loginAs(7L);
        service = new FollowServiceImpl(followMapper, customerMapper, opportunityMapper,
                providerOf(provider(false, List.of(4), 1L)));
        CrmCustomer customer = new CrmCustomer();
        customer.setId(9L);
        customer.setOwnerId(7L);
        when(customerMapper.selectOne(any())).thenReturn(customer);
        when(followMapper.insert(any(CrmFollow.class))).thenAnswer(invocation -> {
            CrmFollow f = invocation.getArgument(0);
            f.setId(31L);
            return 1;
        });

        CrmFollow follow = new CrmFollow();
        follow.setBizType("customer");
        follow.setBizId(9L);
        follow.setFollowType(1);
        follow.setContent("电话沟通，约下周上门");

        Long id = service.add(follow);

        assertEquals(31L, id);
        verify(followMapper).insert(any(CrmFollow.class));
        verify(customerMapper).update(any(), any());
    }

    @Test
    @DisplayName("写口越权：跟进他人客户（不在本人范围）→ 404，不打写 SQL")
    void addForOthersCustomerIs404() {
        loginAs(7L);
        service = new FollowServiceImpl(followMapper, customerMapper, opportunityMapper,
                providerOf(provider(false, List.of(4), 1L)));
        // 客户不在可见范围（selectOne 带范围条件 → 查不到）
        when(customerMapper.selectOne(any())).thenReturn(null);

        CrmFollow follow = new CrmFollow();
        follow.setBizType("customer");
        follow.setBizId(99L);
        follow.setContent("越权跟进");

        BizException ex = assertThrows(BizException.class, () -> service.add(follow));
        assertEquals(404, ex.getCode());
        verify(followMapper, never()).insert(any(CrmFollow.class));
    }

    @Test
    @DisplayName("写口越权：跟进他人商机 → 404，不打写 SQL")
    void addForOthersOpportunityIs404() {
        loginAs(7L);
        when(opportunityMapper.selectOne(any())).thenReturn(null);

        CrmFollow follow = new CrmFollow();
        follow.setBizType("opportunity");
        follow.setBizId(88L);
        follow.setContent("越权跟进商机");

        BizException ex = assertThrows(BizException.class, () -> service.add(follow));
        assertEquals(404, ex.getCode());
        verify(followMapper, never()).insert(any(CrmFollow.class));
    }
}
