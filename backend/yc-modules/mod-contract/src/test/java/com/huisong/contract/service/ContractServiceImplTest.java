package com.huisong.contract.service;

import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.contract.dto.ContractQuery;
import com.huisong.contract.entity.CtContract;
import com.huisong.contract.entity.CtItem;
import com.huisong.contract.mapper.CtContractMapper;
import com.huisong.contract.mapper.CtItemMapper;
import com.huisong.contract.service.impl.ContractServiceImpl;
import com.huisong.contract.util.ContractNoGenerator;
import com.huisong.framework.datascope.DataScopeContext;
import com.huisong.workflow.service.WorkflowService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 合同服务单元测试。
 *
 * 重点覆盖状态机：非草稿不能改、非已生效不能归档、驳回/撤回都回草稿。
 *
 * @author 阿May
 * @since 2026-10-13
 */
class ContractServiceImplTest {

    private CtContractMapper contractMapper;
    private CtItemMapper itemMapper;
    private WorkflowService workflowService;
    private ContractNoGenerator noGenerator;
    private ContractServiceImpl service;

    @BeforeEach
    void setUp() {
        contractMapper = Mockito.mock(CtContractMapper.class);
        itemMapper = Mockito.mock(CtItemMapper.class);
        workflowService = Mockito.mock(WorkflowService.class);
        noGenerator = Mockito.mock(ContractNoGenerator.class);
        service = new ContractServiceImpl(contractMapper, itemMapper, workflowService, noGenerator);
    }

    @Test
    @DisplayName("新建合同：明细金额服务端重算，主表金额=明细合计")
    void create_recalcAmountFromItems() {
        when(noGenerator.next("sale")).thenReturn("CT202610-0001");
        CtContract contract = new CtContract();
        contract.setCategory("sale");
        CtItem a = item("1000.00", "2");
        CtItem b = item("500.50", "3");
        service.create(contract, List.of(a, b));
        // 1000*2 + 500.5*3 = 3501.5（金额保留两位小数，用 compareTo 比数值，避开 scale 差异）
        assertEquals(0, new BigDecimal("3501.50").compareTo(contract.getAmount()));
        verify(itemMapper, Mockito.times(2)).insert(any(CtItem.class));
    }

    @Test
    @DisplayName("新建合同：明细缺数量直接拦掉，不留半截数据")
    void create_rejectItemWithoutQty() {
        when(noGenerator.next("sale")).thenReturn("CT202610-0002");
        CtContract contract = new CtContract();
        contract.setCategory("sale");
        CtItem bad = new CtItem();
        bad.setItemName("数控刀柄");
        bad.setPrice(new BigDecimal("88.00"));

        BizException ex = assertThrows(BizException.class, () -> service.create(contract, List.of(bad)));
        assertEquals(400, ex.getCode());
    }

    @Test
    @DisplayName("修改合同：非草稿状态抛业务异常")
    void update_rejectWhenNotDraft() {
        when(contractMapper.selectOne(any())).thenReturn(contract(9L, 1));

        CtContract param = new CtContract();
        param.setId(9L);
        BizException ex = assertThrows(BizException.class, () -> service.update(param, List.of()));
        assertEquals(409, ex.getCode());
    }

    @Test
    @DisplayName("保存明细：审批中的合同不给改")
    void saveItems_rejectWhenApproving() {
        when(contractMapper.selectOne(any())).thenReturn(contract(9L, 1));

        BizException ex = assertThrows(BizException.class, () -> service.saveItems(9L, List.of()));
        assertEquals(409, ex.getCode());
        verify(itemMapper, never()).insert(any(CtItem.class));
    }

    @Test
    @DisplayName("提交审批：非草稿重复提交拦掉")
    void submit_rejectWhenNotDraft() {
        when(contractMapper.selectOne(any())).thenReturn(contract(9L, 2));

        BizException ex = assertThrows(BizException.class, () -> service.submit(9L, "contract_approve"));
        assertEquals(409, ex.getCode());
        verify(workflowService, never()).start(any());
    }

    @Test
    @DisplayName("撤回：状态回草稿，同时按业务单号撤销流程实例")
    void revoke_flowBackToDraft() {
        CtContract db = contract(9L, 1);
        when(contractMapper.selectOne(any())).thenReturn(db);

        service.revoke(9L);

        assertEquals(0, db.getStatus());
        verify(workflowService).revokeByBiz("contract", 9L);
    }

    @Test
    @DisplayName("流程回调：通过转已生效")
    void handleFlowResult_pass() {
        CtContract db = contract(9L, 1);
        when(contractMapper.selectById(9L)).thenReturn(db);

        service.handleFlowResult(9L, true);

        assertEquals(2, db.getStatus());
    }

    @Test
    @DisplayName("流程回调：驳回退回草稿，让人改完重提")
    void handleFlowResult_reject() {
        CtContract db = contract(9L, 1);
        when(contractMapper.selectById(9L)).thenReturn(db);

        service.handleFlowResult(9L, false);

        assertEquals(0, db.getStatus());
    }

    @Test
    @DisplayName("合同列表：OFFSET 在 Java 侧算好传参（MySQL 的 OFFSET 不接受算术表达式）")
    void pageContracts_passesOffsetForPage2() {
        ContractQuery query = new ContractQuery();
        query.setPageNum(2);
        query.setPageSize(10);
        when(contractMapper.countContract(any(), any())).thenReturn(25L);
        when(contractMapper.selectContractPage(any(), any(), org.mockito.ArgumentMatchers.anyLong()))
                .thenReturn(List.of());

        PageResult<CtContract> result = service.pageContracts(query);

        assertEquals(25L, result.getTotal());
        // 第 2 页、每页 10 → 偏移量必须是 10（不是 10*1 这种表达式丢给 SQL）
        verify(contractMapper).selectContractPage(query, null, 10L);
    }

    @Test
    @DisplayName("合同列表：页码/页长非法值归一（负数→第1页、超大→上限 200）")
    void pageContracts_normalizesPaging() {
        ContractQuery query = new ContractQuery();
        query.setPageNum(0);
        query.setPageSize(99999);
        when(contractMapper.countContract(any(), any())).thenReturn(1L);
        when(contractMapper.selectContractPage(any(), any(), org.mockito.ArgumentMatchers.anyLong()))
                .thenReturn(List.of());

        service.pageContracts(query);

        assertEquals(1, query.getPageNum());
        assertEquals(200, query.getPageSize());
        verify(contractMapper).selectContractPage(query, null, 0L);
    }

    @Test
    @DisplayName("合同列表：总数为 0 时不打列表 SQL（省一次空查）")
    void pageContracts_skipsQueryWhenEmpty() {
        ContractQuery query = new ContractQuery();
        when(contractMapper.countContract(any(), any())).thenReturn(0L);

        PageResult<CtContract> result = service.pageContracts(query);

        assertEquals(0L, result.getTotal());
        assertEquals(0, result.getRows().size());
        verify(contractMapper, never()).selectContractPage(any(), any(), org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    @DisplayName("归档：非已生效状态抛业务异常")
    void archive_rejectWhenNotEffective() {
        when(contractMapper.selectOne(any())).thenReturn(contract(9L, 0));

        assertThrows(BizException.class, () -> service.archive(9L));
    }

    private CtContract contract(Long id, int status) {
        CtContract c = new CtContract();
        c.setId(id);
        c.setContractNo("CT202610-0001");
        c.setContractName("华驰机械产线设备采购合同");
        c.setCategory("sale");
        c.setAmount(new BigDecimal("3501.50"));
        c.setStatus(status);
        return c;
    }

    private CtItem item(String price, String qty) {
        CtItem i = new CtItem();
        i.setPrice(new BigDecimal(price));
        i.setQty(new BigDecimal(qty));
        return i;
    }

    // ---------- 数据权限（R1 补测：合同列表/单条必须吃 @DataScope） ----------

    @Test
    @DisplayName("列表：数据范围片段透传给 count 与 page（脱敏后仍按范围过滤）")
    void page_appliesDataScopeFragment() {
        String fragment = " (dept_id = 3 OR owner_id = 9005)";
        DataScopeContext.set(fragment);
        try {
            when(contractMapper.countContract(any(), anyString())).thenReturn(1L);
            when(contractMapper.selectContractPage(any(), anyString(), anyLong()))
                    .thenReturn(List.of(new CtContract()));
            ContractQuery query = new ContractQuery();
            query.setPageNum(2);
            query.setPageSize(10);

            PageResult<CtContract> result = service.pageContracts(query);

            assertEquals(1L, result.getTotal());
            verify(contractMapper).countContract(any(), eq(fragment));
            // 偏移量 Java 侧算好：(2-1)*10 = 10，不能出现 SQL 里的算术表达式
            verify(contractMapper).selectContractPage(any(), eq(fragment), eq(10L));
        } finally {
            DataScopeContext.clear();
        }
    }

    @Test
    @DisplayName("列表：拒绝档位 ' 1 = 0' 原样下发（取不到范围=看不到，不是全量）")
    void page_deniesWhenScopeIsDenyFragment() {
        DataScopeContext.set(" 1 = 0");
        try {
            when(contractMapper.countContract(any(), anyString())).thenReturn(0L);
            service.pageContracts(new ContractQuery());
            verify(contractMapper).countContract(any(), eq(" 1 = 0"));
            verify(contractMapper, never()).selectContractPage(any(), anyString(), anyLong());
        } finally {
            DataScopeContext.clear();
        }
    }

    @Test
    @DisplayName("单条：越权与不存在一律 404（不泄露存在性）")
    void getDetail_outOfScopeIs404() {
        DataScopeContext.set(" 1 = 0");
        try {
            when(contractMapper.selectOne(any())).thenReturn(null);
            BizException ex = assertThrows(BizException.class, () -> service.getDetail(88L));
            assertEquals(404, ex.getCode());
        } finally {
            DataScopeContext.clear();
        }
    }

    @Test
    @DisplayName("单条：范围内可正常读出")
    void getDetail_inScopeOk() {
        DataScopeContext.set(" owner_id = 9005");
        try {
            CtContract c = new CtContract();
            c.setId(88L);
            when(contractMapper.selectOne(any())).thenReturn(c);
            assertEquals(88L, service.getDetail(88L).getId());
        } finally {
            DataScopeContext.clear();
        }
    }

    @Test
    @DisplayName("明细：越权读他人合同明细 → 404，且一条明细 SQL 都不打")
    void listItems_outOfScopeIs404() {
        DataScopeContext.set(" 1 = 0");
        try {
            when(contractMapper.selectOne(any())).thenReturn(null);
            BizException ex = assertThrows(BizException.class, () -> service.listItems(88L));
            assertEquals(404, ex.getCode());
            // 关键：越权时不查明细，避免明细被带出去
            verify(itemMapper, never()).selectList(any());
        } finally {
            DataScopeContext.clear();
        }
    }

    @Test
    @DisplayName("明细：范围内正常返回明细")
    void listItems_inScopeOk() {
        DataScopeContext.set(" owner_id = 9005");
        try {
            CtContract c = new CtContract();
            c.setId(88L);
            when(contractMapper.selectOne(any())).thenReturn(c);
            CtItem i = new CtItem();
            when(itemMapper.selectList(any())).thenReturn(List.of(i));
            assertEquals(1, service.listItems(88L).size());
            verify(itemMapper).selectList(any());
        } finally {
            DataScopeContext.clear();
        }
    }
}
