package com.huisong.erp.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huisong.erp.dto.PurchaseSummaryRow;
import com.huisong.erp.dto.StockTurnoverRow;
import com.huisong.erp.entity.ErpMaterial;
import com.huisong.erp.entity.ErpPurchase;
import com.huisong.erp.entity.ErpPurchaseItem;
import com.huisong.erp.entity.ErpStock;
import com.huisong.erp.entity.ErpStockTxn;
import com.huisong.erp.entity.ErpSupplier;
import com.huisong.erp.mapper.ErpMaterialMapper;
import com.huisong.erp.mapper.ErpPurchaseItemMapper;
import com.huisong.erp.mapper.ErpPurchaseMapper;
import com.huisong.erp.mapper.ErpStockMapper;
import com.huisong.erp.mapper.ErpStockTxnMapper;
import com.huisong.erp.mapper.ErpSupplierMapper;
import com.huisong.erp.mapper.ErpSalesMapper;
import com.huisong.erp.mapper.ErpSalesItemMapper;
import com.huisong.erp.entity.ErpSales;
import com.huisong.erp.entity.ErpSalesItem;
import com.huisong.crm.entity.CrmCustomer;
import com.huisong.crm.mapper.CrmCustomerMapper;
import com.huisong.erp.dto.FinanceRow;
import com.huisong.erp.service.ErpReportService;
import com.huisong.erp.service.ErpPaymentService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 进销存报表实现。
 *
 * <p>数据量在「单机几百到几千单」量级，用内存聚合而不是 SQL 大查询：
 * 逻辑看得见、改得快，真要上十万单再换成 SQL 聚合 + 索引。</p>
 *
 * @author 技术线
 * @since 2026-12-10
 */
@Service
public class ErpReportServiceImpl implements ErpReportService {

    private static final int ST_CANCELED = 4;
    /** 销售单已完成 */
    private static final int SALES_DONE = 3;
    private static final int TXN_IN = 1;
    private static final int TXN_OUT = 2;

    private final ErpPurchaseMapper purchaseMapper;
    private final ErpPurchaseItemMapper itemMapper;
    private final ErpSupplierMapper supplierMapper;
    private final ErpStockMapper stockMapper;
    private final ErpStockTxnMapper txnMapper;
    private final ErpMaterialMapper materialMapper;
    private final ErpSalesMapper salesMapper;
    private final ErpSalesItemMapper salesItemMapper;
    private final CrmCustomerMapper customerMapper;
    private final ErpPaymentService paymentService;

    public ErpReportServiceImpl(ErpPurchaseMapper purchaseMapper, ErpPurchaseItemMapper itemMapper,
                                ErpSupplierMapper supplierMapper, ErpStockMapper stockMapper,
                                ErpStockTxnMapper txnMapper, ErpMaterialMapper materialMapper,
                                ErpSalesMapper salesMapper, ErpSalesItemMapper salesItemMapper,
                                CrmCustomerMapper customerMapper, ErpPaymentService paymentService) {
        this.purchaseMapper = purchaseMapper;
        this.itemMapper = itemMapper;
        this.supplierMapper = supplierMapper;
        this.stockMapper = stockMapper;
        this.txnMapper = txnMapper;
        this.materialMapper = materialMapper;
        this.salesMapper = salesMapper;
        this.salesItemMapper = salesItemMapper;
        this.customerMapper = customerMapper;
        this.paymentService = paymentService;
    }

    @Override
    public List<PurchaseSummaryRow> purchaseSummary(LocalDate from, LocalDate to) {
        LambdaQueryWrapper<ErpPurchase> w = new LambdaQueryWrapper<ErpPurchase>()
                .ne(ErpPurchase::getStatus, ST_CANCELED);
        if (from != null) {
            w.ge(ErpPurchase::getOrderDate, from);
        }
        if (to != null) {
            w.le(ErpPurchase::getOrderDate, to);
        }
        List<ErpPurchase> purchases = purchaseMapper.selectList(w);
        if (purchases.isEmpty()) {
            return List.of();
        }

        List<Long> pids = purchases.stream().map(ErpPurchase::getId).collect(Collectors.toList());
        List<ErpPurchaseItem> items = itemMapper.selectList(new LambdaQueryWrapper<ErpPurchaseItem>()
                .in(ErpPurchaseItem::getPurchaseId, pids));
        Map<Long, List<ErpPurchaseItem>> itemsByPurchase = items.stream()
                .collect(Collectors.groupingBy(ErpPurchaseItem::getPurchaseId));

        Map<Long, PurchaseSummaryRow> map = new LinkedHashMap<>();
        for (ErpPurchase p : purchases) {
            PurchaseSummaryRow row = map.computeIfAbsent(p.getSupplierId(), k -> {
                PurchaseSummaryRow r = new PurchaseSummaryRow();
                r.setSupplierId(k);
                return r;
            });
            row.setDocCount(row.getDocCount() + 1);
            BigDecimal total = nz(p.getTotalAmount());
            row.setTotalAmount(row.getTotalAmount().add(total));

            BigDecimal receivedAmount = BigDecimal.ZERO;
            for (ErpPurchaseItem it : itemsByPurchase.getOrDefault(p.getId(), List.of())) {
                BigDecimal got = nz(it.getReceivedQty());
                if (got.signum() > 0) {
                    receivedAmount = receivedAmount.add(got.multiply(nz(it.getPrice())));
                }
            }
            // 金额统一保留 2 位，避免前端拿到 3250.000000 这种脏数据
            row.setReceivedAmount(row.getReceivedAmount().add(receivedAmount).setScale(2, RoundingMode.HALF_UP));
            row.setPendingAmount(row.getPendingAmount().add(total.subtract(receivedAmount)).setScale(2, RoundingMode.HALF_UP));
        }

        // 补供应商名
        List<Long> sids = new ArrayList<>(map.keySet());
        Map<Long, ErpSupplier> suppliers = sids.isEmpty() ? Map.of()
                : supplierMapper.selectBatchIds(sids).stream()
                .collect(Collectors.toMap(ErpSupplier::getId, Function.identity()));
        for (PurchaseSummaryRow r : map.values()) {
            ErpSupplier s = suppliers.get(r.getSupplierId());
            r.setSupplierName(s == null ? "（供应商已删除）" : s.getSupplierName());
        }
        List<PurchaseSummaryRow> rows = new ArrayList<>(map.values());
        rows.sort((a, b) -> b.getTotalAmount().compareTo(a.getTotalAmount()));
        return rows;
    }

    @Override
    public List<StockTurnoverRow> stockTurnover(int days) {
        int d = Math.max(1, Math.min(days, 365));
        LocalDateTime since = LocalDate.now().minusDays(d).atStartOfDay();

        // 1) 期末库存（多仓合计）
        Map<Long, BigDecimal> stockByMaterial = new LinkedHashMap<>();
        for (ErpStock s : stockMapper.selectList(new LambdaQueryWrapper<>())) {
            stockByMaterial.merge(s.getMaterialId(), nz(s.getQty()), BigDecimal::add);
        }

        // 2) 期间出入库
        List<ErpStockTxn> txns = txnMapper.selectList(new LambdaQueryWrapper<ErpStockTxn>()
                .ge(ErpStockTxn::getTxnTime, since));
        Map<Long, BigDecimal> inMap = new LinkedHashMap<>();
        Map<Long, BigDecimal> outMap = new LinkedHashMap<>();
        for (ErpStockTxn t : txns) {
            if (t.getTxnType() != null && t.getTxnType() == TXN_OUT) {
                outMap.merge(t.getMaterialId(), nz(t.getQty()), BigDecimal::add);
            } else if (t.getTxnType() != null && t.getTxnType() == TXN_IN) {
                inMap.merge(t.getMaterialId(), nz(t.getQty()), BigDecimal::add);
            }
        }

        // 3) 合并物料维度（有库存或有出入库的都要出现）
        List<Long> mids = new ArrayList<>(stockByMaterial.keySet());
        for (Long id : inMap.keySet()) {
            if (!mids.contains(id)) {
                mids.add(id);
            }
        }
        for (Long id : outMap.keySet()) {
            if (!mids.contains(id)) {
                mids.add(id);
            }
        }
        if (mids.isEmpty()) {
            return List.of();
        }
        Map<Long, ErpMaterial> materials = materialMapper.selectBatchIds(mids).stream()
                .collect(Collectors.toMap(ErpMaterial::getId, Function.identity()));

        List<StockTurnoverRow> rows = new ArrayList<>();
        for (Long mid : mids) {
            ErpMaterial m = materials.get(mid);
            if (m == null) {
                continue;
            }
            StockTurnoverRow r = new StockTurnoverRow();
            r.setMaterialId(mid);
            r.setMaterialNo(m.getMaterialNo());
            r.setMaterialName(m.getMaterialName());
            r.setUnit(m.getUnit());
            BigDecimal stock = stockByMaterial.getOrDefault(mid, BigDecimal.ZERO);
            BigDecimal out = outMap.getOrDefault(mid, BigDecimal.ZERO);
            BigDecimal in = inMap.getOrDefault(mid, BigDecimal.ZERO);
            r.setStockQty(stock);
            r.setOutQty(out);
            r.setInQty(in);
            // 日均出库保留 2 位即可，4 位小数（3.6667）看着累
            BigDecimal dailyOut = out.divide(BigDecimal.valueOf(d), 2, RoundingMode.HALF_UP);
            r.setDailyOut(dailyOut);
            // 有出库才算周转天数；无出库留空，别用 0 或巨大值冒充
            r.setTurnoverDays(dailyOut.signum() > 0
                    ? stock.divide(dailyOut, 1, RoundingMode.HALF_UP)
                    : null);
            BigDecimal safe = m.getSafeStock();
            r.setBelowSafe(safe != null && safe.signum() > 0 && stock.compareTo(safe) < 0);
            rows.add(r);
        }
        // 出库多的排前面（关注周转快的），其次库存多的
        rows.sort((a, b) -> b.getOutQty().compareTo(a.getOutQty()));
        return rows;
    }


    @Override
    public List<FinanceRow> receivable(LocalDate from, LocalDate to) {
        LambdaQueryWrapper<ErpSales> w = new LambdaQueryWrapper<ErpSales>()
                .ne(ErpSales::getStatus, ST_CANCELED);
        if (from != null) {
            w.ge(ErpSales::getOrderDate, from);
        }
        if (to != null) {
            w.le(ErpSales::getOrderDate, to);
        }
        List<ErpSales> list = salesMapper.selectList(w);
        if (list.isEmpty()) {
            return List.of();
        }
        List<Long> ids = list.stream().map(ErpSales::getId).collect(Collectors.toList());
        Map<Long, List<ErpSalesItem>> itemsBy = salesItemMapper.selectList(
                        new LambdaQueryWrapper<ErpSalesItem>().in(ErpSalesItem::getSalesId, ids))
                .stream().collect(Collectors.groupingBy(ErpSalesItem::getSalesId));

        Map<Long, FinanceRow> map = new LinkedHashMap<>();
        for (ErpSales s : list) {
            FinanceRow r = map.computeIfAbsent(s.getCustomerId(), k -> {
                FinanceRow n = new FinanceRow();
                n.setPartyId(k);
                return n;
            });
            r.setDocCount(r.getDocCount() + 1);
            BigDecimal total = nz(s.getTotalAmount());
            r.setTotalAmount(r.getTotalAmount().add(total));
            BigDecimal shipped = BigDecimal.ZERO;
            for (ErpSalesItem it : itemsBy.getOrDefault(s.getId(), List.of())) {
                shipped = shipped.add(nz(it.getShippedQty()).multiply(nz(it.getPrice())));
            }
            r.setSettledAmount(r.getSettledAmount().add(shipped));
            r.setOpenAmount(r.getOpenAmount().add(total.subtract(shipped)));
            if (s.getStatus() != null && s.getStatus() == SALES_DONE) {
                r.setDoneCount(r.getDoneCount() + 1);
            }
        }
        // 客户名
        List<Long> cids = new ArrayList<>(map.keySet());
        Map<Long, CrmCustomer> customers = cids.isEmpty() ? Map.of()
                : customerMapper.selectBatchIds(cids).stream()
                .collect(Collectors.toMap(CrmCustomer::getId, Function.identity()));
        for (FinanceRow r : map.values()) {
            CrmCustomer c = customers.get(r.getPartyId());
            r.setPartyName(c == null ? "（客户已删除）" : c.getCustomerName());
            r.setSettledAmount(r.getSettledAmount().setScale(2, RoundingMode.HALF_UP));
            r.setOpenAmount(r.getOpenAmount().setScale(2, RoundingMode.HALF_UP));
        }
        // 已收款（财务口径）：同一时间范围内登记的收款
        Map<Long, BigDecimal> paid = paymentService.sumByParty("RECEIVE", from, to);
        for (FinanceRow r : map.values()) {
            BigDecimal got = paid.getOrDefault(r.getPartyId(), BigDecimal.ZERO);
            r.setPaidAmount(got.setScale(2, RoundingMode.HALF_UP));
            r.setActualOpenAmount(r.getOpenAmount().subtract(got).setScale(2, RoundingMode.HALF_UP));
        }
        List<FinanceRow> rows = new ArrayList<>(map.values());
        rows.sort((a, b) -> b.getOpenAmount().compareTo(a.getOpenAmount()));
        return rows;
    }

    @Override
    public List<FinanceRow> payable(LocalDate from, LocalDate to) {
        // 应付复用采购对账的算法，只是换个口径：已收 = 已结，未收 = 应付
        List<PurchaseSummaryRow> summary = purchaseSummary(from, to);
        List<FinanceRow> rows = new ArrayList<>();
        for (PurchaseSummaryRow p : summary) {
            FinanceRow r = new FinanceRow();
            r.setPartyId(p.getSupplierId());
            r.setPartyName(p.getSupplierName());
            r.setDocCount(p.getDocCount());
            r.setTotalAmount(p.getTotalAmount());
            r.setSettledAmount(p.getReceivedAmount());
            r.setOpenAmount(p.getPendingAmount());
            rows.add(r);
        }
        // 已付款（财务口径）
        Map<Long, BigDecimal> paid = paymentService.sumByParty("PAY", from, to);
        for (FinanceRow r : rows) {
            BigDecimal got = paid.getOrDefault(r.getPartyId(), BigDecimal.ZERO);
            r.setPaidAmount(got.setScale(2, RoundingMode.HALF_UP));
            r.setActualOpenAmount(r.getOpenAmount().subtract(got).setScale(2, RoundingMode.HALF_UP));
        }
        return rows;
    }

    private BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}
