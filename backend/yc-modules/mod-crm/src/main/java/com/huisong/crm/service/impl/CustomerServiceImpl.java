package com.huisong.crm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.crm.dto.CustomerQuery;
import com.huisong.crm.entity.CrmCustomer;
import com.huisong.crm.entity.CrmOpportunity;
import com.huisong.crm.mapper.CrmCustomerMapper;
import com.huisong.crm.mapper.CrmOpportunityMapper;
import com.huisong.crm.service.CustomerService;
import com.huisong.framework.datascope.DataScope;
import com.huisong.framework.datascope.DataScopeContext;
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
import java.time.format.DateTimeFormatter;

/**
 * 客户业务实现。
 *
 * @author 小林
 * @since 2026-10-19
 */
@Service
public class CustomerServiceImpl implements CustomerService {

    private static final Logger log = LoggerFactory.getLogger(CustomerServiceImpl.class);

    private static final DateTimeFormatter NO_MONTH = DateTimeFormatter.ofPattern("yyyyMM");

    private static final int PRIVATE = 0;
    private static final int IN_SEA = 1;

    private final CrmCustomerMapper customerMapper;
    private final CrmOpportunityMapper opportunityMapper;
    private final ObjectProvider<DataScopeProvider> dataScopeProviderHolder;

    public CustomerServiceImpl(CrmCustomerMapper customerMapper, CrmOpportunityMapper opportunityMapper,
                               ObjectProvider<DataScopeProvider> dataScopeProviderHolder) {
        this.customerMapper = customerMapper;
        this.opportunityMapper = opportunityMapper;
        this.dataScopeProviderHolder = dataScopeProviderHolder;
    }

    @Override
    @DataScope(deptColumn = "dept_id", userColumn = "owner_id")
    public PageResult<CrmCustomer> page(CustomerQuery query) {
        LambdaQueryWrapper<CrmCustomer> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.and(w -> w.like(CrmCustomer::getCustomerName, query.getKeyword())
                    .or().like(CrmCustomer::getCustomerNo, query.getKeyword()));
        }
        if (StringUtils.hasText(query.getIndustry())) {
            wrapper.eq(CrmCustomer::getIndustry, query.getIndustry());
        }
        if (query.getLevel() != null) {
            wrapper.eq(CrmCustomer::getLevel, query.getLevel());
        }
        if (StringUtils.hasText(query.getSource())) {
            wrapper.eq(CrmCustomer::getSource, query.getSource());
        }
        if (query.getInSea() != null) {
            wrapper.eq(CrmCustomer::getInSea, query.getInSea());
        }
        if (query.getOwnerId() != null) {
            wrapper.eq(CrmCustomer::getOwnerId, query.getOwnerId());
        }
        applyScope(wrapper);
        applyView(wrapper, query.getView());
        wrapper.orderByDesc(CrmCustomer::getCreateTime);
        Page<CrmCustomer> page = customerMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        return PageResult.of(page.getTotal(), query.getPageNum(), query.getPageSize(), page.getRecords());
    }

    @Override
    @DataScope(deptColumn = "dept_id", userColumn = "owner_id")
    public CrmCustomer getDetail(Long id) {
        LambdaQueryWrapper<CrmCustomer> wrapper = new LambdaQueryWrapper<CrmCustomer>()
                .eq(CrmCustomer::getId, id);
        applyScope(wrapper);
        CrmCustomer customer = customerMapper.selectOne(wrapper);
        if (customer == null) {
            // 不存在与越权一律 404：不泄露「这条数据存在」
            throw new BizException(404, "客户不存在或无权访问");
        }
        return customer;
    }

    /**
     * 叠加数据权限：公海客户属公共池，登录销售都能看见（否则没法领取）；
     * 私海按登录用户角色的数据范围（部门/本人/自定义）过滤。
     */
    private void applyScope(LambdaQueryWrapper<CrmCustomer> wrapper) {
        String scope = DataScopeContext.get();
        if (StringUtils.hasText(scope)) {
            wrapper.apply("(" + scope + " OR in_sea = 1)");
        }
    }

    /**
     * 业务视图（多页签列表视图）：
     *   my    → 当前登录人名下
     *   sub   → 当前登录人所在部门及下级部门
     *   today → 今日有跟进（last_follow >= 今日 00:00）
     *   all / 空 → 只走原数据权限
     */
    private void applyView(LambdaQueryWrapper<CrmCustomer> wrapper, String view) {
        if (!StringUtils.hasText(view) || "all".equals(view)) {
            return;
        }
        if ("my".equals(view)) {
            Long uid = currentUserId();
            if (uid == null) {
                wrapper.apply("1 = 0");
            } else {
                wrapper.eq(CrmCustomer::getOwnerId, uid);
            }
            return;
        }
        if ("sub".equals(view)) {
            DataScopeProvider provider = dataScopeProviderHolder == null ? null : dataScopeProviderHolder.getIfAvailable();
            Long deptId = provider == null ? null : provider.deptIdOf(currentUserId());
            java.util.Set<Long> ids = (provider == null || deptId == null) ? null : provider.deptAndDescendantIdsOf(deptId);
            if (ids == null || ids.isEmpty()) {
                wrapper.apply("1 = 0");
            } else {
                wrapper.in(CrmCustomer::getDeptId, ids);
            }
            return;
        }
        if ("today".equals(view)) {
            wrapper.ge(CrmCustomer::getLastFollow, java.time.LocalDate.now().atStartOfDay());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(CrmCustomer customer) {
        if (!StringUtils.hasText(customer.getCustomerName())) {
            throw new BizException(400, "客户名称不能为空");
        }
        customer.setCustomerNo(nextCustomerNo());
        customer.setInSea(PRIVATE);
        customer.setSeaInTime(null);
        if (customer.getLevel() == null) {
            customer.setLevel(3);
        }
        if (customer.getOwnerId() == null) {
            customer.setOwnerId(currentUserId());
        }
        if (customer.getDeptId() == null) {
            // 归属部门随归属人：数据权限「本部门/本部门及以下」靠这一列
            customer.setDeptId(deptOfUser(customer.getOwnerId()));
        }
        customer.setId(null);
        customerMapper.insert(customer);
        log.info("新建客户 id={} no={} name={}", customer.getId(), customer.getCustomerNo(), customer.getCustomerName());
        return customer.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataScope(deptColumn = "dept_id", userColumn = "owner_id")
    public void update(CrmCustomer customer) {
        CrmCustomer db = getDetail(customer.getId());
        if (db.getInSea() != null && db.getInSea() == IN_SEA) {
            throw new BizException(409, "公海客户不能直接修改，请先领取");
        }
        // 归属人/公海状态不让前端随手改，走专门的领取/分配/退回接口
        customer.setOwnerId(null);
        customer.setInSea(null);
        customer.setSeaInTime(null);
        customer.setCustomerNo(null);
        customerMapper.updateById(customer);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataScope(deptColumn = "dept_id", userColumn = "owner_id")
    public void delete(Long id) {
        CrmCustomer db = getDetail(id);
        Long oppCount = opportunityMapper.selectCount(
                new LambdaQueryWrapper<CrmOpportunity>().eq(CrmOpportunity::getCustomerId, db.getId()));
        if (oppCount != null && oppCount > 0) {
            throw new BizException(409, "该客户名下还有商机，先处理商机再删");
        }
        customerMapper.deleteById(id);
        log.info("删除客户 id={} no={}", db.getId(), db.getCustomerNo());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataScope(deptColumn = "dept_id", userColumn = "owner_id")
    public void toSea(Long id) {
        CrmCustomer db = getDetail(id);
        if (db.getInSea() != null && db.getInSea() == IN_SEA) {
            throw new BizException(409, "该客户已在公海");
        }
        customerMapper.moveToSea(id);
        log.info("客户退回公海 id={} no={}", db.getId(), db.getCustomerNo());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataScope(deptColumn = "dept_id", userColumn = "owner_id")
    public void claim(Long id, Long userId) {
        CrmCustomer db = getDetail(id);
        if (db.getInSea() == null || db.getInSea() != IN_SEA) {
            throw new BizException(409, "该客户已被领取，不能重复领取");
        }
        Long owner = userId == null ? currentUserId() : userId;
        if (owner == null) {
            throw new BizException(401, "未登录，无法领取客户");
        }
        int rows = customerMapper.takeFromSea(id, owner);
        if (rows > 0) {
            updateOwnerDept(id, owner);
        }
        if (rows == 0) {
            // 并发下被别人抢先一步，提示前端刷新
            throw new BizException(409, "手慢了，该客户刚被他人领取");
        }
        log.info("公海领取 id={} no={} owner={}", db.getId(), db.getCustomerNo(), owner);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataScope(deptColumn = "dept_id", userColumn = "owner_id")
    public void assign(Long id, Long ownerId) {
        if (ownerId == null) {
            throw new BizException(400, "必须指定归属人");
        }
        CrmCustomer db = getDetail(id);
        if (db.getInSea() != null && db.getInSea() == IN_SEA) {
            // 公海客户直接改归属就相当于分配，走同一条件更新
            int rows = customerMapper.takeFromSea(id, ownerId);
            if (rows == 0) {
                throw new BizException(409, "分配失败，请刷新后重试");
            }
        } else {
            CrmCustomer patch = new CrmCustomer();
            patch.setId(id);
            patch.setOwnerId(ownerId);
            patch.setDeptId(deptOfUser(ownerId));
            customerMapper.updateById(patch);
        }
        log.info("客户分配 id={} no={} owner={}", db.getId(), db.getCustomerNo(), ownerId);
    }

    /**
     * 客户编号：CUS + 年月 + 4 位流水，按当月已有条数递增。
     */
    private String nextCustomerNo() {
        String month = LocalDateTime.now().format(NO_MONTH);
        Long count = customerMapper.selectCount(
                new LambdaQueryWrapper<CrmCustomer>().likeRight(CrmCustomer::getCustomerNo, "CUS" + month));
        long seq = (count == null ? 0L : count) + 1;
        return String.format("CUS%s-%04d", month, seq);
    }

    /** 归属人所属部门（走框架 SPI，不直接依赖 mod-system）；数据源没装配时返回 null */
    private Long deptOfUser(Long userId) {
        if (userId == null) {
            return null;
        }
        DataScopeProvider provider = dataScopeProviderHolder == null ? null : dataScopeProviderHolder.getIfAvailable();
        return provider == null ? null : provider.deptIdOf(userId);
    }

    /** 领取/分配后同步归属部门 */
    private void updateOwnerDept(Long id, Long ownerId) {
        Long deptId = deptOfUser(ownerId);
        if (deptId == null) {
            return;
        }
        CrmCustomer patch = new CrmCustomer();
        patch.setId(id);
        patch.setDeptId(deptId);
        customerMapper.updateById(patch);
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (auth == null || !(auth.getPrincipal() instanceof Long)) ? null : (Long) auth.getPrincipal();
    }
}
