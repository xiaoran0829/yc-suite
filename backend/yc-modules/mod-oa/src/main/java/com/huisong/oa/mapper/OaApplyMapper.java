package com.huisong.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huisong.oa.entity.OaApply;
import org.apache.ibatis.annotations.Mapper;

/**
 * OA 申请单数据访问。
 *
 * @author 小林
 * @since 2026-10-19
 */
@Mapper
public interface OaApplyMapper extends BaseMapper<OaApply> {
}
