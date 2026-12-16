package com.huisong.contract.service;

import com.huisong.common.core.PageResult;
import com.huisong.contract.dto.ContractQuery;
import com.huisong.contract.entity.CtContract;
import com.huisong.contract.entity.CtItem;

import java.util.List;

/**
 * 合同业务接口。
 *
 * 跨模块只依赖本接口（见架构文档「模块化单体」约束），
 * 不要把 CtContractMapper 暴露给别的模块。
 *
 * @author 阿May
 * @since 2026-10-11
 */
public interface ContractService {

    PageResult<CtContract> pageContracts(ContractQuery query);

    /** 详情：主表 + 明细 */
    CtContract getDetail(Long id);

    /** 取合同的明细行 */
    List<CtItem> listItems(Long contractId);

    /** 覆盖式保存明细，并按明细重算主表金额（仅草稿） */
    void saveItems(Long contractId, List<CtItem> items);

    /** 新增（草稿） */
    Long create(CtContract contract, List<CtItem> items);

    /** 修改，仅草稿可改 */
    void update(CtContract contract, List<CtItem> items);

    /** 提交审批：创建流程实例，状态转「审批中」 */
    void submit(Long id, String flowKey);

    /** 撤回：审批中的合同退回草稿，同时把流程实例撤掉 */
    void revoke(Long id);

    /** 归档：仅「已生效」合同可归档 */
    void archive(Long id);

    /** 流程结束回调：通过转已生效，驳回退回草稿让人改完重提 */
    void handleFlowResult(Long bizId, boolean pass);

    void delete(Long id);
}
