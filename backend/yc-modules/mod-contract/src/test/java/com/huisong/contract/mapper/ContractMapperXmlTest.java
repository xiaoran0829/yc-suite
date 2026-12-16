package com.huisong.contract.mapper;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 合同 Mapper XML 静态校验。
 *
 * 起因：`LIMIT #{pageSize} OFFSET #{pageSize} * (#{pageNum}-1)` 在 MySQL 里是 1064 语法错
 * （OFFSET 只吃整数常量或参数），线上合同列表直接 500。这里加一道静态检查，
 * 防止「在 LIMIT/OFFSET 里做算术」再次出现。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
class ContractMapperXmlTest {

    private static final Path XML = Path.of("src/main/resources/mapper/ContractMapper.xml");

    private String xml() throws IOException {
        return Files.readString(XML, StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("分页 SQL：偏移量走参数，不在 OFFSET 里做算术")
    void offsetMustBeParameter() throws IOException {
        String sql = xml();
        assertTrue(sql.contains("LIMIT #{q.pageSize} OFFSET #{offset}"),
                "合同分页应为 LIMIT #{q.pageSize} OFFSET #{offset}（偏移量 Java 侧算好）");
        // 只看真正的 SQL：先剥掉 XML 注释（注释里会出现反面示例）
        String sqlOnly = sql.replaceAll("(?s)<!--.*?-->", "");
        assertFalse(Pattern.compile("(?s)(LIMIT|OFFSET)[^<]*\\*").matcher(sqlOnly).find(),
                "LIMIT/OFFSET 子句里不允许出现乘法等算术表达式");
    }

    @Test
    @DisplayName("计数 SQL 与列表 SQL 过滤条件一致（否则 total 与 rows 对不上）")
    void countFiltersMatchPageFilters() throws IOException {
        String sql = xml();
        String count = sql.substring(sql.indexOf("id=\"countContract\""), sql.indexOf("id=\"sumByStatus\""));
        for (String cond : new String[]{"q.keyword", "q.category", "q.status", "q.ownerId",
                "q.minAmount", "q.maxAmount", "dataScopeSql"}) {
            assertTrue(count.contains(cond), "计数条件缺少 " + cond + "，会导致 total 与列表不一致");
        }
    }
}
