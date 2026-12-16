package com.huisong.workflow.mapper;

import com.huisong.workflow.dto.IdName;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;

/**
 * 批量取人名的只读数据访问（详情页处理人/发起人展示）。
 *
 * <p>只 SELECT id/nickname，绝不带出 password 等敏感列；只做批量，禁逐条（卡 §14.1「禁 N+1」）。
 * 刻意不扩 {@link WfUserMapper}：那个 Mapper 是转办选人的口子，权限语义不同，别混。</p>
 *
 * @author 老周
 * @since 2026-10-20
 */
@Mapper
public interface WfPeopleMapper {

    /**
     * 按 id 集合批量取姓名。
     *
     * <p>调用方必须保证 {@code ids} 非空（空集合会拼出 {@code IN ()} 语法错）。</p>
     *
     * @param ids 用户 id 集合（非空）
     * @return id→name 列表；查不到的 id 不返回行
     */
    @Select("<script>"
            + "SELECT u.id AS id, u.nickname AS name "
            + "FROM yc_sys_user u "
            + "WHERE u.id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    List<IdName> selectNamesByIds(@Param("ids") Collection<Long> ids);
}
