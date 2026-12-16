package com.huisong.contract.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.contract.dto.ContractQuery;
import com.huisong.contract.entity.CtContract;
import com.huisong.contract.entity.CtItem;
import com.huisong.contract.mapper.CtContractMapper;
import com.huisong.contract.mapper.CtItemMapper;
import com.huisong.contract.service.ContractService;
import com.huisong.contract.util.ContractNoGenerator;
import com.huisong.framework.datascope.DataScope;
import com.huisong.framework.datascope.DataScopeContext;
import com.huisong.framework.datascope.DataScopeHelper;
import com.huisong.workflow.dto.StartFlowCmd;
import com.huisong.workflow.service.WorkflowService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * 合同业务实现。
 *
 * 数据权限：列表/单条/写路径均吃 `@DataScope`（按 `dept_id`/`owner_id` 过滤），
 * 越权与不存在一律 404，不泄露存在性。
 *
 * 状态机：0草稿 →（提交）1审批中 →（流程通过）2已生效 →（归档）4已归档；
 * 审批驳回或撤回都回到 0草稿，合同不给「驳回态」，业务上就是要改完重提。
 *
 * @author 阿May
 * @since 2026-10-11
 */
@Service
public class ContractServiceImpl implements ContractService {

    private static final Logger log = LoggerFactory.getLogger(ContractServiceImpl.class);

    /** 合同状态：草稿/审批中/已生效/已终止/已归档 */
    private static final int STATUS_DRAFT = 0;
    private static final int STATUS_APPROVING = 1;
    private static final int STATUS_EFFECTIVE = 2;
    private static final int STATUS_ARCHIVED = 4;

    /** 流程里的业务类型标识，和事件监听器里的一致 */
    private static final String BIZ_TYPE = "contract";

    /** 列表单页上限，防止一次拉全表 */
    private static final int MAX_PAGE_SIZE = 200;

    private final CtContractMapper contractMapper;
    private final CtItemMapper itemMapper;
    private final WorkflowService workflowService;
    private final ContractNoGenerator noGenerator;

    public ContractServiceImpl(CtContractMapper contractMapper,
                               CtItemMapper itemMapper,
                               WorkflowService workflowService,
                               ContractNoGenerator noGenerator) {
        this.contractMapper = contractMapper;
        this.itemMapper = itemMapper;
        this.workflowService = workflowService;
        this.noGenerator = noGenerator;
    }

    @Override
    @DataScope(deptColumn = "dept_id", userColumn = "owner_id")
    public PageResult<CtContract> pageContracts(ContractQuery query) {
        // 金额区间前端可能只传一端，这里兜底成开区间，别让 SQL 拼出 0~0
        if (query.getMinAmount() == null && query.getMaxAmount() != null) {
            query.setMinAmount(BigDecimal.ZERO);
        }
        // 页码/页长先归一：负数、0、超大的值都别丢给 SQL
        int pageNum = query.getPageNum() == null || query.getPageNum() < 1 ? 1 : query.getPageNum();
        int pageSize = query.getPageSize() == null || query.getPageSize() < 1 ? 10 : query.getPageSize();
        if (pageSize > MAX_PAGE_SIZE) {
            pageSize = MAX_PAGE_SIZE;
        }
        query.setPageNum(pageNum);
        query.setPageSize(pageSize);
        // 偏移量在 Java 侧算好再传（MySQL 的 OFFSET 不接受算术表达式）
        long offset = (long) (pageNum - 1) * pageSize;
        // 数据权限片段由切面在进入本方法前写入 ThreadLocal，这里取出来传给 XML
        // （XML 用 ${} 拼接：片段只含框架生成的库内 ID，不含任何前端入参）
        String dataScope = DataScopeContext.get();
        long total = contractMapper.countContract(query, dataScope);
        List<CtContract> rows = total == 0 ? List.of()
                : contractMapper.selectContractPage(query, dataScope, offset);
        return PageResult.of(total, query.getPageNum(), query.getPageSize(), rows);
    }

    @Override
    @DataScope(deptColumn = "dept_id", userColumn = "owner_id")
    public CtContract getDetail(Long id) {
        // 单条读写同样吃数据范围：越权与不存在一律 404，不泄露「这条存在」
        LambdaQueryWrapper<CtContract> wrapper = new LambdaQueryWrapper<CtContract>()
                .eq(CtContract::getId, id);
        DataScopeHelper.apply(wrapper);
        CtContract contract = contractMapper.selectOne(wrapper);
        if (contract == null) {
            throw new BizException(404, "合同不存在或已删除");
        }
        return contract;
    }

    @Override
    @DataScope(deptColumn = "dept_id", userColumn = "owner_id")
    public List<CtItem> listItems(Long contractId) {
        // 明细挂在合同下，本身没有 dept_id/owner_id 列，越权判定要回落到「合同」这一层：
        // 先走一遍 getDetail（同一数据范围，越权/不存在都 404），再取明细——
        // 否则光查 yc_ct_item 会把任意合同的明细漏给只持 query 权限的人。
        getDetail(contractId);
        return itemMapper.selectList(new LambdaQueryWrapper<CtItem>()
                .eq(CtItem::getContractId, contractId)
                .orderByAsc(CtItem::getSort)
                .orderByAsc(CtItem::getId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataScope(deptColumn = "dept_id", userColumn = "owner_id")
    public void saveItems(Long contractId, List<CtItem> items) {
        CtContract db = getDetail(contractId);
        if (db.getStatus() != STATUS_DRAFT) {
            throw new BizException(409, "合同已提交审批，不能改明细");
        }
        replaceItems(contractId, items);
        CtContract patch = new CtContract();
        patch.setId(contractId);
        patch.setAmount(sumOf(items));
        contractMapper.updateById(patch);
        log.info("合同明细已更新 contractId={} 行数={} 金额={}", contractId,
                items == null ? 0 : items.size(), patch.getAmount());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(CtContract contract, List<CtItem> items) {
        contract.setContractNo(noGenerator.next(contract.getCategory()));
        contract.setStatus(STATUS_DRAFT);
        if (contract.getAmount() == null) {
            contract.setAmount(BigDecimal.ZERO);
        }
        contractMapper.insert(contract);
        if (items != null && !items.isEmpty()) {
            // 主表金额以明细合计为准，防止两边不一致
            contract.setAmount(sumOf(items));
            contractMapper.updateById(contract);
            replaceItems(contract.getId(), items);
        }
        log.info("新建合同 id={} no={} 金额={}", contract.getId(), contract.getContractNo(), contract.getAmount());
        return contract.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataScope(deptColumn = "dept_id", userColumn = "owner_id")
    public void update(CtContract contract, List<CtItem> items) {
        CtContract db = getDetail(contract.getId());
        // 只有草稿能改；审批中改动会导致和审批里的金额对不上
        if (db.getStatus() != STATUS_DRAFT) {
            throw new BizException(409, "合同已提交审批，不能修改");
        }
        // 编号、状态不给前端改
        contract.setContractNo(null);
        contract.setStatus(null);
        if (items != null) {
            replaceItems(contract.getId(), items);
            contract.setAmount(sumOf(items));
        }
        contractMapper.updateById(contract);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataScope(deptColumn = "dept_id", userColumn = "owner_id")
    public void submit(Long id, String flowKey) {
        CtContract db = getDetail(id);
        if (db.getStatus() != STATUS_DRAFT) {
            throw new BizException(409, "仅草稿状态可提交审批");
        }
        StartFlowCmd cmd = new StartFlowCmd();
        cmd.setFlowKey(flowKey);
        cmd.setBizType(BIZ_TYPE);
        cmd.setBizId(id);
        cmd.setTitle(db.getContractName());
        // 金额作为流程变量，用于分级审批（>20w 要总经理）
        cmd.getVariables().put("amount", db.getAmount());
        workflowService.start(cmd);
        db.setStatus(STATUS_APPROVING);
        contractMapper.updateById(db);
        log.info("合同提交审批 no={} flow={}", db.getContractNo(), flowKey);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataScope(deptColumn = "dept_id", userColumn = "owner_id")
    public void revoke(Long id) {
        CtContract db = getDetail(id);
        if (db.getStatus() != STATUS_APPROVING) {
            throw new BizException(409, "仅审批中的合同可撤回");
        }
        // 合同表没有 instance_id 字段（M1 基线如此），按 bizType+bizId 反查流程来撤
        workflowService.revokeByBiz(BIZ_TYPE, id);
        db.setStatus(STATUS_DRAFT);
        contractMapper.updateById(db);
        log.info("合同撤回 no={}", db.getContractNo());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataScope(deptColumn = "dept_id", userColumn = "owner_id")
    public void archive(Long id) {
        CtContract db = getDetail(id);
        if (db.getStatus() != STATUS_EFFECTIVE) {
            throw new BizException(409, "仅已生效合同可归档");
        }
        db.setStatus(STATUS_ARCHIVED);
        contractMapper.updateById(db);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleFlowResult(Long bizId, boolean pass) {
        CtContract db = contractMapper.selectById(bizId);
        if (db == null) {
            log.warn("流程回调找不到合同 bizId={}", bizId);
            return;
        }
        // 只认审批中的单子，重复回调按幂等处理
        if (db.getStatus() != STATUS_APPROVING) {
            return;
        }
        db.setStatus(pass ? STATUS_EFFECTIVE : STATUS_DRAFT);
        contractMapper.updateById(db);
        log.info("合同流程结束 no={} 结果={}", db.getContractNo(), pass ? "生效" : "退回草稿");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataScope(deptColumn = "dept_id", userColumn = "owner_id")
    public void delete(Long id) {
        CtContract db = getDetail(id);
        if (db.getStatus() != STATUS_DRAFT) {
            throw new BizException(409, "仅草稿可删除，已流转的合同请走终止");
        }
        itemMapper.delete(new LambdaQueryWrapper<CtItem>().eq(CtItem::getContractId, id));
        contractMapper.deleteById(id);
    }

    /**
     * 明细整体替换：先清后插。明细行数不多（一般个位数），不用做增量比对。
     */
    private void replaceItems(Long contractId, List<CtItem> items) {
        itemMapper.delete(new LambdaQueryWrapper<CtItem>().eq(CtItem::getContractId, contractId));
        if (items == null || items.isEmpty()) {
            return;
        }
        int sort = 0;
        for (CtItem item : items) {
            if (item.getQty() == null || item.getPrice() == null) {
                throw new BizException(400, "明细的数量和单价不能为空");
            }
            // 行金额服务端重算，前端传来的不可信（有人改过前端参数）
            item.setAmount(item.getQty().multiply(item.getPrice()).setScale(2, RoundingMode.HALF_UP));
            item.setId(null);
            item.setContractId(contractId);
            item.setSort(sort++);
            itemMapper.insert(item);
        }
    }

    private BigDecimal sumOf(List<CtItem> items) {
        BigDecimal total = BigDecimal.ZERO;
        if (items == null) {
            return total;
        }
        for (CtItem item : items) {
            if (item.getQty() == null || item.getPrice() == null) {
                throw new BizException(400, "明细的数量和单价不能为空");
            }
            total = total.add(item.getQty().multiply(item.getPrice()));
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }
}
