package com.huisong.workflow.service.impl;

import com.huisong.workflow.dto.DeptOption;
import com.huisong.workflow.dto.UserOption;
import com.huisong.workflow.mapper.WfUserMapper;
import com.huisong.workflow.service.WfUserService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.List;

/**
 * 转办选人实现（只读）。
 *
 * 三个约束落在这一层，保证入参脏数据不会把 SQL 打歪：
 * 1) limit 归一：空/非正 → 默认 20；超过上限 → 夹到 20（防拉全表）。
 * 2) keyword trim 后为空 → 传 null，SQL 里 <if> 不打 like 条件。
 * 3) keyword 为纯数字时兼作 id 兜底匹配（方便按工号/用户ID 直接定位）。
 *
 * @author 老周
 * @since 2026-10-07
 */
@Service
public class WfUserServiceImpl implements WfUserService {

    /** 默认返回条数 */
    static final int DEFAULT_LIMIT = 20;
    /** 返回条数硬上限 */
    static final int MAX_LIMIT = 20;

    private final WfUserMapper wfUserMapper;

    public WfUserServiceImpl(WfUserMapper wfUserMapper) {
        this.wfUserMapper = wfUserMapper;
    }

    @Override
    public List<UserOption> searchUserOptions(String keyword, Long deptId, Integer limit, Long currentUserId) {
        int size = normalizeLimit(limit);
        String kw = StringUtils.hasText(keyword) ? keyword.trim() : null;
        Long kwId = parseId(kw);

        // 同部门语义：未显式指定部门时，默认落到当前登录人所属部门
        Long effectiveDeptId = deptId;
        if (effectiveDeptId == null && currentUserId != null) {
            effectiveDeptId = wfUserMapper.selectDeptIdByUserId(currentUserId);
        }

        List<UserOption> list = wfUserMapper.searchUsers(kw, kwId, effectiveDeptId, size);
        return list == null ? Collections.emptyList() : list;
    }

    @Override
    public List<DeptOption> listDeptOptions() {
        List<DeptOption> list = wfUserMapper.listDepts();
        return list == null ? Collections.emptyList() : list;
    }

    /** limit 归一：空/非正取默认，超上限夹取 */
    static int normalizeLimit(Integer limit) {
        if (limit == null || limit <= 0) {
            return DEFAULT_LIMIT;
        }
        return Math.min(limit, MAX_LIMIT);
    }

    /** keyword 可解析为数字时给出 id 兜底值，否则 null */
    static Long parseId(String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return null;
        }
        try {
            return Long.valueOf(keyword.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
