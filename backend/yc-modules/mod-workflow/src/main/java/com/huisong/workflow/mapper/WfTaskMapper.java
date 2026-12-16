package com.huisong.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huisong.workflow.entity.WfTask;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 流程任务数据访问。
 *
 * @author 老周
 * @since 2026-10-08
 */
@Mapper
public interface WfTaskMapper extends BaseMapper<WfTask> {

    /**
     * 实例级行锁：会签收敛判定 + 推进需串行，防止多人同时 agree 双写推进。
     * 由 {@code WorkflowServiceImpl.handle} 在事务内先调用本方法锁实例行。
     *
     * @return 实例 id（不存在返回 null）
     */
    @Select("SELECT id FROM yc_wf_instance WHERE id = #{instanceId} FOR UPDATE")
    Long lockInstance(@Param("instanceId") Long instanceId);

    /**
     * 取某会签组内的全部任务（含已办），按 id 升序。
     */
    @Select("SELECT * FROM yc_wf_task WHERE instance_id = #{instanceId} AND sign_group = #{signGroup} ORDER BY id")
    List<WfTask> selectGroupTasks(@Param("instanceId") Long instanceId, @Param("signGroup") String signGroup);

    /**
     * 取某实例某节点已出现过的会签分组（用于计算 activationSeq）。
     */
    @Select("SELECT DISTINCT sign_group FROM yc_wf_task "
            + "WHERE instance_id = #{instanceId} AND node_key = #{nodeKey} AND sign_group IS NOT NULL")
    List<String> selectDistinctSignGroups(@Param("instanceId") Long instanceId, @Param("nodeKey") String nodeKey);
}
