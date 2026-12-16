package com.huisong.workflow.service;

import com.huisong.workflow.dto.DeptOption;
import com.huisong.workflow.dto.UserOption;
import com.huisong.workflow.mapper.WfUserMapper;
import com.huisong.workflow.service.impl.WfUserServiceImpl;
import org.apache.ibatis.annotations.Select;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 转办选人（users/options）单元测试。
 *
 * 不连库：mapper 全 mock，校验 service 层的入参归一（limit 夹取、keyword trim、数字兜底 id、
 * 同部门缺省）以及 @Select 只读 SQL 的静态约束（命中已存在的表、仅取启用且未删用户）。
 *
 * @author 老周
 * @since 2026-10-07
 */
class WfUserServiceImplTest {

    private WfUserMapper wfUserMapper;
    private WfUserServiceImpl service;

    @BeforeEach
    void setUp() {
        wfUserMapper = Mockito.mock(WfUserMapper.class);
        service = new WfUserServiceImpl(wfUserMapper);
    }

    @Test
    @DisplayName("limit 超上限夹到20，keyword 去空格，未传部门时默认落到当前登录人部门")
    void searchUserOptions_clampTrimAndSameDept() {
        when(wfUserMapper.selectDeptIdByUserId(1L)).thenReturn(10L);
        when(wfUserMapper.searchUsers(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.anyInt()))
                .thenReturn(List.of(new UserOption()));

        List<UserOption> result = service.searchUserOptions("  张  ", null, 100, 1L);

        assertEquals(1, result.size());
        ArgumentCaptor<String> kw = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Long> kwId = ArgumentCaptor.forClass(Long.class);
        ArgumentCaptor<Long> dept = ArgumentCaptor.forClass(Long.class);
        ArgumentCaptor<Integer> limit = ArgumentCaptor.forClass(Integer.class);
        verify(wfUserMapper).searchUsers(kw.capture(), kwId.capture(), dept.capture(), limit.capture());
        assertEquals("张", kw.getValue());
        assertNull(kwId.getValue());
        // 同部门语义：deptId 缺省时由当前用户兜底解析为 10
        assertEquals(10L, dept.getValue());
        assertEquals(20, limit.getValue());
    }

    @Test
    @DisplayName("纯数字 keyword 兼作 id 兜底；显式 deptId 时不再回查当前用户部门")
    void searchUserOptions_numericKeywordAndExplicitDept() {
        when(wfUserMapper.searchUsers(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.anyInt()))
                .thenReturn(List.of());

        service.searchUserOptions("12", 8L, null, 1L);

        ArgumentCaptor<String> kw = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Long> kwId = ArgumentCaptor.forClass(Long.class);
        ArgumentCaptor<Long> dept = ArgumentCaptor.forClass(Long.class);
        ArgumentCaptor<Integer> limit = ArgumentCaptor.forClass(Integer.class);
        verify(wfUserMapper).searchUsers(kw.capture(), kwId.capture(), dept.capture(), limit.capture());
        assertEquals("12", kw.getValue());
        assertEquals(12L, kwId.getValue());
        assertEquals(8L, dept.getValue());
        assertEquals(20, limit.getValue()); // limit 为空 → 默认 20
        // 显式给了 deptId，不应再回查当前用户部门
        verify(wfUserMapper, Mockito.never()).selectDeptIdByUserId(Mockito.anyLong());
    }

    @Test
    @DisplayName("空 keyword 传 null；mapper 返回 null 时 service 兜底空列表")
    void searchUserOptions_blankKeywordAndNullResult() {
        when(wfUserMapper.searchUsers(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.anyInt()))
                .thenReturn(null);

        List<UserOption> result = service.searchUserOptions("   ", null, 5, null);

        assertTrue(result.isEmpty());
        verify(wfUserMapper).searchUsers(eq(null), eq(null), eq(null), eq(5));
    }

    @Test
    @DisplayName("部门下拉：mapper 返回 null 时兜底空列表")
    void listDeptOptions_nullResult() {
        when(wfUserMapper.listDepts()).thenReturn(null);
        assertTrue(service.listDeptOptions().isEmpty());

        DeptOption d = new DeptOption();
        d.setId(1L);
        when(wfUserMapper.listDepts()).thenReturn(List.of(d));
        assertEquals(1, service.listDeptOptions().size());
    }

    @Test
    @DisplayName("@Select 静态校验：只读命中已存在表、仅取启用/未删用户、带 LIMIT")
    void mapperSqlStaticConstraints() throws Exception {
        String usersSql = selectSqlOf("searchUsers");
        assertTrue(usersSql.contains("yc_sys_user"), "必须查已存在的 yc_sys_user");
        assertTrue(usersSql.contains("u.status = 1"), "仅返回启用用户");
        assertTrue(usersSql.contains("u.del_flag = 0"), "排除逻辑删除用户");
        assertTrue(usersSql.contains("LIMIT"), "必须带条数上限");
        assertTrue(usersSql.contains("yc_sys_dept"), "部门名走已存在的 yc_sys_dept");
        // 敏感列不得出现在选人 SQL 里
        assertTrue(!usersSql.contains("password"), "选人结果不得带出 password");

        String deptSql = selectSqlOf("listDepts");
        assertTrue(deptSql.contains("yc_sys_dept"));
        assertTrue(deptSql.contains("status = 1"));
    }

    private String selectSqlOf(String methodName) throws Exception {
        for (Method m : WfUserMapper.class.getDeclaredMethods()) {
            if (m.getName().equals(methodName)) {
                Select select = m.getAnnotation(Select.class);
                return String.join(" ", select.value());
            }
        }
        throw new IllegalStateException("找不到方法 " + methodName);
    }
}
