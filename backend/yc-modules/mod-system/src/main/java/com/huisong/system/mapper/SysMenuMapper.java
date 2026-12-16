package com.huisong.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huisong.system.entity.SysMenu;
import org.apache.ibatis.annotations.Mapper;

/**
 * 菜单数据访问。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
@Mapper
public interface SysMenuMapper extends BaseMapper<SysMenu> {
}
