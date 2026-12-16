package com.huisong.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huisong.workflow.entity.WfDef;
import org.apache.ibatis.annotations.Mapper;

/**
 * 流程定义数据访问。
 *
 * @author 老周
 * @since 2026-10-21
 */
@Mapper
public interface WfDefMapper extends BaseMapper<WfDef> {
}
