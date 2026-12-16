package com.huisong.system.service;

import com.huisong.system.dto.DeptNode;
import com.huisong.system.entity.SysDept;

import java.util.List;

/**
 * 部门业务。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
public interface DeptService {

    /** 部门树（根为 parent_id=0） */
    List<DeptNode> tree();

    Long create(SysDept dept);

    void update(SysDept dept);

    void delete(Long id);
}
