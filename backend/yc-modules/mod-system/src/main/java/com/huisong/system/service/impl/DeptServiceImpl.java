package com.huisong.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huisong.common.constant.CommonConstants;
import com.huisong.common.exception.BizException;
import com.huisong.system.dto.DeptNode;
import com.huisong.system.entity.SysDept;
import com.huisong.system.entity.SysUser;
import com.huisong.system.mapper.SysDeptMapper;
import com.huisong.system.mapper.SysUserMapper;
import com.huisong.system.service.DeptService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 部门业务实现。
 *
 * 组织树三条硬规则：不能挂到自己或自己的子孙下、同层不能重名、
 * 有子部门或在编用户的部门不能删（否则挂空）。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
@Service
public class DeptServiceImpl implements DeptService {

    private static final Logger log = LoggerFactory.getLogger(DeptServiceImpl.class);

    private static final long ROOT = 0L;

    private final SysDeptMapper deptMapper;
    private final SysUserMapper userMapper;

    public DeptServiceImpl(SysDeptMapper deptMapper, SysUserMapper userMapper) {
        this.deptMapper = deptMapper;
        this.userMapper = userMapper;
    }

    @Override
    public List<DeptNode> tree() {
        List<SysDept> all = deptMapper.selectList(new LambdaQueryWrapper<SysDept>()
                .orderByAsc(SysDept::getSort)
                .orderByAsc(SysDept::getId));
        Map<Long, DeptNode> index = new HashMap<>(all.size());
        for (SysDept dept : all) {
            index.put(dept.getId(), toNode(dept));
        }
        List<DeptNode> roots = new ArrayList<>();
        for (SysDept dept : all) {
            DeptNode node = index.get(dept.getId());
            DeptNode parent = dept.getParentId() == null ? null : index.get(dept.getParentId());
            if (parent == null) {
                // 父节点不在结果里（如父被停用/删除）当根，避免整棵树丢节点
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }

    private DeptNode toNode(SysDept dept) {
        DeptNode node = new DeptNode();
        node.setId(dept.getId());
        node.setParentId(dept.getParentId());
        node.setDeptName(dept.getDeptName());
        node.setLeaderId(dept.getLeaderId());
        node.setSort(dept.getSort());
        node.setStatus(dept.getStatus());
        return node;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(SysDept dept) {
        if (!StringUtils.hasText(dept.getDeptName())) {
            throw new BizException(400, "部门名称不能为空");
        }
        Long parentId = dept.getParentId() == null ? ROOT : dept.getParentId();
        if (parentId != ROOT && deptMapper.selectById(parentId) == null) {
            throw new BizException(404, "上级部门不存在");
        }
        ensureNameUnique(parentId, dept.getDeptName(), null);
        dept.setId(null);
        dept.setParentId(parentId);
        if (dept.getStatus() == null) {
            dept.setStatus(CommonConstants.STATUS_ENABLED);
        }
        if (dept.getSort() == null) {
            dept.setSort(0);
        }
        deptMapper.insert(dept);
        log.info("新建部门 id={} name={} parent={}", dept.getId(), dept.getDeptName(), parentId);
        return dept.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(SysDept dept) {
        if (dept.getId() == null) {
            throw new BizException(400, "部门 id 不能为空");
        }
        SysDept db = deptMapper.selectById(dept.getId());
        if (db == null) {
            throw new BizException(404, "部门不存在");
        }
        if (StringUtils.hasText(dept.getDeptName())) {
            Long parentId = dept.getParentId() == null ? db.getParentId() : dept.getParentId();
            ensureNameUnique(parentId, dept.getDeptName(), dept.getId());
        }
        if (dept.getParentId() != null && !dept.getParentId().equals(db.getParentId())) {
            if (dept.getParentId().equals(dept.getId())) {
                throw new BizException(400, "上级部门不能是自己");
            }
            if (isDescendant(dept.getId(), dept.getParentId())) {
                throw new BizException(400, "上级部门不能是自己的子部门（会成环）");
            }
            if (dept.getParentId() != ROOT && deptMapper.selectById(dept.getParentId()) == null) {
                throw new BizException(404, "上级部门不存在");
            }
        }
        deptMapper.updateById(dept);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (deptMapper.selectById(id) == null) {
            throw new BizException(404, "部门不存在");
        }
        Long children = deptMapper.selectCount(new LambdaQueryWrapper<SysDept>()
                .eq(SysDept::getParentId, id));
        if (children != null && children > 0) {
            throw new BizException(409, "该部门下有子部门，请先处理子部门");
        }
        Long users = userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getDeptId, id));
        if (users != null && users > 0) {
            throw new BizException(409, "该部门下还有用户，请先调整用户归属");
        }
        deptMapper.deleteById(id);
        log.info("删除部门 id={}", id);
    }

    /** 同层重名检查，excludeId 用于修改时排除自身 */
    private void ensureNameUnique(Long parentId, String name, Long excludeId) {
        LambdaQueryWrapper<SysDept> wrapper = new LambdaQueryWrapper<SysDept>()
                .eq(SysDept::getParentId, parentId)
                .eq(SysDept::getDeptName, name);
        if (excludeId != null) {
            wrapper.ne(SysDept::getId, excludeId);
        }
        Long count = deptMapper.selectCount(wrapper);
        if (count != null && count > 0) {
            throw new BizException(400, "同级下已存在同名部门：" + name);
        }
    }

    /** targetId 是否在 id 的子树里（用 parent 链向上爬，避免递归查库） */
    private boolean isDescendant(Long id, Long targetId) {
        Long cursor = targetId;
        int guard = 0;
        while (cursor != null && cursor != ROOT && guard++ < 64) {
            if (cursor.equals(id)) {
                return true;
            }
            SysDept node = deptMapper.selectById(cursor);
            cursor = node == null ? null : node.getParentId();
        }
        return false;
    }
}
