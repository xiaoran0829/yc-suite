package com.huisong.contract.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.contract.dto.ContractQuery;
import com.huisong.contract.entity.CtContract;
import com.huisong.contract.entity.CtItem;
import com.huisong.contract.service.ContractService;
import org.springframework.security.access.prepost.PreAuthorize;
import com.huisong.framework.log.OperLog;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 合同管理接口。
 *
 * controller 只做参数接转，业务全在 service，别在这写 if 业务判断。
 *
 * @author 阿May
 * @since 2026-10-12
 */
@RestController
@RequestMapping("/api/v1/ct/contracts")
public class ContractController {

    private final ContractService contractService;

    public ContractController(ContractService contractService) {
        this.contractService = contractService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('ct:contract:list')")
    public R<PageResult<CtContract>> page(ContractQuery query) {
        return R.ok(contractService.pageContracts(query));
    }

    /**
     * 合同台账导出（CSV，Excel 可直接打开）。
     *
     * <p>导出条件与列表一致（同一 {@link ContractQuery}），只是不分页；
     * 上限 5000 行，超出请缩小筛选范围——避免一次拉全表打满内存。</p>
     */
    @GetMapping("/export")
    @PreAuthorize("@ss.hasPermi('ct:contract:list')")
    public void export(ContractQuery query, jakarta.servlet.http.HttpServletResponse response)
            throws java.io.IOException {
        query.setPageNum(1);
        query.setPageSize(5000);
        java.util.List<com.huisong.contract.entity.CtContract> rows =
                contractService.pageContracts(query).getRows();
        java.util.List<String> headers = java.util.List.of(
                "合同编号", "合同名称", "对方单位", "类别", "金额(元)", "状态", "签署日期", "到期日期");
        java.util.List<java.util.List<Object>> data = new java.util.ArrayList<>(rows.size());
        for (com.huisong.contract.entity.CtContract c : rows) {
            data.add(java.util.Arrays.asList(
                    c.getContractNo(), c.getContractName(), c.getCustomerName(),
                    c.getCategory(), c.getAmount(), c.getStatus(), c.getSignDate(), c.getEndDate()));
        }
        com.huisong.framework.util.CsvExportUtil.write(response,
                "合同台账-" + java.time.LocalDate.now() + ".csv", headers, data);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('ct:contract:query')")
    public R<CtContract> detail(@PathVariable Long id) {
        return R.ok(contractService.getDetail(id));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('ct:contract:add')")
    @OperLog(title = "合同台账", businessType = "新增")
    public R<Long> create(@RequestBody CtContract contract) {
        return R.ok(contractService.create(contract, null));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('ct:contract:edit')")
    public R<Void> update(@PathVariable Long id, @RequestBody CtContract contract) {
        contract.setId(id);
        contractService.update(contract, null);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('ct:contract:remove')")
    @OperLog(title = "合同台账", businessType = "删除")
    public R<Void> delete(@PathVariable Long id) {
        contractService.delete(id);
        return R.ok();
    }

    /**
     * 提交审批。
     * 请求体：{ "flowKey": "contract_approve" }
     */
    @PostMapping("/{id}/submit")
    @PreAuthorize("@ss.hasPermi('ct:contract:submit')")
    public R<Void> submit(@PathVariable Long id, @RequestBody Map<String, String> body) {
        // flowKey 没传就用默认的合同审批流，前端列表页图省事常不传
        String flowKey = body.getOrDefault("flowKey", "contract_approve");
        contractService.submit(id, flowKey);
        return R.ok();
    }

    @PostMapping("/{id}/archive")
    @PreAuthorize("@ss.hasPermi('ct:contract:archive')")
    public R<Void> archive(@PathVariable Long id) {
        contractService.archive(id);
        return R.ok();
    }

    /** 撤回：审批中的合同退回草稿 */
    @PostMapping("/{id}/revoke")
    @PreAuthorize("@ss.hasPermi('ct:contract:submit')")
    public R<Void> revoke(@PathVariable Long id) {
        contractService.revoke(id);
        return R.ok();
    }

    /** 合同明细 */
    @GetMapping("/{id}/items")
    @PreAuthorize("@ss.hasPermi('ct:contract:query')")
    public R<List<CtItem>> items(@PathVariable Long id) {
        return R.ok(contractService.listItems(id));
    }

    /** 覆盖式保存明细，金额由后端按明细重算 */
    @PutMapping("/{id}/items")
    @PreAuthorize("@ss.hasPermi('ct:contract:edit')")
    public R<Void> saveItems(@PathVariable Long id, @RequestBody List<CtItem> items) {
        contractService.saveItems(id, items);
        return R.ok();
    }
}
