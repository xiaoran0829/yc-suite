package com.huisong.migration;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 迁移脚本检查：把「迁移目录的规矩」变成可执行断言，避免人工 review 漏项。
 * 不连库、不依赖环境，纯文件校验，CI 可跑。
 */
class MigrationScriptsTest {

    private static final Path MIGRATION_DIR = Paths.get("src/main/resources/db/migration");
    /** V<版本>__<小写下划线描述>.sql */
    private static final Pattern NAME = Pattern.compile("^V\\d+__[a-z0-9_]+\\.sql$");
    /**
     * 新迁移只收全时间戳版本号（yyyyMMddHHmmss，14 位）。
     * 背景：基线登记成 20261012（比今天 10-05 还大），后续要是还按“日期”编版本，
     * 比如 20261006，比基线小 → Flyway 直接当老版本跳过，永远不执行。全时间戳是纯数字且恒大于 20261012，不会撞窗。
     */
    private static final Pattern TIMESTAMP_NAME = Pattern.compile("^V\\d{14}__[a-z0-9_]+\\.sql$");
    /**
     * 历史遗留脚本：已手工应用/已进库，改名会被 Flyway 当成新脚本重放，所以白名单放行、保持原名。
     * V20261012 是运维手工跑过的 OA 迁移，PR 已把它登记为基线，不得重跑。
     */
    private static final List<String> LEGACY = List.of(
            "V1__m1_baseline.sql",
            "V20261012__oa_notice_apply.sql",
            "V20261013__oa_apply_biz_type_index.sql");

    @Test
    void 迁移目录存在且非空() throws IOException {
        assertTrue(Files.isDirectory(MIGRATION_DIR), "缺少迁移目录：" + MIGRATION_DIR.toAbsolutePath());
        assertFalse(files().isEmpty(), "迁移目录为空");
    }

    @Test
    void 迁移文件名规范且版本号唯一() throws IOException {
        // 注意：不拿「文件名字典序」当版本序。老脚本 8 位（V20261013）、新脚本 14 位时间戳
        // （V20261005190000），字典序下后者反而在前，而数值上后者更大。Flyway 自己按数值排序执行，
        // 所以这里只校验命名规范与版本号唯一；「新迁移版本必须更大」由下面的时间戳用例把关。
        Map<Long, String> byVersion = new HashMap<>();
        for (Path f : files()) {
            String name = f.getFileName().toString();
            assertTrue(NAME.matcher(name).matches(),
                    "命名不符 V<版本>__<小写下划线描述>.sql：" + name);
            long version = Long.parseLong(name.substring(1, name.indexOf("__")));
            String duplicate = byVersion.put(version, name);
            assertNull(duplicate, "版本号重复（Flyway 会直接报错）：" + duplicate + " / " + name);
        }
    }

    @Test
    void 新迁移一律用全时间戳版本号() throws IOException {
        List<Path> legacy = files().stream()
                .filter(p -> LEGACY.contains(p.getFileName().toString()))
                .collect(Collectors.toList());
        assertEquals(LEGACY.size(), legacy.size(),
                "历史脚本白名单与实际文件对不上，别随手改老脚本名：" + legacy);

        long maxLegacy = 20261013L; // 老脚本里的最大版本，新脚本必须比它大
        for (Path f : files()) {
            String name = f.getFileName().toString();
            if (LEGACY.contains(name)) {
                continue;
            }
            assertTrue(TIMESTAMP_NAME.matcher(name).matches(),
                    "新迁移必须用全时间戳 VyyyyMMddHHmmss__desc.sql（避开基线 20261012 的撞窗）：" + name);
            long v = Long.parseLong(name.substring(1, name.indexOf("__")));
            assertTrue(v > maxLegacy,
                    "新迁移版本必须大于历史最大版本 " + maxLegacy + "，否则会被 Flyway 当老版本跳过：" + name);
        }
    }

    @Test
    void 每个迁移都要写明回滚方式() throws IOException {
        for (Path f : files()) {
            String text = Files.readString(f, StandardCharsets.UTF_8);
            assertTrue(text.contains("回滚"),
                    f.getFileName() + " 必须写明回滚方式（Flyway 社区版无 undo，回滚靠《迁移说明》+ U 脚本）");
        }
    }

    @Test
    void 迁移脚本不得包含建库语句() throws IOException {
        for (Path f : files()) {
            String text = Files.readString(f, StandardCharsets.UTF_8);
            assertFalse(text.matches("(?s).*^\\s*CREATE DATABASE .*"),
                    f.getFileName() + " 不应包含 CREATE DATABASE（连接串已指定库，迁移账号无建库权限）");
        }
    }

    @Test
    void 迁移脚本不得包含USE换库语句() throws IOException {
        // 血的教训：V20261013 副本曾带 `USE yc_suite;`，空库重放时 DDL 被重定向到线上库
        // （指向 yc_suite_test 跑，语句实际落在 yc_suite）——报 “Duplicate key name” 才发现。
        // 连接串已指定目标库，脚本里再 USE 会把迁移写到别的库，必须禁。
        for (Path f : files()) {
            String text = Files.readString(f, StandardCharsets.UTF_8);
            assertFalse(text.matches("(?s).*^\\s*USE\\s+\\S+.*"),
                    f.getFileName() + " 不应包含 USE 换库语句（会把迁移重定向到别的库，空库重放会污染线上）");
        }
    }

    /**
     * 本任务（P1 流程设计器）新增迁移：正向必为 14 位全时间戳、副本带「勿手改」生成标记，
     * 且回滚副本（**非-R** 命名 U*.sql，2026-10-08 改）必须成对存在。命名规范用例，防 review 漏项。
     */
    @Test
    void 流程定义迁移命名合规且回滚副本成对存在() throws IOException {
        List<String> bases = List.of(
                "V20261014093000__wf_def_graph_v2",
                "V20261015093000__wf_def_menu_perms");
        Path rollbackDir = Paths.get("src/main/resources/db/rollback");
        assertTrue(Files.isDirectory(rollbackDir), "缺少回滚目录：" + rollbackDir.toAbsolutePath());
        for (String base : bases) {
            String migName = base + ".sql";
            Path mig = MIGRATION_DIR.resolve(migName);
            assertTrue(Files.isRegularFile(mig), "缺正向迁移：" + migName);
            assertTrue(TIMESTAMP_NAME.matcher(migName).matches(),
                    "新迁移必须用 14 位全时间戳 VyyyyMMddHHmmss__desc.sql：" + migName);
            String firstLine = Files.readAllLines(mig, StandardCharsets.UTF_8).get(0);
            assertTrue(firstLine.contains("Flyway 副本") && firstLine.contains("勿手改"),
                    migName + " 应由 code/sql/flyway-sync.sh 生成（首行含「Flyway 副本（勿手改）」）：" + firstLine);
            String version = base.substring(1, base.indexOf("__"));
            String desc = base.substring(base.indexOf("__") + 2);
            // 2026-10-08（令 CEO-20261007-18 ②）：回滚副本改【非-R】命名——
            // Flyway 中 R 前缀 = Repeatable，一旦 rollback 目录被误加进 locations 会被自动执行（破坏性）。
            Path rb = rollbackDir.resolve("U" + version + "__" + desc + ".sql");
            assertTrue(Files.isRegularFile(rb), "缺回滚副本（应为非-R 命名 U<ver>__<desc>.sql）：" + rb.getFileName());
        }
        try (Stream<Path> s = Files.list(rollbackDir)) {
            List<String> rFiles = s.map(p -> p.getFileName().toString())
                    .filter(n -> n.startsWith("R") && n.endsWith(".sql"))
                    .sorted().collect(Collectors.toList());
            assertTrue(rFiles.isEmpty(),
                    "回滚目录不得存在 R 前缀脚本（Flyway repeatable 误执行风险）：" + rFiles);
        }
    }

    private List<Path> files() throws IOException {
        try (Stream<Path> s = Files.list(MIGRATION_DIR)) {
            return s.filter(p -> p.getFileName().toString().endsWith(".sql"))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                    .collect(Collectors.toList());
        }
    }
}
