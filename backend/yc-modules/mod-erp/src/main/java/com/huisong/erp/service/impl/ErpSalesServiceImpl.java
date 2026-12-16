package com.huisong.erp.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.erp.dto.PurchaseForm;
import com.huisong.erp.dto.SalesShipForm;
import com.huisong.erp.entity.ErpSales;
import com.huisong.erp.entity.ErpSalesItem;
import com.huisong.erp.mapper.ErpSalesItemMapper;
import com.huisong.erp.mapper.ErpSalesMapper;
import com.huisong.erp.service.ErpSalesService;
import com.huisong.erp.service.ErpStockService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 销售业务实现。
 *
 * <p>状态机：0草稿 →(下达)→ 1待出库 →(发货)→ 2部分出库 / 3已完成 →(取消)→ 4已取消。</p>
 *
 * <p>发货规则与采购收货对称：
 * <ul>
 *   <li>发货量不能超过「订购量 − 已发量」；</li>
 *   <li>只有 1/2 状态能发货；</li>
 *   <li>库存不足直接拒绝（调用库存服务的出库校验），不做负库存；</li>
 *   <li>发货同时扣库存 + 写流水，业务来源记 SALES + 销售单 id。</li>
 * </ul>
 * </p>
 *
 * @author 技术线
 * @since 2026-12-10
 */
@Service
public class ErpSalesServiceImpl implements ErpSalesService {

    private static final int ST_DRAFT = 0;
    private static final int ST_WAIT = 1;
    private static final int ST_PARTIAL = 2;
    private static final int ST_DONE = 3;
    private static final int ST_CANCELED = 4;

    private final ErpSalesMapper salesMapper;
    private final ErpSalesItemMapper itemMapper;
    private final ErpStockService stockService;

    public ErpSalesServiceImpl(ErpSalesMapper salesMapper, ErpSalesItemMapper itemMapper,
                               ErpStockService stockService) {
        this.salesMapper = salesMapper;
        this.itemMapper = itemMapper;
        this.stockService = stockService;
    }

    @Override
    public PageResult<ErpSales> page(String keyword, Integer status, int pageNum, int pageSize) {
        LambdaQueryWrapper<ErpSales> w = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            w.like(ErpSales::getOrderNo, keyword);
        }
        if (status != null) {
            w.eq(ErpSales::getStatus, status);
        }
        w.orderByDesc(ErpSales::getCreateTime);
        Page<ErpSales> page = salesMapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(page.getTotal(), pageNum, pageSize, page.getRecords());
    }

    @Override
    public List<ErpSalesItem> items(Long salesId) {
        return itemMapper.selectList(new LambdaQueryWrapper<ErpSalesItem>()
                .eq(ErpSalesItem::getSalesId, salesId)
                .orderByAsc(ErpSalesItem::getId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PurchaseForm form, Long operatorId) {
        if (form.getSupplierId() == null) {
            // 复用 PurchaseForm：supplierId 位置传客户 id（前端按语义映射）
            throw new BizException(400, "请选择客户");
        }
        if (form.getItems() == null || form.getItems().isEmpty()) {
            throw new BizException(400, "请至少添加一行销售明细");
        }
        BigDecimal total = BigDecimal.ZERO;
        for (PurchaseForm.Item it : form.getItems()) {
            if (it.getMaterialId() == null) {
                throw new BizException(400, "明细行缺少物料");
            }
            if (it.getQty() == null || it.getQty().signum() <= 0) {
                throw new BizException(400, "销售数量必须大于 0");
            }
            if (it.getPrice() == null || it.getPrice().signum() < 0) {
                throw new BizException(400, "销售单价不能为负");
            }
            total = total.add(it.getQty().multiply(it.getPrice()));
        }

        ErpSales s = new ErpSales();
        s.setOrderNo(nextOrderNo());
        s.setCustomerId(form.getSupplierId());
        s.setTotalAmount(total);
        s.setStatus(Boolean.TRUE.equals(form.getSubmit()) ? ST_WAIT : ST_DRAFT);
        s.setOrderDate(form.getOrderDate() == null ? java.time.LocalDate.now() : form.getOrderDate());
        s.setExpectDate(form.getExpectDate());
        s.setCreateBy(operatorId);
        s.setCreateTime(LocalDateTime.now());
        s.setDelFlag(0);
        salesMapper.insert(s);

        for (PurchaseForm.Item it : form.getItems()) {
            ErpSalesItem row = new ErpSalesItem();
            row.setSalesId(s.getId());
            row.setMaterialId(it.getMaterialId());
            row.setQty(it.getQty());
            row.setShippedQty(BigDecimal.ZERO);
            row.setPrice(it.getPrice());
            row.setAmount(it.getQty().multiply(it.getPrice()));
            itemMapper.insert(row);
        }
        return s.getId();
    }

    @Override
    public void submit(Long id) {
        ErpSales s = mustGet(id);
        if (s.getStatus() == null || s.getStatus() != ST_DRAFT) {
            throw new BizException(409, "只有草稿状态可以下达");
        }
        ErpSales upd = new ErpSales();
        upd.setId(id);
        upd.setStatus(ST_WAIT);
        salesMapper.updateById(upd);
    }

    @Override
    public void cancel(Long id) {
        ErpSales s = mustGet(id);
        if (s.getStatus() != null && s.getStatus() == ST_DONE) {
            throw new BizException(409, "已完成的销售单不能取消");
        }
        boolean hasShipped = items(id).stream().anyMatch(i -> nz(i.getShippedQty()).signum() > 0);
        if (hasShipped) {
            throw new BizException(409, "已有出库记录，不能取消（请联系仓库核对）");
        }
        ErpSales upd = new ErpSales();
        upd.setId(id);
        upd.setStatus(ST_CANCELED);
        salesMapper.updateById(upd);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int ship(Long id, SalesShipForm form, Long operatorId) {
        ErpSales s = mustGet(id);
        if (s.getStatus() == null || (s.getStatus() != ST_WAIT && s.getStatus() != ST_PARTIAL)) {
            throw new BizException(409, "当前状态不能发货（只有待出库/部分出库可以）");
        }
        if (form.getWarehouseId() == null) {
            throw new BizException(400, "请选择发货仓库");
        }
        if (form.getLines() == null || form.getLines().isEmpty()) {
            throw new BizException(400, "请填写发货数量");
        }

        for (SalesShipForm.Line line : form.getLines()) {
            if (line.getItemId() == null || line.getQty() == null || line.getQty().signum() <= 0) {
                continue;
            }
            ErpSalesItem row = itemMapper.selectById(line.getItemId());
            if (row == null || !id.equals(row.getSalesId())) {
                throw new BizException(404, "销售明细不存在：" + line.getItemId());
            }
            BigDecimal remain = nz(row.getQty()).subtract(nz(row.getShippedQty()));
            if (line.getQty().compareTo(remain) > 0) {
                throw new BizException(409, "发货数量超过未发数量：本次 " + line.getQty()
                        + "，未发 " + remain.stripTrailingZeros().toPlainString());
            }
            // 扣库存（库存不足会在这里抛 409，整单回滚）
            stockService.outboundForBiz(row.getMaterialId(), form.getWarehouseId(), line.getQty(),
                    line.getBatchNo(), "SALES", id, operatorId);

            // 原子累加已发（校验与累加同一条 UPDATE，防并发双开超发）
            int touched = itemMapper.addShippedQty(row.getId(), line.getQty());
            if (touched == 0) {
                ErpSalesItem fresh = itemMapper.selectById(row.getId());
                BigDecimal left = fresh == null ? BigDecimal.ZERO
                        : nz(fresh.getQty()).subtract(nz(fresh.getShippedQty()));
                throw new BizException(409, "发货数量超过未发数量：本次 " + line.getQty().stripTrailingZeros().toPlainString()
                        + "，可发 " + left.stripTrailingZeros().toPlainString()
                        + "（可能已被其他人同时发货）");
            }
        }

        List<ErpSalesItem> all = items(id);
        boolean allDone = true;
        boolean anyShipped = false;
        for (ErpSalesItem i : all) {
            BigDecimal got = nz(i.getShippedQty());
            if (got.signum() > 0) {
                anyShipped = true;
            }
            if (got.compareTo(nz(i.getQty())) < 0) {
                allDone = false;
            }
        }
        int newStatus = allDone ? ST_DONE : (anyShipped ? ST_PARTIAL : s.getStatus());
        ErpSales upd = new ErpSales();
        upd.setId(id);
        upd.setStatus(newStatus);
        salesMapper.updateById(upd);
        return newStatus;
    }

    private ErpSales mustGet(Long id) {
        ErpSales s = salesMapper.selectById(id);
        if (s == null) {
            throw new BizException(404, "销售单不存在");
        }
        return s;
    }

    private BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private String nextOrderNo() {
        String day = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String prefix = "SO" + day;
        Long count = salesMapper.selectCount(new LambdaQueryWrapper<ErpSales>()
                .likeRight(ErpSales::getOrderNo, prefix));
        return prefix + String.format("%03d", (count == null ? 0 : count) + 1);
    }
}
