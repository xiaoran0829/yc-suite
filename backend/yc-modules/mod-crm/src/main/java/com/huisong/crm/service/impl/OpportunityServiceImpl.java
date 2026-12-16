package com.huisong.crm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.crm.dto.OpportunityQuery;
import com.huisong.crm.entity.CrmOpportunity;
import com.huisong.crm.mapper.CrmCustomerMapper;
import com.huisong.crm.mapper.CrmOpportunityMapper;
import com.huisong.crm.service.OpportunityService;
import com.huisong.framework.datascope.DataScope;
import com.huisong.framework.datascope.DataScopeHelper;
import com.huisong.framework.datascope.DataScopeProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;

/**
 * 商机业务实现。
 *
 * 数据权限：列表/单条/写路径均吃 `@DataScope`（`dept_id`/`owner_id`）；
 * 读取类越权与不存在一律 404（不泄露存在性），动作类越权 403。
 *
 * @author 小林
 * @since 2026-10-24
 */
@Service
public class OpportunityServiceImpl implements OpportunityService {

    private static final Logger log = LoggerFactory.getLogger(OpportunityServiceImpl.class);

    private static final DateTimeFormatter NO_MONTH = DateTimeFormatter.ofPattern("yyyyMM");

    private static final int STAGE_LOST = -1;
    private static final int STAGE_WON = 5;

    /** 漏斗允许的阶段值 */
    private static final List<Integer> STAGES = Arrays.asList(-1, 0, 1, 2, 3, 4, 5);

    private final CrmOpportunityMapper opportunityMapper;
    private final CrmCustomerMapper customerMapper;
    private final ObjectProvider<DataScopeProvider> dataScopeProviderHolder;

    public OpportunityServiceImpl(CrmOpportunityMapper opportunityMapper, CrmCustomerMapper customerMapper,
                                  ObjectProvider<DataScopeProvider> dataScopeProviderHolder) {
        this.opportunityMapper = opportunityMapper;
        this.customerMapper = customerMapper;
        this.dataScopeProviderHolder = dataScopeProviderHolder;
    }

    @Override
    @DataScope(deptColumn = "dept_id", userColumn = "owner_id")
    public PageResult<CrmOpportunity> page(OpportunityQuery query) {
        LambdaQueryWrapper<CrmOpportunity> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.and(w -> w.like(CrmOpportunity::getOppName, query.getKeyword())
                    .or().like(CrmOpportunity::getOppNo, query.getKeyword()));
        }
        if (query.getCustomerId() != null) {
            wrapper.eq(CrmOpportunity::getCustomerId, query.getCustomerId());
        }
        if (query.getStage() != null) {
            wrapper.eq(CrmOpportunity::getStage, query.getStage());
        }
        if (query.getOwnerId() != null) {
            wrapper.eq(CrmOpportunity::getOwnerId, query.getOwnerId());
        }
        // 数据权限片段由切面在进入本方法前写入 ThreadLocal，这里注入（只含库内 ID，安全）
        DataScopeHelper.apply(wrapper);
        wrapper.orderByDesc(CrmOpportunity::getCreateTime);
        Page<CrmOpportunity> page = opportunityMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        return PageResult.of(page.getTotal(), query.getPageNum(), query.getPageSize(), page.getRecords());
    }

    @Override
    @DataScope(deptColumn = "dept_id", userColumn = "owner_id")
    public CrmOpportunity getDetail(Long id) {
        // 单条读取吃数据范围：越权与不存在一律 404，不泄露「这条存在」
        LambdaQueryWrapper<CrmOpportunity> wrapper = new LambdaQueryWrapper<CrmOpportunity>()
                .eq(CrmOpportunity::getId, id);
        DataScopeHelper.apply(wrapper);
        CrmOpportunity opp = opportunityMapper.selectOne(wrapper);
        if (opp == null) {
            throw new BizException(404, "商机不存在或已删除");
        }
        return opp;
    }

    /**
     * 写路径加载：不存在 → 404；存在但不属当前用户数据范围 → 403（动作类不泄露存在性用 404 还是 403
     * 按 产品负责人 统一口径：动作类越权 = 403，且不落写 SQL）。
     */
    private CrmOpportunity loadForWrite(Long id) {
        CrmOpportunity db = opportunityMapper.selectById(id);
        if (db == null) {
            throw new BizException(404, "商机不存在或已删除");
        }
        LambdaQueryWrapper<CrmOpportunity> wrapper = new LambdaQueryWrapper<CrmOpportunity>()
                .eq(CrmOpportunity::getId, id);
        DataScopeHelper.apply(wrapper);
        Long visible = opportunityMapper.selectCount(wrapper);
        if (visible == null || visible == 0) {
            throw new BizException(403, "无权操作该商机");
        }
        return db;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(CrmOpportunity opportunity) {
        if (!StringUtils.hasText(opportunity.getOppName())) {
            throw new BizException(400, "商机名称不能为空");
        }
        if (opportunity.getCustomerId() == null) {
            throw new BizException(400, "商机必须挂在客户下");
        }
        if (customerMapper.selectById(opportunity.getCustomerId()) == null) {
            throw new BizException(404, "关联的客户不存在");
        }
        if (opportunity.getAmount() != null && opportunity.getAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException(400, "预计金额不能为负");
        }
        checkWinRate(opportunity.getWinRate());
        opportunity.setOppNo(nextOppNo());
        if (opportunity.getStage() == null) {
            opportunity.setStage(0);
        }
        if (opportunity.getAmount() == null) {
            opportunity.setAmount(BigDecimal.ZERO);
        }
        if (opportunity.getWinRate() == null) {
            opportunity.setWinRate(10);
        }
        if (opportunity.getOwnerId() == null) {
            opportunity.setOwnerId(currentUserId());
        }
        // 写路径同步落 dept_id：按归属人部门写入（归属人无部门或为空 → 保持 null）
        opportunity.setDeptId(deptIdOf(opportunity.getOwnerId()));
        opportunity.setId(null);
        opportunityMapper.insert(opportunity);
        log.info("新建商机 id={} no={} name={} 客户={}", opportunity.getId(), opportunity.getOppNo(),
                opportunity.getOppName(), opportunity.getCustomerId());
        return opportunity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataScope(deptColumn = "dept_id", userColumn = "owner_id")
    public void update(CrmOpportunity opportunity) {
        loadForWrite(opportunity.getId());
        checkWinRate(opportunity.getWinRate());
        if (opportunity.getAmount() != null && opportunity.getAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException(400, "预计金额不能为负");
        }
        // 编号和阶段不给普通编辑改，阶段走 changeStage 固定口径
        opportunity.setOppNo(null);
        opportunity.setStage(null);
        // 变更归属人时同步 dept_id；未传归属人则不动（updateById 忽略 null）
        if (opportunity.getOwnerId() != null) {
            opportunity.setDeptId(deptIdOf(opportunity.getOwnerId()));
        }
        opportunityMapper.updateById(opportunity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataScope(deptColumn = "dept_id", userColumn = "owner_id")
    public void changeStage(Long id, Integer stage, Integer winRate) {
        CrmOpportunity db = loadForWrite(id);
        if (stage == null || !STAGES.contains(stage)) {
            throw new BizException(400, "非法的商机阶段");
        }
        // 已赢单是终态：业绩已锁，不允许再改阶段（否则 winRate 会停在 100 与 stage 自相矛盾，漏斗统计失真）
        if (db.getStage() != null && db.getStage() == STAGE_WON) {
            throw new BizException(409, "已赢单的商机是终态，不能改阶段；如需重开请新建商机");
        }
        CrmOpportunity patch = new CrmOpportunity();
        patch.setId(id);
        patch.setStage(stage);
        if (stage == STAGE_WON) {
            patch.setWinRate(100);
        } else if (stage == STAGE_LOST) {
            patch.setWinRate(0);
        } else if (winRate != null) {
            checkWinRate(winRate);
            patch.setWinRate(winRate);
        }
        opportunityMapper.updateById(patch);
        log.info("商机阶段变更 no={} {} -> {}", db.getOppNo(), db.getStage(), stage);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataScope(deptColumn = "dept_id", userColumn = "owner_id")
    public void delete(Long id) {
        CrmOpportunity db = loadForWrite(id);
        if (db.getStage() != null && db.getStage() == STAGE_WON) {
            throw new BizException(409, "已赢单的商机不能删除，留着做业绩统计");
        }
        opportunityMapper.deleteById(id);
        log.info("删除商机 id={} no={}", db.getId(), db.getOppNo());
    }

    private void checkWinRate(Integer winRate) {
        if (winRate != null && (winRate < 0 || winRate > 100)) {
            throw new BizException(400, "赢单率须在 0~100 之间");
        }
    }

    private String nextOppNo() {
        String month = LocalDateTime.now().format(NO_MONTH);
        Long count = opportunityMapper.selectCount(
                new LambdaQueryWrapper<CrmOpportunity>().likeRight(CrmOpportunity::getOppNo, "OPP" + month));
        long seq = (count == null ? 0L : count) + 1;
        return String.format("OPP%s-%04d", month, seq);
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (auth == null || !(auth.getPrincipal() instanceof Long)) ? null : (Long) auth.getPrincipal();
    }

    /** 归属人部门；数据源未装配 / 归属人为空 → null（保守：不臆造部门） */
    private Long deptIdOf(Long ownerId) {
        if (ownerId == null) {
            return null;
        }
        DataScopeProvider provider = dataScopeProviderHolder == null ? null : dataScopeProviderHolder.getIfAvailable();
        return provider == null ? null : provider.deptIdOf(ownerId);
    }
}
