package com.huisong.erp.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.erp.dto.PurchaseForm;
import com.huisong.erp.dto.PurchaseReceiveForm;
import com.huisong.erp.entity.ErpPurchase;
import com.huisong.erp.entity.ErpPurchaseItem;
import com.huisong.erp.mapper.ErpPurchaseItemMapper;
import com.huisong.erp.mapper.ErpPurchaseMapper;
import com.huisong.erp.service.ErpPurchaseService;
import com.huisong.erp.service.ErpStockService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 采购业务实现。
 *
 * <p>状态机：0草稿 →（下达）→ 1待收货 →（收货）→ 2部分收货 / 3已完成 →（取消）→ 4已取消。</p>
 *
 * <p>收货是最容易出错的环节，规则写在这里：
 * <ul>
 *   <li>收货量不能超过「采购量 - 已收量」，超了直接拒绝；</li>
 *   <li>只有 1/2 状态能收货（草稿没下单、已完成收完了、已取消作废）；</li>
 *   <li>收货同时加库存与写流水，业务来源记为 PURCHASE + 采购单 id，方便对账回溯。</li>
 * </ul>
 * </p>
 *
 * @author 技术线
 * @since 2026-12-10
 */
@Service
public class ErpPurchaseServiceImpl implements ErpPurchaseService {

    private static final int ST_DRAFT = 0;
    private static final int ST_WAIT = 1;
    private static final int ST_PARTIAL = 2;
    private static final int ST_DONE = 3;
    private static final int ST_CANCELED = 4;

    private final ErpPurchaseMapper purchaseMapper;
    private final ErpPurchaseItemMapper itemMapper;
    private final ErpStockService stockService;

    public ErpPurchaseServiceImpl(ErpPurchaseMapper purchaseMapper, ErpPurchaseItemMapper itemMapper,
                                  ErpStockService stockService) {
        this.purchaseMapper = purchaseMapper;
        this.itemMapper = itemMapper;
        this.stockService = stockService;
    }

    @Override
    public PageResult<ErpPurchase> page(String keyword, Integer status, int pageNum, int pageSize) {
        LambdaQueryWrapper<ErpPurchase> w = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            w.like(ErpPurchase::getOrderNo, keyword);
        }
        if (status != null) {
            w.eq(ErpPurchase::getStatus, status);
        }
        w.orderByDesc(ErpPurchase::getCreateTime);
        Page<ErpPurchase> page = purchaseMapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(page.getTotal(), pageNum, pageSize, page.getRecords());
    }

    @Override
    public List<ErpPurchaseItem> items(Long purchaseId) {
        return itemMapper.selectList(new LambdaQueryWrapper<ErpPurchaseItem>()
                .eq(ErpPurchaseItem::getPurchaseId, purchaseId)
                .orderByAsc(ErpPurchaseItem::getId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PurchaseForm form, Long operatorId) {
        if (form.getSupplierId() == null) {
            throw new BizException(400, "请选择供应商");
        }
        if (form.getItems() == null || form.getItems().isEmpty()) {
            throw new BizException(400, "请至少添加一行采购明细");
        }
        BigDecimal total = BigDecimal.ZERO;
        for (PurchaseForm.Item it : form.getItems()) {
            if (it.getMaterialId() == null) {
                throw new BizException(400, "明细行缺少物料");
            }
            if (it.getQty() == null || it.getQty().signum() <= 0) {
                throw new BizException(400, "采购数量必须大于 0");
            }
            if (it.getPrice() == null || it.getPrice().signum() < 0) {
                throw new BizException(400, "采购单价不能为负");
            }
            total = total.add(it.getQty().multiply(it.getPrice()));
        }

        ErpPurchase p = new ErpPurchase();
        p.setOrderNo(nextOrderNo());
        p.setSupplierId(form.getSupplierId());
        p.setTotalAmount(total);
        p.setStatus(Boolean.TRUE.equals(form.getSubmit()) ? ST_WAIT : ST_DRAFT);
        p.setOrderDate(form.getOrderDate() == null ? java.time.LocalDate.now() : form.getOrderDate());
        p.setExpectDate(form.getExpectDate());
        p.setCreateBy(operatorId);
        p.setCreateTime(LocalDateTime.now());
        p.setDelFlag(0);
        purchaseMapper.insert(p);

        for (PurchaseForm.Item it : form.getItems()) {
            ErpPurchaseItem row = new ErpPurchaseItem();
            row.setPurchaseId(p.getId());
            row.setMaterialId(it.getMaterialId());
            row.setQty(it.getQty());
            row.setReceivedQty(BigDecimal.ZERO);
            row.setPrice(it.getPrice());
            row.setAmount(it.getQty().multiply(it.getPrice()));
            itemMapper.insert(row);
        }
        return p.getId();
    }

    @Override
    public void submit(Long id) {
        ErpPurchase p = mustGet(id);
        if (p.getStatus() == null || p.getStatus() != ST_DRAFT) {
            throw new BizException(409, "只有草稿状态可以下达");
        }
        ErpPurchase upd = new ErpPurchase();
        upd.setId(id);
        upd.setStatus(ST_WAIT);
        purchaseMapper.updateById(upd);
    }

    @Override
    public void cancel(Long id) {
        ErpPurchase p = mustGet(id);
        if (p.getStatus() != null && p.getStatus() == ST_DONE) {
            throw new BizException(409, "已完成的采购单不能取消");
        }
        long received = items(id).stream()
                .mapToLong(i -> nz(i.getReceivedQty()).signum()).sum();
        if (received > 0) {
            throw new BizException(409, "已有收货记录，不能取消（请联系仓库核对）");
        }
        ErpPurchase upd = new ErpPurchase();
        upd.setId(id);
        upd.setStatus(ST_CANCELED);
        purchaseMapper.updateById(upd);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int receive(Long id, PurchaseReceiveForm form, Long operatorId) {
        ErpPurchase p = mustGet(id);
        if (p.getStatus() == null || (p.getStatus() != ST_WAIT && p.getStatus() != ST_PARTIAL)) {
            throw new BizException(409, "当前状态不能收货（只有待收货/部分收货可以）");
        }
        if (form.getWarehouseId() == null) {
            throw new BizException(400, "请选择收货仓库");
        }
        if (form.getLines() == null || form.getLines().isEmpty()) {
            throw new BizException(400, "请填写收货数量");
        }

        for (PurchaseReceiveForm.Line line : form.getLines()) {
            if (line.getItemId() == null) {
                throw new BizException(400, "收货行缺少明细 id");
            }
            if (line.getQty() == null || line.getQty().signum() <= 0) {
                continue; // 未填的跳过
            }
            ErpPurchaseItem row = itemMapper.selectById(line.getItemId());
            if (row == null || !id.equals(row.getPurchaseId())) {
                throw new BizException(404, "采购明细不存在：" + line.getItemId());
            }
            BigDecimal remain = nz(row.getQty()).subtract(nz(row.getReceivedQty()));
            if (line.getQty().compareTo(remain) > 0) {
                throw new BizException(409, "收货数量超过未收数量：本次 " + line.getQty()
                        + "，未收 " + remain.stripTrailingZeros().toPlainString());
            }
            // 1) 原子累加已收（校验与累加在同一 UPDATE 里，防并发双开超收）
            int touched = itemMapper.addReceivedQty(row.getId(), line.getQty());
            if (touched == 0) {
                // 并发场景：另一请求已把剩余量吃掉，这里必须失败而不是覆盖写
                ErpPurchaseItem fresh = itemMapper.selectById(row.getId());
                BigDecimal left = fresh == null ? BigDecimal.ZERO
                        : nz(fresh.getQty()).subtract(nz(fresh.getReceivedQty()));
                throw new BizException(409, "收货数量超过未收数量：本次 " + line.getQty().stripTrailingZeros().toPlainString()
                        + "，可收 " + left.stripTrailingZeros().toPlainString()
                        + "（可能已被其他人同时收货）");
            }
            // 2) 入库（同事务：任何一行失败整单回滚）
            stockService.inboundForBiz(row.getMaterialId(), form.getWarehouseId(), line.getQty(),
                    line.getBatchNo(), "PURCHASE", id, operatorId);
        }

        // 3) 重算单据状态
        List<ErpPurchaseItem> all = items(id);
        boolean allDone = true;
        boolean anyReceived = false;
        for (ErpPurchaseItem i : all) {
            BigDecimal got = nz(i.getReceivedQty());
            if (got.signum() > 0) {
                anyReceived = true;
            }
            if (got.compareTo(nz(i.getQty())) < 0) {
                allDone = false;
            }
        }
        int newStatus = allDone ? ST_DONE : (anyReceived ? ST_PARTIAL : p.getStatus());
        ErpPurchase upd = new ErpPurchase();
        upd.setId(id);
        upd.setStatus(newStatus);
        purchaseMapper.updateById(upd);
        return newStatus;
    }

    private ErpPurchase mustGet(Long id) {
        ErpPurchase p = purchaseMapper.selectById(id);
        if (p == null) {
            throw new BizException(404, "采购单不存在");
        }
        return p;
    }

    private BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private String nextOrderNo() {
        String day = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String prefix = "PO" + day;
        Long count = purchaseMapper.selectCount(new LambdaQueryWrapper<ErpPurchase>()
                .likeRight(ErpPurchase::getOrderNo, prefix));
        return prefix + String.format("%03d", (count == null ? 0 : count) + 1);
    }
}
