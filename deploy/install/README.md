# YC Suite 安装说明

> 慧淞信息技术一体化企业管理系统 · 单机版

## 一、环境要求

| 项 | 要求 |
| --- | --- |
| 系统 | Linux（Ubuntu 20.04+ / Debian 11+ / CentOS 7+） |
| CPU / 内存 | 2 核 2G 起，推荐 2 核 4G |
| 磁盘 | 20G 起（数据库与附件随时间增长） |
| 软件 | Docker 20.10+ 与 docker compose v2 |
| 端口 | 80（可用 --port 改） |

## 二、安装（3 条命令）

```bash
tar xzf yc-suite-1.0.0.tar.gz && cd yc-suite-1.0.0
sudo ./install.sh            # 默认装到 /opt/yc-suite，端口 80
# 或：sudo ./install.sh --dir /data/yc --port 8088
```

安装完成后终端会打印访问地址与管理员密码。首次启动日志里也会打一次（只打一次）。

**未拿到授权 file 时按社区版运行**：20 用户上限，功能不减。

## 三、授权

1. 登录 → 系统管理 → 运维台 → 授权，复制「机器码」；
2. 把机器码发给厂商，收到 `license.lic`；
3. 放到安装目录（`/opt/yc-suite/license.lic`），`docker compose restart yc-api` 生效。

## 四、常用操作

| 操作 | 命令 |
| --- | --- |
| 查看状态 | `cd /opt/yc-suite && docker compose ps` |
| 看后端日志 | `docker compose logs -f yc-api` |
| 重启 | `docker compose restart` |
| 升级 | 替换 `app/yc-api.jar` 与 `app/dist`，然后 `docker compose up -d --build` |
| 备份数据库 | `docker compose exec -T yc-mysql mysqldump -uroot -p$MYSQL_ROOT_PWD yc_suite > backup.sql` |
| 卸载 | `docker compose down`（加 `-v` 会删数据，谨慎） |

## 五、目录结构

```
/opt/yc-suite/
├── .env                  # 数据库/JWT 口令（自动生成，权限 600）
├── docker-compose.yml
├── Dockerfile.app
├── nginx.conf
├── app/yc-api.jar        # 后端
├── app/dist              # 前端静态资源
├── data/mysql            # 数据库数据
├── data/redis
├── logs/                 # 应用日志
├── uploads/              # 附件
└── license.lic           # 授权文件（可选）
```

## 六、故障排查

| 现象 | 处理 |
| --- | --- |
| 8080/80 端口占用 | `sudo ./install.sh --port 8088` |
| 后端起不来 | `docker compose logs --tail 100 yc-api`，多半是数据库没起来或口令不对 |
| 页面 502 | 后端还没就绪，等 1-2 分钟后刷新 |
| 登录提示密码错误 | 见 `logs/` 首次启动日志里的初始密码，或重置：`docker compose down && 删 data/mysql` 重装（会丢数据） |
