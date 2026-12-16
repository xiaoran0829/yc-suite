# db/rollback/ —— 回滚 SQL「分发包」说明（2026-10-08 定）

> **本目录仅为随制品分发的只读副本，不是权威来源。**
> **权威回滚脚本 = `sql/rollback/U<version>__<desc>.sql`（P1 两文件：`U20261014093000` / `U20261015093000`）。**
> 运维执行回滚一律取 `sql/rollback/U*.sql`（`specs/rollback-P1-window-20261007.sh` 即按此路径）。

## 命名与语义（防 Flyway repeatable 误伤）
- 本目录文件一律用 **`U…` 前缀**（不再用 `R…`）。
- **原因**：Flyway 中 `R` 前缀 = **Repeatable 迁移**，一旦 `db/rollback` 被误加入 `locations`，`R*.sql` 会被**自动执行 = 破坏性**。
- 现网 `locations` **仅** `classpath:db/migration`（`application.yml` + `pom.xml` flyway-maven-plugin 均为单一条目）⇒ 本目录**永不**被扫描。
- **铁律：`flyway.locations` 永不含 `rollback` 目录。** 任何改动 locations 须走审批 + 复核。

## 冗余副本
- P1 两文件与 `sql/rollback/U*` **SQL 体逐字节一致，仅头注释不同**。
- 如需删除本目录冗余副本 → **删除类操作，先报 CEO 批**。
