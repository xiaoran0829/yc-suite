package com.huisong.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huisong.workflow.entity.WfInstance;
import org.apache.ibatis.annotations.Mapper;

/**
 * 流程实例数据访问。
 *
 * @author 老周
 * @since 2026-10-08
 */
@Mapper
public interface WfInstanceMapper extends BaseMapper<WfInstance> {
}
