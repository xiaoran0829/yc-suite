package com.huisong.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huisong.workflow.entity.WfRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 流转记录数据访问。
 *
 * @author 老周
 * @since 2026-10-21
 */
@Mapper
public interface WfRecordMapper extends BaseMapper<WfRecord> {

    /**
     * 统计某实例在指定节点上被退回的次数（M3 U1 第 20 条：只落 SQL 形状，不落语义结论）。
     *
     * <p><b>形状口径</b>（CEO 21:0x 裁决书 §一.1 的「{@code COALESCE} 回退 1」）：</p>
     * <ul>
     *   <li>{@code action = 'return'}：只数退回，不数 {@code submit}/{@code agree}/{@code reject}/
     *       {@code transfer}/{@code revoke}/{@code cc}；</li>
     *   <li>{@code node_key IS NOT NULL}：无节点归属的行不参与计数。此处判的是
     *       <b>COALESCE 之后的生效值</b>，不是 {@code record.node_key} 单列——若写成
     *       {@code record.node_key IS NOT NULL}，任务侧兜底分支会被永久短路，与 COALESCE 的要求自相矛盾；</li>
     *   <li>{@code LEFT JOIN yc_wf_task}：{@code submit}/{@code revoke} 等实例级动作的 {@code task_id} 为 NULL，
     *       <b>必须</b>用 LEFT JOIN 才不会被内连接丢掉（丢行比少算更危险：会让上限判定悄悄放宽）；</li>
     *   <li>{@code COALESCE(record.node_key, task.node_key)}：记录自身没写 {@code node_key} 时退回任务侧取值。</li>
     * </ul>
     *
     * <p><b>已知边界（不得含糊）</b>：兜底仅对「{@code record.node_key} 为 NULL 的存量行」降级为不可算——
     * 存量 58 条的 {@code yc_wf_task.node_key} 亦为 NULL，兜底取不到值，<b>不产生假计数</b>；
     * 存量不计数、不报错、不追溯。</p>
     *
     * <p><b>未验声明</b>：本接口当前只有<b>形状</b>被断（反射读本注解文本）。三分支语义
     * （记录有值 / 任务有值 / 双 NULL）需要真库，归 U2 执行，配 {@code M3-DEF-*} 之后单独提交；
     * 在 U2 跑出结果前，任何「回退值已验 / 三分支已验证」的说法都不成立。</p>
     *
     * @param instanceId 流程实例 ID
     * @param nodeKey    节点 key（来源节点口径，与 return 记录的 {@code node_key} 同源）
     * @return 命中次数
     */
    @Select("SELECT COUNT(*) FROM yc_wf_record record "
            + "LEFT JOIN yc_wf_task task ON task.id = record.task_id "
            + "WHERE record.instance_id = #{instanceId} "
            + "AND record.action = 'return' "
            + "AND COALESCE(record.node_key, task.node_key) IS NOT NULL "
            + "AND COALESCE(record.node_key, task.node_key) = #{nodeKey}")
    int countReturnsByNodeKey(@Param("instanceId") Long instanceId, @Param("nodeKey") String nodeKey);
}
