package com.huisong.workflow.mapper;

import com.huisong.workflow.dto.DeptOption;
import com.huisong.workflow.dto.UserOption;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 转办选人的只读数据访问。
 *
 * 刻意不走 mod-system 的 SysUserMapper/SysDeptMapper：workflow 不新增对 mod-system 的依赖，
 * 这里直接以 @Select 只读命中两张**已存在**的表（yc_sys_user / yc_sys_dept），
 * 只取选人需要的列，绝不带出 password 等敏感字段。
 *
 * 注：本 Mapper 只做 SELECT，永不写库。
 *
 * @author 老周
 * @since 2026-10-07
 */
@Mapper
public interface WfUserMapper {

    /**
     * 模糊搜索可选人员。
     *
     * keyword 命中 nickname/username（LIKE），keywordId 非空时额外按 id 精确兜底；
     * deptId 非空时限定该部门；仅返回启用（status=1）且未逻辑删除（del_flag=0）的用户。
     *
     * @param keyword   模糊词（调用方已 trim，空则传 null）
     * @param keywordId keyword 可解析为数字时的 id 兜底值，否则 null
     * @param deptId    限定部门，可空
     * @param limit     返回条数上限（调用方已夹取到 1..20）
     */
    @Select("<script>"
            + "SELECT u.id AS id, u.nickname AS nickname, u.username AS username, "
            + "       u.dept_id AS deptId, d.dept_name AS deptName "
            + "FROM yc_sys_user u "
            + "LEFT JOIN yc_sys_dept d ON d.id = u.dept_id "
            + "WHERE u.del_flag = 0 AND u.status = 1 "
            + "<if test='deptId != null'> AND u.dept_id = #{deptId} </if>"
            + "<if test='keyword != null and keyword != \"\"'>"
            + "  AND ( u.nickname LIKE CONCAT('%', #{keyword}, '%') "
            + "        OR u.username LIKE CONCAT('%', #{keyword}, '%') "
            + "        <if test='keywordId != null'> OR u.id = #{keywordId} </if> ) "
            + "</if>"
            + "ORDER BY u.id ASC LIMIT #{limit}"
            + "</script>")
    List<UserOption> searchUsers(@Param("keyword") String keyword,
                                 @Param("keywordId") Long keywordId,
                                 @Param("deptId") Long deptId,
                                 @Param("limit") int limit);

    /** 按用户查其所属部门ID（转办默认同部门时用，只读）。找不到或未挂部门返回 null。 */
    @Select("SELECT dept_id FROM yc_sys_user WHERE id = #{userId} LIMIT 1")
    Long selectDeptIdByUserId(@Param("userId") Long userId);

    /** 全部启用部门（扁平列表）。 */
    @Select("SELECT id AS id, dept_name AS name, parent_id AS parentId "
            + "FROM yc_sys_dept WHERE del_flag = 0 AND status = 1 ORDER BY sort ASC, id ASC")
    List<DeptOption> listDepts();
}
