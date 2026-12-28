# YC Suite V1.2 社区版（慧淞信息技术一体化企业管理系统）

> 面向中小微企业的私有化一体化管理系统：OA 办公协同、审批流、合同、客户 CRM、进销存 ERP、生产 MES、财务与系统管理。
> 技术栈：Spring Boot 3 + MyBatis-Plus + MySQL 8 + Redis / Vue 3 + Vite + Element Plus / uni-app / Electron。

本仓库为 **社区版** 源码，采用 **AGPL-3.0** 许可证；商业版（闭源授权）另提供。

V1.2 的下载安装方式见[官网下载页](https://hskj.net/download.html)，发行改动见[版本说明](docs/RELEASE-V1.2.md)。

## 社区版与商业版的区别

| 能力 | 社区版（本仓库） | 商业版 |
|---|---|---|
| 办公协同 OA、审批流、合同、客户 CRM、进销存 ERP、生产 MES、财务、系统管理 | ✅ | ✅ |
| 用户数上限 | **20 人**（无授权文件默认按社区版运行） | 按授权（100 人 / 不限） |
| 部署形态 | 单租户 | 多租户平台管理（租户隔离/切换） |
| 商城 / 商品 / 库存调整 | ❌ | ✅ |
| 支付中心 / 退款 / 渠道管理 | ❌ | ✅ |
| 公众号管理（菜单/粉丝/素材/消息） | ❌ | ✅ |
| 企业微信 SCRM（客户/群/SOP/活码/员工/标签） | ❌ | ✅ |
| 真实第三方通道对接（微信支付/支付宝/公众号/企微） | ❌ | ✅（凭据由客户提供） |
| 官网演示单点登录（demo-sso） | ❌ | ✅ |

> 说明：社区版代码中不包含上述商业模块的源码；`tenant_id` 保留为数据模型字段用于兼容，但社区版固定单租户（`yc.tenant.enabled=false`），不提供租户管理与租户登录入口。

## 社区版限制（License）

- 未放置授权文件时按 **社区版** 运行：`LicenseService.COMMUNITY_MAX_USERS = 20`，新增用户超过 20 会被拒绝（409），已有数据不受影响。
- 社区版永久免费、不限使用时间；数据完全保存在你自己的服务器，可随时备份。
- 商业版授权按版本（月付/季付/年付/源码买断）提供，详见官网 https://hskj.net/ 。
- 不得删除或修改代码中的版权/许可声明；基于社区版的衍生分发需遵守 AGPL-3.0。

## 目录结构

```
backend/            后端（Spring Boot 3 多模块）
  yc-common/          公共能力（返回值、异常、安全工具）
  yc-framework/       技术设施（安全、数据权限、拦截器、配置）
  yc-modules/         业务模块：mod-system / mod-workflow / mod-oa / mod-contract / mod-crm / mod-erp / mod-mes / mod-fin
  yc-api/             启动入口（聚合打包为一个 jar）
frontend/           PC 管理端（Vue3 + Vite + Element Plus）
mobile/             移动端（uni-app：H5 / 微信小程序）
desktop/            桌面端（Electron）
deploy/             部署脚本（Docker Compose / Nginx / Flyway）
sql/                数据库基线 + 增量迁移 + 回滚脚本
docs/               随源码附带的工程文档
```

## 快速开始（开发环境）

```bash
# 1) 数据库：MySQL 8（库名 yc_suite，utf8mb4）
#    基线脚本 + 增量迁移在 sql/ 下，可用 deploy/flyway.sh
#    生产/本地数据库连接通过环境变量覆盖（见 backend/yc-api/src/main/resources/application*.yml）：
#      YC_DB_URL / YC_DB_USER / YC_DB_PWD / YC_REDIS_HOST / YC_REDIS_PORT / YC_REDIS_PWD / YC_JWT_SECRET
#    首次启动会按部署配置初始化管理员（YC_ADMIN_PWD）。

# 2) 后端（JDK 17 + Maven）
cd backend && mvn -q -DskipTests package && java -jar yc-api/target/yc-api.jar

# 3) 前端 PC（Node 18+ / pnpm）
cd frontend && pnpm install && pnpm dev

# 4) 移动端（uni-app）
cd mobile && pnpm install && pnpm dev:mp-weixin
```

> 社区版默认单租户、登录页无需租户编码；`YC_TENANT_ENABLED=false` 为默认值。
> 社区版不提供 `site/` 官网与 `demo-sso` 演示单点登录，官网见 https://hskj.net/ 。

## 开发规范

- 数据库变更走 `sql/migration` 增量脚本（同步维护 `sql/rollback` 回滚与 Flyway 副本），禁止直接改基线。
- 提交信息格式：`<type>(<scope>): <subject>`。
- 任何密钥、口令、生产配置严禁写入源码或仓库；本地配置参考 `.env.example`。

## 许可证

社区版代码采用 [AGPL-3.0](LICENSE)。商业版授权（闭源使用、去版权、更多用户/多租户/商业模块）请联系：ransongsheng0829@gmail.com
第三方组件许可见 [NOTICE](NOTICE)。
