package com.huisong.mes.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huisong.mes.entity.MesWorkorder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

/**
 * 工单数据访问。
 *
 * @author 阿强
 * @since 2026-11-06
 */
@Mapper
public interface MesWorkorderMapper extends BaseMapper<MesWorkorder> {

    /**
     * 原子累加报工数量。
     *
     * <p>原来 report() 是「selectById 读 doneQty → Java 里加 → updateById 写回」，
     * 两个并发报工读到同一个旧值，后写的覆盖先写的，完成数/不良数少记，
     * 还能绕过「累计不超过计划量」的校验。这里把校验与累加放进一条 UPDATE：
     * 影响行数 0 表示超计划量或工单不存在/已关闭，调用方抛 409。</p>
     *
     * @return 1 成功；0 表示累计完成超过计划量（或对象不满足条件）
     */
    @Update("UPDATE yc_mes_workorder SET "
            + "done_qty = COALESCE(done_qty, 0) + #{addDone}, "
            + "ng_qty = COALESCE(ng_qty, 0) + #{addNg}, "
            + "status = CASE WHEN plan_qty > 0 "
            + "              AND COALESCE(done_qty, 0) + #{addDone} >= plan_qty THEN 2 ELSE 1 END "
            + "WHERE id = #{id} AND status <> 3 "
            + "  AND (plan_qty <= 0 OR COALESCE(done_qty, 0) + #{addDone} <= plan_qty)")
    int addReport(@Param("id") Long id, @Param("addDone") BigDecimal addDone, @Param("addNg") BigDecimal addNg);

}
