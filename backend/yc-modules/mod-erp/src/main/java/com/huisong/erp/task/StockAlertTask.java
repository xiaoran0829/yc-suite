package com.huisong.erp.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huisong.erp.entity.ErpMaterial;
import com.huisong.erp.entity.ErpStock;
import com.huisong.erp.mapper.ErpMaterialMapper;
import com.huisong.erp.mapper.ErpStockMapper;
import com.huisong.framework.event.BroadcastMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 库存预警扫描。
 *
 * <p>每天 07:40 扫一遍「现存量 < 安全库存」的物料，汇总成一条广播消息推给管理员组。
 * 为什么汇总成一条：仓库里有几十种料，逐个发消息会把人烦到关掉通知。</p>
 *
 * <p>同一天不做去重（每天一条汇总，可接受）；如果要按物料去重，
 * 得建 yc_erp_alert_log 记最近提醒时间，V1.3 再说。</p>
 *
 * @author 技术线
 * @since 2026-12-10
 */
@Component
public class StockAlertTask {

    private static final Logger log = LoggerFactory.getLogger(StockAlertTask.class);

    /** 一条消息里最多列几种物料，多了只报数量 */
    private static final int DETAIL_LIMIT = 8;

    private final ErpStockMapper stockMapper;
    private final ErpMaterialMapper materialMapper;
    private final ApplicationEventPublisher eventPublisher;

    public StockAlertTask(ErpStockMapper stockMapper, ErpMaterialMapper materialMapper,
                          ApplicationEventPublisher eventPublisher) {
        this.stockMapper = stockMapper;
        this.materialMapper = materialMapper;
        this.eventPublisher = eventPublisher;
    }

    /** 每天 07:40（合同提醒是 07:30，错开 10 分钟避免同时压库） */
    @Scheduled(cron = "0 40 7 * * ?")
    public void scan() {
        int n = runOnce();
        log.info("库存预警扫描完成 命中={} 条", n);
    }

    /**
     * 执行一次扫描，返回命中物料数（供定时任务与手工触发共用）。
     */
    public int runOnce() {
        List<ErpStock> stocks = stockMapper.selectList(new LambdaQueryWrapper<>());
        if (stocks.isEmpty()) {
            return 0;
        }
        List<Long> mids = stocks.stream().map(ErpStock::getMaterialId).distinct().collect(Collectors.toList());
        Map<Long, ErpMaterial> materials = materialMapper.selectBatchIds(mids).stream()
                .collect(Collectors.toMap(ErpMaterial::getId, m -> m));

        // 同一物料可能多仓库/多批次，先按物料合计
        Map<Long, BigDecimal> totalByMaterial = stocks.stream().collect(Collectors.groupingBy(
                ErpStock::getMaterialId,
                Collectors.reducing(BigDecimal.ZERO,
                        s -> s.getQty() == null ? BigDecimal.ZERO : s.getQty(),
                        BigDecimal::add)));

        List<String> hits = new ArrayList<>();
        for (Map.Entry<Long, BigDecimal> e : totalByMaterial.entrySet()) {
            ErpMaterial m = materials.get(e.getKey());
            if (m == null) {
                continue;
            }
            BigDecimal safe = m.getSafeStock();
            if (safe == null || safe.signum() <= 0) {
                continue;
            }
            if (e.getValue().compareTo(safe) < 0) {
                hits.add(m.getMaterialName() + "（现存 " + e.getValue().stripTrailingZeros().toPlainString()
                        + " / 安全 " + safe.stripTrailingZeros().toPlainString() + "）");
            }
        }
        if (hits.isEmpty()) {
            return 0;
        }

        String detail = hits.size() <= DETAIL_LIMIT
                ? String.join("；", hits)
                : String.join("；", hits.subList(0, DETAIL_LIMIT)) + "；等共 " + hits.size() + " 种物料";
        eventPublisher.publishEvent(new BroadcastMessage(
                "库存预警：有 " + hits.size() + " 种物料低于安全库存",
                detail,
                "erp_stock",
                "/erp/stock"));
        return hits.size();
    }
}
