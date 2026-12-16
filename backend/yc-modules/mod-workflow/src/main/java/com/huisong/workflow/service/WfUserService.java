package com.huisong.workflow.service;

import com.huisong.workflow.dto.DeptOption;
import com.huisong.workflow.dto.UserOption;

import java.util.List;

/**
 * 转办选人支持（只读）。
 *
 * 仅服务「转办」弹窗的远程模糊搜索，不承载任何写操作。
 *
 * @author 老周
 * @since 2026-10-07
 */
public interface WfUserService {

    /**
     * 模糊搜索可选人员。
     *
     * @param keyword       模糊词（姓名/账号，数字时兼作 id 兜底），可空
     * @param deptId        限定部门，可空；为空时默认取 currentUserId 所属部门（同部门选人）
     * @param limit         返回条数，默认 20、上限 20
     * @param currentUserId 当前登录人，用于 deptId 缺省时兜底同部门，可空
     */
    List<UserOption> searchUserOptions(String keyword, Long deptId, Integer limit, Long currentUserId);

    /** 全部启用部门（扁平列表）。 */
    List<DeptOption> listDeptOptions();
}
