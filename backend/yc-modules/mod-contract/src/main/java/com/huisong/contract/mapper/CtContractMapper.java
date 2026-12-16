package com.huisong.contract.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huisong.contract.dto.ContractQuery;
import com.huisong.contract.entity.CtContract;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 合同数据访问。
 *
 * 复杂查询走 XML（resources/mapper/ContractMapper.xml），
 * 单表增删改查直接用 BaseMapper，别重复造。
 *
 * @author 阿May
 * @since 2026-10-11
 */
@Mapper
public interface CtContractMapper extends BaseMapper<CtContract> {

    /**
     * 分页查询（带数据权限由拦截器注入的 dataScopeSql）。
     */
    List<CtContract> selectContractPage(@Param("q") ContractQuery query,
                                        @Param("dataScopeSql") String dataScopeSql,
                                        @Param("offset") long offset);

    long countContract(@Param("q") ContractQuery query,
                       @Param("dataScopeSql") String dataScopeSql);

    /**
     * 按合同状态聚合，用于台账/看板。
     */
    List<Map<String, Object>> sumByStatus(@Param("tenantId") Long tenantId);
}
