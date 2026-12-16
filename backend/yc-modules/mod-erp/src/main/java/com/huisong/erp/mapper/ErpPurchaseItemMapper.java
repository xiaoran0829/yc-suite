package com.huisong.erp.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huisong.erp.entity.ErpPurchaseItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

@Mapper
public interface ErpPurchaseItemMapper extends BaseMapper<ErpPurchaseItem> {

    /**
     * 原子累加已收数量。
     *
     * <p>为什么不用「selectById 再 updateById」：那样是读-改-写，两个并发收货请求
     * 会读到同一个旧值，各自写回「旧值+本次」，后写的覆盖先写的 —— 结果是
     * 实际入库两次、received_qty 只记一次，账面与实物不一致，且能超收。</p>
     *
     * <p>这里把校验和累加放进同一条 UPDATE：不满足剩余量时影响行数为 0，
     * 由调用方抛 409。配合外层 @Transactional，入库存失败会连累加一起回滚。</p>
     *
     * @return 影响行数：1 成功，0 表示数量超过未收数量或明细不存在
     */
    @Update("UPDATE yc_erp_purchase_item "
            + "SET received_qty = COALESCE(received_qty, 0) + #{addQty} "
            + "WHERE id = #{id} AND qty - COALESCE(received_qty, 0) >= #{addQty}")
    int addReceivedQty(@Param("id") Long id, @Param("addQty") BigDecimal addQty);
}
