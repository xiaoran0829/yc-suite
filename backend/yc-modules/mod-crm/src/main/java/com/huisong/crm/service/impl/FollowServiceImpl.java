package com.huisong.crm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.crm.dto.FollowQuery;
import com.huisong.crm.entity.CrmCustomer;
import com.huisong.crm.entity.CrmFollow;
import com.huisong.crm.entity.CrmOpportunity;
import com.huisong.crm.mapper.CrmCustomerMapper;
import com.huisong.crm.mapper.CrmFollowMapper;
import com.huisong.crm.mapper.CrmOpportunityMapper;
import com.huisong.crm.service.FollowService;
import com.huisong.framework.datascope.DataScopeProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 跟进记录业务实现。
 *
 * 录一条跟进顺手把客户的"最后跟进时间"刷新，
 * 公海回收任务就是按这个字段算闲置天数的，别让两边对不上。
 *
 * @author 小林
 * @since 2026-10-24
 */
@Service
public class FollowServiceImpl implements FollowService {

    private static final Logger log = LoggerFactory.getLogger(FollowServiceImpl.class);

    private static final String BIZ_CUSTOMER = "customer";
    private static final String BIZ_OPPORTUNITY = "opportunity";

    /** 公海客户（公共池） */
    private static final int IN_SEA = 1;

    // 数据范围档位，与 DataScopeAspect 一致
    private static final int SCOPE_ALL = 1;
    private static final int SCOPE_DEPT = 2;
    private static final int SCOPE_DEPT_TREE = 3;
    private static final int SCOPE_SELF = 4;
    private static final int SCOPE_CUSTOM = 5;

    private static final String DENY = "1 = 0";

    private final CrmFollowMapper followMapper;
    private final CrmCustomerMapper customerMapper;
    private final CrmOpportunityMapper opportunityMapper;
    private final ObjectProvider<DataScopeProvider> dataScopeProviderHolder;

    public FollowServiceImpl(CrmFollowMapper followMapper, CrmCustomerMapper customerMapper,
                             CrmOpportunityMapper opportunityMapper,
                             ObjectProvider<DataScopeProvider> dataScopeProviderHolder) {
        this.followMapper = followMapper;
        this.customerMapper = customerMapper;
        this.opportunityMapper = opportunityMapper;
        this.dataScopeProviderHolder = dataScopeProviderHolder;
    }

    @Override
    public PageResult<CrmFollow> page(FollowQuery query) {
        LambdaQueryWrapper<CrmFollow> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(query.getBizType())) {
            wrapper.eq(CrmFollow::getBizType, query.getBizType());
        }
        if (query.getBizId() != null) {
            wrapper.eq(CrmFollow::getBizId, query.getBizId());
        }
        // 读口按 biz 反查归属：非超管只能看“可访问 biz”下的跟进（与写口径一致）
        if (StringUtils.hasText(query.getBizType()) && query.getBizId() != null) {
            // 定向查询：直接校该 biz 可达性（不可达→404）
            if (!isAdmin() && !canAccessBiz(query.getBizType(), query.getBizId())) {
                throw new BizException(404, "跟进对象不存在或无权访问");
            }
        } else if (!isAdmin()) {
            String custSql = customerVisibleSql();
            String oppSql = opportunityVisibleSql();
            wrapper.and(w -> w
                    .and(x -> x.eq(CrmFollow::getBizType, BIZ_CUSTOMER)
                            .inSql(CrmFollow::getBizId, "SELECT id FROM yc_crm_customer WHERE " + custSql))
                    .or(x -> x.eq(CrmFollow::getBizType, BIZ_OPPORTUNITY)
                            .inSql(CrmFollow::getBizId, "SELECT id FROM yc_crm_opportunity WHERE " + oppSql)));
        }
        wrapper.orderByDesc(CrmFollow::getCreateTime);
        Page<CrmFollow> page = followMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        return PageResult.of(page.getTotal(), query.getPageNum(), query.getPageSize(), page.getRecords());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long add(CrmFollow follow) {
        if (!StringUtils.hasText(follow.getBizType())
                || (!BIZ_CUSTOMER.equals(follow.getBizType()) && !BIZ_OPPORTUNITY.equals(follow.getBizType()))) {
            throw new BizException(400, "跟进对象类型不合法");
        }
        if (follow.getBizId() == null) {
            throw new BizException(400, "缺少跟进对象");
        }
        if (!StringUtils.hasText(follow.getContent())) {
            throw new BizException(400, "跟进内容不能为空");
        }
        // 写口按 biz 反查归属：不可达一律 404，且不打写 SQL
        if (!isAdmin() && !canAccessBiz(follow.getBizType(), follow.getBizId())) {
            throw new BizException(404, follow.getBizType().equals(BIZ_CUSTOMER)
                    ? "客户不存在或无权访问" : "商机不存在或无权访问");
        }
        if (isAdmin()) {
            // 超管绕过范围，但仍要校对象存在
            if (BIZ_CUSTOMER.equals(follow.getBizType())) {
                if (customerMapper.selectById(follow.getBizId()) == null) {
                    throw new BizException(404, "客户不存在或已删除");
                }
            } else if (opportunityMapper.selectById(follow.getBizId()) == null) {
                throw new BizException(404, "商机不存在或已删除");
            }
        }
        follow.setId(null);
        followMapper.insert(follow);
        if (BIZ_CUSTOMER.equals(follow.getBizType())) {
            customerMapper.update(null, new LambdaUpdateWrapper<CrmCustomer>()
                    .eq(CrmCustomer::getId, follow.getBizId())
                    .set(CrmCustomer::getLastFollow, LocalDateTime.now()));
        }
        log.info("新增跟进 {}#{} type={}", follow.getBizType(), follow.getBizId(), follow.getFollowType());
        return follow.getId();
    }

    /** 当前用户能否访问某 biz（按 biz 反查归属） */
    private boolean canAccessBiz(String bizType, Long bizId) {
        if (BIZ_CUSTOMER.equals(bizType)) {
            return customerMapper.selectOne(new LambdaQueryWrapper<CrmCustomer>()
                    .eq(CrmCustomer::getId, bizId).apply(customerVisibleSql())) != null;
        }
        return opportunityMapper.selectOne(new LambdaQueryWrapper<CrmOpportunity>()
                .eq(CrmOpportunity::getId, bizId).apply(opportunityVisibleSql())) != null;
    }

    /**
     * 客户可见性 SQL（公海视为可见，与 CustomerServiceImpl 同口径）。
     * 片段只含库内 Long ID，不含前端入参，可安全拼接。
     */
    private String customerVisibleSql() {
        DataScopeProvider provider = provider();
        Long uid = currentUserId();
        if (provider == null || uid == null) {
            return DENY;
        }
        List<Integer> scopes = provider.dataScopesOf(uid);
        if (scopes == null || scopes.isEmpty()) {
            return DENY;
        }
        if (scopes.contains(SCOPE_ALL)) {
            return "1 = 1";
        }
        List<String> parts = new ArrayList<>();
        Long deptId = provider.deptIdOf(uid);
        if (deptId != null) {
            if (scopes.contains(SCOPE_DEPT)) {
                parts.add("dept_id = " + deptId);
            }
            if (scopes.contains(SCOPE_DEPT_TREE)) {
                addIn(parts, "dept_id", provider.deptAndDescendantIdsOf(deptId));
            }
        }
        if (scopes.contains(SCOPE_CUSTOM)) {
            addIn(parts, "dept_id", provider.customDeptIdsOf(uid));
        }
        if (scopes.contains(SCOPE_SELF)) {
            parts.add("owner_id = " + uid);
        }
        if (parts.isEmpty()) {
            return DENY;
        }
        return "(" + String.join(" OR ", parts) + " OR in_sea = " + IN_SEA + ")";
    }

    /** 商机可见性 SQL：与客户同构（部门/本人范围），不含公海（商机无公海概念）；DDL 落地后走 dept_id */
    private String opportunityVisibleSql() {
        DataScopeProvider provider = provider();
        Long uid = currentUserId();
        if (provider == null || uid == null) {
            return DENY;
        }
        List<Integer> scopes = provider.dataScopesOf(uid);
        if (scopes == null || scopes.isEmpty()) {
            return DENY;
        }
        if (scopes.contains(SCOPE_ALL)) {
            return "1 = 1";
        }
        List<String> parts = new ArrayList<>();
        Long deptId = provider.deptIdOf(uid);
        if (deptId != null) {
            if (scopes.contains(SCOPE_DEPT)) {
                parts.add("dept_id = " + deptId);
            }
            if (scopes.contains(SCOPE_DEPT_TREE)) {
                addIn(parts, "dept_id", provider.deptAndDescendantIdsOf(deptId));
            }
        }
        if (scopes.contains(SCOPE_CUSTOM)) {
            addIn(parts, "dept_id", provider.customDeptIdsOf(uid));
        }
        if (scopes.contains(SCOPE_SELF)) {
            parts.add("owner_id = " + uid);
        }
        if (parts.isEmpty()) {
            return DENY;
        }
        return "(" + String.join(" OR ", parts) + ")";
    }

    private void addIn(List<String> parts, String column, Set<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        StringBuilder sb = new StringBuilder(column).append(" IN (");
        boolean first = true;
        for (Long id : ids) {
            if (id == null) {
                continue;
            }
            if (!first) {
                sb.append(',');
            }
            sb.append(id);
            first = false;
        }
        if (first) {
            return;
        }
        parts.add(sb.append(')').toString());
    }

    private DataScopeProvider provider() {
        return dataScopeProviderHolder == null ? null : dataScopeProviderHolder.getIfAvailable();
    }

    private boolean isAdmin() {
        DataScopeProvider provider = provider();
        return provider != null && provider.isAdmin(currentUserId());
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (auth == null || !(auth.getPrincipal() instanceof Long)) ? null : (Long) auth.getPrincipal();
    }
}
