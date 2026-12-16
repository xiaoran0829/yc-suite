# 文档目录

本目录存放随源码附带的工程文档。项目总体说明、目录结构、社区版限制与许可证见根目录 [README.md](../README.md)。

- 数据库变更：`sql/migration` 增量脚本 + `sql/rollback` 回滚脚本 + Flyway 副本（`backend/yc-api/src/main/resources/db/migration`）。
- 部署说明：见 `deploy/` 下脚本与说明；本地验证配置示例在 `deploy/verify/`。
