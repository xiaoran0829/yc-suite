package com.huisong.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huisong.crm.entity.CrmCustomer;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 客户数据访问。
 *
 * @author 小林
 * @since 2026-10-19
 */
@Mapper
public interface CrmCustomerMapper extends BaseMapper<CrmCustomer> {

    /**
     * 放入公海：清空归属人、记录入海时间。
     */
    @Update("UPDATE yc_crm_customer SET owner_id = NULL, in_sea = 1, sea_in_time = NOW() "
            + "WHERE id = #{id} AND del_flag = 0")
    int moveToSea(Long id);

    /**
     * 公海领取/分配：写归属人、出公海。
     * 带 in_sea = 1 条件，防两个人同时点领取抢同一家。
     */
    @Update("UPDATE yc_crm_customer SET owner_id = #{ownerId}, in_sea = 0, sea_in_time = NULL "
            + "WHERE id = #{id} AND in_sea = 1 AND del_flag = 0")
    int takeFromSea(@Param("id") Long id, @Param("ownerId") Long ownerId);
}
