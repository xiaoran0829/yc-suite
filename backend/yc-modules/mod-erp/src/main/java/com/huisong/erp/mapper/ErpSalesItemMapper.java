package com.huisong.erp.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huisong.erp.entity.ErpSalesItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

@Mapper
public interface ErpSalesItemMapper extends BaseMapper<ErpSalesItem> {

    /**
     * 原子累加已发货数量。
     *
     * <p>同 {@link ErpPurchaseItemMapper#addReceivedQty}：把「剩余量校验 + 累加」
     * 合成一条 UPDATE，避免并发双击发货导致超发、shipped_qty 少记。</p>
     *
     * @return 影响行数：1 成功，0 表示数量超过未发数量或明细不存在
     */
    @Update("UPDATE yc_erp_sales_item "
            + "SET shipped_qty = COALESCE(shipped_qty, 0) + #{addQty} "
            + "WHERE id = #{id} AND qty - COALESCE(shipped_qty, 0) >= #{addQty}")
    int addShippedQty(@Param("id") Long id, @Param("addQty") BigDecimal addQty);
}
