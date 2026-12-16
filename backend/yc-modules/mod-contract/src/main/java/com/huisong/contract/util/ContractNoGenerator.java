package com.huisong.contract.util;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 合同编号生成器。
 *
 * 规则：CT + yyyyMM + '-' + 4 位流水，如 CT202610-0001。
 * 流水按「月」用 Redis 自增，避免并发下重号（以前用 count+1，压测直接重了）。
 *
 * @author 阿May
 * @since 2026-10-12
 */
@Component
public class ContractNoGenerator {

    private static final String CATEGORY_PREFIX_SALE = "CT";
    private static final String CATEGORY_PREFIX_PURCHASE = "CG";
    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("yyyyMM");

    private final StringRedisTemplate redis;

    public ContractNoGenerator(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /**
     * @param category 合同类别：sale 销售 / purchase 采购 / 其它按销售前缀走
     * @return 合同编号
     */
    public String next(String category) {
        String prefix = "purchase".equals(category) ? CATEGORY_PREFIX_PURCHASE : CATEGORY_PREFIX_SALE;
        String month = LocalDate.now().format(MONTH_FMT);
        String key = "yc:contract:no:" + prefix + ":" + month;
        Long seq = redis.opsForValue().increment(key);
        // key 保留 40 天足够跨月，别设短了不然月底流水归零会撞号
        redis.expire(key, java.time.Duration.ofDays(40));
        return String.format("%s%s-%04d", prefix, month, seq == null ? 1 : seq);
    }
}
