package com.huisong.contract.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huisong.contract.entity.CtItem;
import org.apache.ibatis.annotations.Mapper;

/**
 * 合同明细数据访问。
 *
 * 明细没做逻辑删除，改合同时整体删了重插，避免和历史审批快照对不上。
 *
 * @author 阿May
 * @since 2026-10-25
 */
@Mapper
public interface CtItemMapper extends BaseMapper<CtItem> {
}
