package com.huisong.system.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.huisong.common.exception.BizException;
import com.huisong.system.dto.DeptNode;
import com.huisong.system.entity.SysDept;
import com.huisong.system.entity.SysUser;
import com.huisong.system.mapper.SysDeptMapper;
import com.huisong.system.mapper.SysUserMapper;
import com.huisong.system.service.impl.DeptServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 部门业务单元测试：组织树的三条硬规则。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
class DeptServiceImplTest {

    private SysDeptMapper deptMapper;
    private SysUserMapper userMapper;
    private DeptServiceImpl service;

    @BeforeEach
    void setUp() {
        deptMapper = Mockito.mock(SysDeptMapper.class);
        userMapper = Mockito.mock(SysUserMapper.class);
        service = new DeptServiceImpl(deptMapper, userMapper);
        init(SysDept.class, "dept-test");
        init(SysUser.class, "user-test");
    }

    private void init(Class<?> clazz, String name) {
        if (TableInfoHelper.getTableInfo(clazz) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), name), clazz);
        }
    }

    private SysDept dept(Long id, Long parentId, String name) {
        SysDept d = new SysDept();
        d.setId(id);
        d.setParentId(parentId);
        d.setDeptName(name);
        return d;
    }

    @Test
    @DisplayName("同级重名直接拦掉")
    void createRejectsDuplicateName() {
        when(deptMapper.selectCount(any())).thenReturn(1L);
        BizException ex = assertThrows(BizException.class,
                () -> service.create(dept(null, 0L, "销售部")));
        assertEquals(400, ex.getCode());
        verify(deptMapper, never()).insert(any(SysDept.class));
    }

    @Test
    @DisplayName("上级部门不存在 → 404")
    void createRejectsMissingParent() {
        when(deptMapper.selectById(99L)).thenReturn(null);
        BizException ex = assertThrows(BizException.class,
                () -> service.create(dept(null, 99L, "销售部")));
        assertEquals(404, ex.getCode());
    }

    @Test
    @DisplayName("上级改成自己的子部门 → 400（防成环）")
    void updateRejectsCycle() {
        when(deptMapper.selectById(2L)).thenReturn(dept(2L, 0L, "华东大区"));
        when(deptMapper.selectById(3L)).thenReturn(dept(3L, 2L, "上海办"));
        BizException ex = assertThrows(BizException.class,
                () -> service.update(dept(2L, 3L, null)));
        assertEquals(400, ex.getCode());
    }

    @Test
    @DisplayName("有子部门不给删")
    void deleteRejectedWhenHasChildren() {
        when(deptMapper.selectById(2L)).thenReturn(dept(2L, 0L, "华东大区"));
        when(deptMapper.selectCount(any())).thenReturn(1L);
        BizException ex = assertThrows(BizException.class, () -> service.delete(2L));
        assertEquals(409, ex.getCode());
        verify(deptMapper, never()).deleteById(any(Long.class));
    }

    @Test
    @DisplayName("部门下还有用户不给删")
    void deleteRejectedWhenHasUsers() {
        when(deptMapper.selectById(2L)).thenReturn(dept(2L, 0L, "华东大区"));
        when(deptMapper.selectCount(any())).thenReturn(0L);
        when(userMapper.selectCount(any())).thenReturn(2L);
        BizException ex = assertThrows(BizException.class, () -> service.delete(2L));
        assertEquals(409, ex.getCode());
    }

    @Test
    @DisplayName("树装配：父缺失的节点当根，不丢节点")
    void treeKeepsOrphansAsRoot() {
        when(deptMapper.selectList(any())).thenReturn(List.of(
                dept(1L, 0L, "慧淞信息"),
                dept(2L, 1L, "技术部"),
                dept(3L, 88L, "失联部门")));
        List<DeptNode> roots = service.tree();
        assertEquals(2, roots.size());
        assertEquals("慧淞信息", roots.get(0).getDeptName());
        assertEquals(1, roots.get(0).getChildren().size());
    }
}
