package com.huisong.workflow.mapper;

import org.apache.ibatis.annotations.Select;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * U1 第 20 条：退回次数 SQL 的**形状**断言。
 *
 * <p><b>只断形状，不断语义</b>：本工程无 {@code @Select} 之外的库内集成设施（无 H2 / 无 testcontainers /
 * 无 test resources），三分支语义（记录有值 / 任务有值 / 双 NULL）<b>未验</b>，归 U2 配 {@code M3-DEF-*}
 * 之后的最短提交在有库环境执行。此处只保证 SQL 文本不会在下一次改动里悄悄退化。</p>
 */
class WfRecordMapperSelectShapeTest {

    private String countReturnsSql() throws Exception {
        Method m = WfRecordMapper.class.getMethod("countReturnsByNodeKey", Long.class, String.class);
        Select select = m.getAnnotation(Select.class);
        assertNotNull(select, "countReturnsByNodeKey 必须用 @Select 显式给出 SQL");
        StringBuilder sql = new StringBuilder();
        for (String part : select.value()) {
            sql.append(part).append(' ');
        }
        return sql.toString().replaceAll("\\s+", " ").trim();
    }

    @Test
    @DisplayName("退回计数 SQL 形状：LEFT JOIN + COALESCE + action='return' + 生效 node_key 非空 ——"
            + "LEFT JOIN 是必需的，因为 submit/revoke 是实例级动作、task_id 为 NULL，内连接会把它们整行丢掉，"
            + "丢行等于少算、上限判定被悄悄放宽；存量 58 条 record/task 双 NULL 落在条件外，不产生假计数")
    void countReturnsByNodeKeySqlShapeHasLeftJoinCoalesceReturnOnlyAndNonNullEffectiveNodeKey() throws Exception {
        String sql = countReturnsSql();

        // ① LEFT JOIN：submit/revoke 的 task_id 为 NULL，内连接会丢行
        assertTrue(sql.contains("LEFT JOIN yc_wf_task"), sql);
        assertFalse(sql.matches("(?s).*\bINNER\s+JOIN\b.*"), "不得退化成内连接：" + sql);

        // ② 只数 return
        assertTrue(sql.contains("action = 'return'"), sql);

        // ③ 生效 node_key 非空（判 COALESCE 之后的值，不是 record 单列）
        assertTrue(sql.contains("COALESCE(record.node_key, task.node_key)"), sql);
        assertTrue(sql.contains("IS NOT NULL"), sql);
        assertFalse(sql.contains("record.node_key IS NOT NULL"),
                "写成 record.node_key IS NOT NULL 会把任务侧兜底分支永久短路：" + sql);

        // ④ 计数列与入参对齐
        assertTrue(sql.contains("COUNT(*)"), sql);
        assertTrue(sql.contains("#{instanceId}"), sql);
        assertTrue(sql.contains("#{nodeKey}"), sql);
    }
}
