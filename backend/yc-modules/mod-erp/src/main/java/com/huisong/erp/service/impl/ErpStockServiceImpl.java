package com.huisong.erp.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.exception.BizException;
import com.huisong.common.core.PageResult;
import com.huisong.erp.dto.StockInForm;
import com.huisong.erp.dto.StockRow;
import com.huisong.erp.entity.ErpMaterial;
import com.huisong.erp.entity.ErpStock;
import com.huisong.erp.entity.ErpStockTxn;
import com.huisong.erp.entity.ErpWarehouse;
import com.huisong.erp.mapper.ErpMaterialMapper;
import com.huisong.erp.mapper.ErpStockMapper;
import com.huisong.erp.mapper.ErpStockTxnMapper;
import com.huisong.erp.mapper.ErpWarehouseMapper;
import com.huisong.erp.service.ErpStockService;
import com.huisong.erp.task.StockAlertTask;
import com.huisong.framework.event.MessageNotify;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 库存业务实现。
 *
 * <p>入库是「加余额 + 写流水」两件事，必须同一事务；余额行按
 * <b>物料 + 仓库 + 批次</b>唯一定位，用 SELECT ... FOR UPDATE 锁住再累加，
 * 避免两个人同时入库把数字冲掉。</p>
 *
 * @author 技术线
 * @since 2026-12-10
 */
@Service
public class ErpStockServiceImpl implements ErpStockService {

    private static final int TXN_IN = 1; // 1入库 2出库（表 tinyint）
    private static final int TXN_OUT = 2;
    private static final String BIZ_MANUAL = "MANUAL";

    private final ErpStockMapper stockMapper;
    private final ErpStockTxnMapper txnMapper;
    private final ErpWarehouseMapper warehouseMapper;
    private final ErpMaterialMapper materialMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final StockAlertTask stockAlertTask;

    public ErpStockServiceImpl(ErpStockMapper stockMapper, ErpStockTxnMapper txnMapper,
                               ErpWarehouseMapper warehouseMapper, ErpMaterialMapper materialMapper,
                               ApplicationEventPublisher eventPublisher,
                               StockAlertTask stockAlertTask) {
        this.stockMapper = stockMapper;
        this.txnMapper = txnMapper;
        this.warehouseMapper = warehouseMapper;
        this.materialMapper = materialMapper;
        this.eventPublisher = eventPublisher;
        this.stockAlertTask = stockAlertTask;
    }

    @Override
    public List<ErpWarehouse> warehouses() {
        return warehouseMapper.selectList(new LambdaQueryWrapper<ErpWarehouse>()
                .eq(ErpWarehouse::getStatus, 1)
                .orderByAsc(ErpWarehouse::getId));
    }

    @Override
    public PageResult<StockRow> page(String keyword, Long warehouseId, Boolean belowSafe,
                                     int pageNum, int pageSize) {
        LambdaQueryWrapper<ErpStock> w = new LambdaQueryWrapper<>();
        if (warehouseId != null) {
            w.eq(ErpStock::getWarehouseId, warehouseId);
        }
        // 关键字要先映射到物料 id，否则分页会错（先过滤物料再分页库存）
        if (StringUtils.hasText(keyword)) {
            List<ErpMaterial> ms = materialMapper.selectList(new LambdaQueryWrapper<ErpMaterial>()
                    .like(ErpMaterial::getMaterialName, keyword)
                    .or().like(ErpMaterial::getMaterialNo, keyword));
            if (ms.isEmpty()) {
                return PageResult.of(0L, pageNum, pageSize, Collections.emptyList());
            }
            w.in(ErpStock::getMaterialId, ms.stream().map(ErpMaterial::getId).collect(Collectors.toList()));
        }
        w.orderByDesc(ErpStock::getUpdateTime);
        Page<ErpStock> page = stockMapper.selectPage(new Page<>(pageNum, pageSize), w);

        List<Long> mids = page.getRecords().stream().map(ErpStock::getMaterialId).distinct().collect(Collectors.toList());
        List<Long> wids = page.getRecords().stream().map(ErpStock::getWarehouseId).distinct().collect(Collectors.toList());
        Map<Long, ErpMaterial> materialMap = mids.isEmpty() ? Map.of()
                : materialMapper.selectBatchIds(mids).stream()
                .collect(Collectors.toMap(ErpMaterial::getId, Function.identity()));
        Map<Long, ErpWarehouse> whMap = wids.isEmpty() ? Map.of()
                : warehouseMapper.selectBatchIds(wids).stream()
                .collect(Collectors.toMap(ErpWarehouse::getId, Function.identity()));

        List<StockRow> rows = page.getRecords().stream().map(s -> {
            StockRow r = new StockRow();
            r.setId(s.getId());
            r.setMaterialId(s.getMaterialId());
            r.setWarehouseId(s.getWarehouseId());
            r.setBatchNo(s.getBatchNo());
            r.setQty(s.getQty());
            ErpMaterial m = materialMap.get(s.getMaterialId());
            if (m != null) {
                r.setMaterialNo(m.getMaterialNo());
                r.setMaterialName(m.getMaterialName());
                r.setSpec(m.getSpec());
                r.setUnit(m.getUnit());
                r.setSafeStock(m.getSafeStock());
                BigDecimal safe = m.getSafeStock();
                r.setBelowSafe(safe != null && safe.signum() > 0
                        && s.getQty() != null && s.getQty().compareTo(safe) < 0);
            }
            ErpWarehouse wh = whMap.get(s.getWarehouseId());
            if (wh != null) {
                r.setWarehouseName(wh.getWhName());
            }
            return r;
        }).collect(Collectors.toList());

        // 低于安全库存过滤（内存过滤，分页数字按过滤后重算不精确，故仅作展示侧筛选提示）
        if (Boolean.TRUE.equals(belowSafe)) {
            rows = rows.stream().filter(x -> Boolean.TRUE.equals(x.getBelowSafe())).collect(Collectors.toList());
        }
        return PageResult.of(page.getTotal(), pageNum, pageSize, rows);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long stockIn(StockInForm form, Long operatorId) {
        if (form.materialId() == null) {
            throw new BizException(400, "请选择物料");
        }
        if (form.warehouseId() == null) {
            throw new BizException(400, "请选择仓库");
        }
        if (form.qty() == null || form.qty().signum() <= 0) {
            throw new BizException(400, "入库数量必须大于 0");
        }
        ErpMaterial material = materialMapper.selectById(form.materialId());
        if (material == null) {
            throw new BizException(404, "物料不存在");
        }
        ErpWarehouse wh = warehouseMapper.selectById(form.warehouseId());
        if (wh == null) {
            throw new BizException(404, "仓库不存在");
        }

        String batchNo = normBatch(form.batchNo());
        ErpStock stock = stockMapper.selectOne(new LambdaQueryWrapper<ErpStock>()
                .eq(ErpStock::getMaterialId, form.materialId())
                .eq(ErpStock::getWarehouseId, form.warehouseId())
                .eq(ErpStock::getBatchNo, batchNo)
                .last("FOR UPDATE"));

        BigDecimal before = stock == null ? BigDecimal.ZERO : nz(stock.getQty());
        BigDecimal after = before.add(form.qty());
        LocalDateTime now = LocalDateTime.now();

        if (stock == null) {
            stock = new ErpStock();
            stock.setMaterialId(form.materialId());
            stock.setWarehouseId(form.warehouseId());
            stock.setBatchNo(batchNo);
            stock.setQty(after);
            stock.setLockQty(BigDecimal.ZERO);
            stock.setUpdateTime(now);
            stockMapper.insert(stock);
        } else {
            ErpStock upd = new ErpStock();
            upd.setId(stock.getId());
            upd.setQty(after);
            upd.setUpdateTime(now);
            stockMapper.updateById(upd);
        }

        ErpStockTxn txn = new ErpStockTxn();
        txn.setMaterialId(form.materialId());
        txn.setWarehouseId(form.warehouseId());
        txn.setTxnType(TXN_IN);
        txn.setBizType(BIZ_MANUAL);
        txn.setQty(form.qty());
        txn.setBeforeQty(before);
        txn.setAfterQty(after);
        txn.setTxnTime(now);
        txn.setCreateBy(operatorId);
        txn.setCreateTime(now);
        txnMapper.insert(txn);
        return txn.getId();
    }

    @Override
    public int scanAlert() {
        return stockAlertTask.runOnce();
    }

    @Override
    public List<ErpStockTxn> txns(Long materialId, int limit) {
        LambdaQueryWrapper<ErpStockTxn> w = new LambdaQueryWrapper<>();
        if (materialId != null) {
            w.eq(ErpStockTxn::getMaterialId, materialId);
        }
        w.orderByDesc(ErpStockTxn::getId).last("limit " + Math.max(1, Math.min(limit, 200)));
        return txnMapper.selectList(w);
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long stockOut(StockInForm form, Long operatorId) {
        if (form.materialId() == null || form.warehouseId() == null) {
            throw new BizException(400, "请选择物料与仓库");
        }
        if (form.qty() == null || form.qty().signum() <= 0) {
            throw new BizException(400, "出库数量必须大于 0");
        }
        ErpMaterial material = materialMapper.selectById(form.materialId());
        if (material == null) {
            throw new BizException(404, "物料不存在");
        }
        String batchNo = normBatch(form.batchNo());
        ErpStock stock = stockMapper.selectOne(new LambdaQueryWrapper<ErpStock>()
                .eq(ErpStock::getMaterialId, form.materialId())
                .eq(ErpStock::getWarehouseId, form.warehouseId())
                .eq(ErpStock::getBatchNo, batchNo)
                .last("FOR UPDATE"));
        BigDecimal before = stock == null ? BigDecimal.ZERO : nz(stock.getQty());
        if (before.compareTo(form.qty()) < 0) {
            throw new BizException(409, "库存不足：当前 " + before.stripTrailingZeros().toPlainString()
                    + "，本次出库 " + form.qty().stripTrailingZeros().toPlainString());
        }
        BigDecimal after = before.subtract(form.qty());
        LocalDateTime now = LocalDateTime.now();
        ErpStock upd = new ErpStock();
        upd.setId(stock.getId());
        upd.setQty(after);
        upd.setUpdateTime(now);
        stockMapper.updateById(upd);

        ErpStockTxn txn = new ErpStockTxn();
        txn.setMaterialId(form.materialId());
        txn.setWarehouseId(form.warehouseId());
        txn.setTxnType(TXN_OUT);
        txn.setBizType(BIZ_MANUAL);
        txn.setQty(form.qty());
        txn.setBeforeQty(before);
        txn.setAfterQty(after);
        txn.setTxnTime(now);
        txn.setCreateBy(operatorId);
        txn.setCreateTime(now);
        txnMapper.insert(txn);

        alertIfBelowSafe(material, after, operatorId);
        return txn.getId();
    }

    /** 出库后低于安全库存就提醒操作人（发不出去不影响出库） */
    private void alertIfBelowSafe(ErpMaterial material, BigDecimal after, Long operatorId) {
        try {
            BigDecimal safe = material.getSafeStock();
            if (safe == null || safe.signum() <= 0 || after.compareTo(safe) >= 0) {
                return;
            }
            String title = "库存预警：" + material.getMaterialName();
            String content = "当前库存 " + after.stripTrailingZeros().toPlainString()
                    + "，低于安全库存 " + safe.stripTrailingZeros().toPlainString()
                    + "，请及时补货。";
            eventPublisher.publishEvent(new MessageNotify(operatorId, title, content,
                    "erp_stock", material.getId(), "/erp/stock"));
        } catch (Exception ignored) {
            // 预警失败不影响出库
        }
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public void inboundForBiz(Long materialId, Long warehouseId, BigDecimal qty,
                              String batchNo, String bizType, Long bizId, Long operatorId) {
        doInbound(materialId, warehouseId, qty, batchNo, bizType, bizId, operatorId);
    }

    /** 入库统一实现：加余额 + 写流水（调用方负责事务边界） */
    private ErpStockTxn doInbound(Long materialId, Long warehouseId, BigDecimal qty,
                                  String batchNo, String bizType, Long bizId, Long operatorId) {
        if (materialId == null || warehouseId == null) {
            throw new BizException(400, "请选择物料与仓库");
        }
        if (qty == null || qty.signum() <= 0) {
            throw new BizException(400, "入库数量必须大于 0");
        }
        if (materialMapper.selectById(materialId) == null) {
            throw new BizException(404, "物料不存在");
        }
        if (warehouseMapper.selectById(warehouseId) == null) {
            throw new BizException(404, "仓库不存在");
        }
        String bn = normBatch(batchNo);
        ErpStock stock = stockMapper.selectOne(new LambdaQueryWrapper<ErpStock>()
                .eq(ErpStock::getMaterialId, materialId)
                .eq(ErpStock::getWarehouseId, warehouseId)
                .eq(ErpStock::getBatchNo, bn)
                .last("FOR UPDATE"));
        BigDecimal before = stock == null ? BigDecimal.ZERO : nz(stock.getQty());
        BigDecimal after = before.add(qty);
        LocalDateTime now = LocalDateTime.now();
        if (stock == null) {
            stock = new ErpStock();
            stock.setMaterialId(materialId);
            stock.setWarehouseId(warehouseId);
            stock.setBatchNo(bn);
            stock.setQty(after);
            stock.setLockQty(BigDecimal.ZERO);
            stock.setUpdateTime(now);
            stockMapper.insert(stock);
        } else {
            ErpStock upd = new ErpStock();
            upd.setId(stock.getId());
            upd.setQty(after);
            upd.setUpdateTime(now);
            stockMapper.updateById(upd);
        }
        ErpStockTxn txn = new ErpStockTxn();
        txn.setMaterialId(materialId);
        txn.setWarehouseId(warehouseId);
        txn.setTxnType(TXN_IN);
        txn.setBizType(bizType == null ? BIZ_MANUAL : bizType);
        txn.setBizId(bizId);
        txn.setQty(qty);
        txn.setBeforeQty(before);
        txn.setAfterQty(after);
        txn.setTxnTime(now);
        txn.setCreateBy(operatorId);
        txn.setCreateTime(now);
        txnMapper.insert(txn);
        return txn;
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public void outboundForBiz(Long materialId, Long warehouseId, BigDecimal qty,
                              String batchNo, String bizType, Long bizId, Long operatorId) {
        if (materialId == null || warehouseId == null) {
            throw new BizException(400, "请选择物料与仓库");
        }
        if (qty == null || qty.signum() <= 0) {
            throw new BizException(400, "出库数量必须大于 0");
        }
        String bn = normBatch(batchNo);
        LocalDateTime now = LocalDateTime.now();

        if (bn.isEmpty()) {
            // 不指定批次：跨批次扣减（先进先出太复杂，这里按「数量多的先出」，一次扣完为止）
            List<ErpStock> rows = stockMapper.selectList(new LambdaQueryWrapper<ErpStock>()
                    .eq(ErpStock::getMaterialId, materialId)
                    .eq(ErpStock::getWarehouseId, warehouseId)
                    .gt(ErpStock::getQty, BigDecimal.ZERO)
                    .orderByDesc(ErpStock::getQty)
                    .last("FOR UPDATE"));
            BigDecimal total = rows.stream().map(r -> nz(r.getQty()))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (total.compareTo(qty) < 0) {
                throw new BizException(409, "库存不足：当前 " + total.stripTrailingZeros().toPlainString()
                        + "，本次出库 " + qty.stripTrailingZeros().toPlainString());
            }
            BigDecimal remain = qty;
            for (ErpStock row : rows) {
                if (remain.signum() <= 0) {
                    break;
                }
                BigDecimal have = nz(row.getQty());
                BigDecimal take = have.min(remain);
                ErpStock upd = new ErpStock();
                upd.setId(row.getId());
                upd.setQty(have.subtract(take));
                upd.setUpdateTime(now);
                stockMapper.updateById(upd);
                writeOutTxn(materialId, warehouseId, row.getBatchNo(), take, have, have.subtract(take),
                        bizType, bizId, operatorId, now);
                remain = remain.subtract(take);
            }
            return;
        }

        // 指定批次：只扣该批次
        ErpStock stock = stockMapper.selectOne(new LambdaQueryWrapper<ErpStock>()
                .eq(ErpStock::getMaterialId, materialId)
                .eq(ErpStock::getWarehouseId, warehouseId)
                .eq(ErpStock::getBatchNo, bn)
                .last("FOR UPDATE"));
        BigDecimal before = stock == null ? BigDecimal.ZERO : nz(stock.getQty());
        if (before.compareTo(qty) < 0) {
            throw new BizException(409, "批次 " + bn + " 库存不足：当前 "
                    + before.stripTrailingZeros().toPlainString()
                    + "，本次出库 " + qty.stripTrailingZeros().toPlainString());
        }
        BigDecimal after = before.subtract(qty);
        ErpStock upd = new ErpStock();
        upd.setId(stock.getId());
        upd.setQty(after);
        upd.setUpdateTime(now);
        stockMapper.updateById(upd);
        writeOutTxn(materialId, warehouseId, bn, qty, before, after, bizType, bizId, operatorId, now);
    }

    /** 写出库流水 */
    private void writeOutTxn(Long materialId, Long warehouseId, String batchNo, BigDecimal qty,
                             BigDecimal before, BigDecimal after, String bizType, Long bizId,
                             Long operatorId, LocalDateTime now) {
        ErpStockTxn txn = new ErpStockTxn();
        txn.setMaterialId(materialId);
        txn.setWarehouseId(warehouseId);
        txn.setTxnType(TXN_OUT);
        txn.setBizType(bizType == null ? BIZ_MANUAL : bizType);
        txn.setBizId(bizId);
        txn.setQty(qty);
        txn.setBeforeQty(before);
        txn.setAfterQty(after);
        txn.setTxnTime(now);
        txn.setCreateBy(operatorId);
        txn.setCreateTime(now);
        txnMapper.insert(txn);
    }



    /** 批次号归一：null/空白统一成空字符串（唯一索引对多个 NULL 不生效） */
    private String normBatch(String batchNo) {
        return StringUtils.hasText(batchNo) ? batchNo.trim() : "";
    }

    private BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}

