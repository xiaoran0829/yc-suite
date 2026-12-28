#!/usr/bin/env bash
# ============================================================
# YC Suite 社区版安装脚本
#
# 用法：
#   sudo ./install.sh                     # 默认装到 /opt/yc-suite，端口 80
#   sudo ./install.sh --dir /data/yc --port 8088
#   sudo ./install.sh --dry-run           # 只生成文件，不启动（用于验证）
#
# 做的事：检查环境 → 生成随机口令 → 写 compose/nginx → 起容器 → 等健康 → 打印访问信息
# 依赖：Docker 20.10+ 与 docker compose v2
# ============================================================
set -euo pipefail

APP_NAME="YC Suite"
APP_DIR="/opt/yc-suite"
DIR_SPECIFIED=0
HTTP_PORT="80"
DRY_RUN=0
PKG_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

while [ $# -gt 0 ]; do
  case "$1" in
    --dir)
      [ "$#" -ge 2 ] && [ -n "$2" ] || { echo '--dir 需要目录参数' >&2; exit 2; }
      APP_DIR="$2"; DIR_SPECIFIED=1; shift 2 ;;
    --port)
      [ "$#" -ge 2 ] || { echo '--port 需要端口参数' >&2; exit 2; }
      HTTP_PORT="$2"; shift 2 ;;
    --dry-run) DRY_RUN=1; shift ;;
    -h|--help)
      sed -n '2,14p' "${BASH_SOURCE[0]}" | sed 's/^# \?//'
      exit 0 ;;
    *) echo "未知参数：$1"; exit 1 ;;
  esac
done

say() { printf '\033[1;34m[YC]\033[0m %s\n' "$*"; }
die() { printf '\033[1;31m[YC] 失败：\033[0m%s\n' "$*" >&2; exit 1; }
[[ "$HTTP_PORT" =~ ^[0-9]{1,5}$ ]] && (( 10#$HTTP_PORT >= 1 && 10#$HTTP_PORT <= 65535 )) || die '端口必须在 1 到 65535 之间'
HTTP_PORT=$((10#$HTTP_PORT))
umask 077

# ---------- 1. 环境检查 ----------
if [ "$DRY_RUN" = 1 ]; then
  say "dry-run：跳过 Docker 环境检查"
else
  command -v docker >/dev/null 2>&1 || die "未安装 Docker。请先执行：curl -fsSL https://get.docker.com | sh"
  docker compose version >/dev/null 2>&1 || die "缺少 docker compose v2（docker-compose 旧版不支持）"
  docker info >/dev/null 2>&1 || die "Docker 未运行或当前用户不在 docker 组。请用 sudo 运行本脚本，或执行：sudo usermod -aG docker $USER"
fi
[ -f "$PKG_DIR/app/yc-api.jar" ] || die "发行包缺少 app/yc-api.jar"
[ -d "$PKG_DIR/app/dist" ] || die "发行包缺少 app/dist（前端静态资源）"

FREE_MB=$(df -Pm "$(dirname "$APP_DIR")" 2>/dev/null | awk 'NR==2{print $4}' || echo 0)
[ "${FREE_MB:-0}" -ge 3000 ] || say "警告：剩余磁盘不足 3G（当前 ${FREE_MB}MB），数据库增长可能受影响"

# ---------- 2. 生成目录与口令 ----------
if [ "$DRY_RUN" = 1 ]; then
  if [ "$DIR_SPECIFIED" = 0 ]; then
    APP_DIR=$(mktemp -d "${TMPDIR:-/tmp}/yc-install-dryrun.XXXXXXXX")
  elif [ -e "$APP_DIR" ] || [ -L "$APP_DIR" ]; then
    die '模拟安装要求使用新目录'
  fi
fi
mkdir -p "$APP_DIR"/{data/mysql,data/redis,logs,app}
APP_DIR=$(cd "$APP_DIR" && pwd -P)
say "安装目录：$APP_DIR"

rand() { openssl rand -hex 48 2>/dev/null | head -c "${1:-24}"; }

if [ -f "$APP_DIR/.env" ]; then
  say "检测到已有 .env，沿用现有口令（升级安装）"
  # shellcheck disable=SC1091
  . "$APP_DIR/.env"
else
  # 访问地址（用于 CORS 白名单与安装完成提示）
  SRV_IP=$(hostname -I 2>/dev/null | awk '{print $1}')
  [ -n "${SRV_IP:-}" ] || SRV_IP=127.0.0.1
  MYSQL_ROOT_PWD=$(rand 24)
  YC_DB_PWD=$(rand 20)
  YC_REDIS_PWD=$(rand 20)
  YC_JWT_SECRET=$(rand 40)
  ADMIN_PWD=$(rand 12)
  cat > "$APP_DIR/.env" <<ENV
# YC Suite 环境变量（自动生成，请勿外传）
MYSQL_ROOT_PWD=${MYSQL_ROOT_PWD}
YC_DB_USER=yc_app
YC_DB_PWD=${YC_DB_PWD}
YC_REDIS_PWD=${YC_REDIS_PWD}
YC_JWT_SECRET=${YC_JWT_SECRET}
YC_ADMIN_PWD=${ADMIN_PWD}
HTTP_PORT=${HTTP_PORT}
YC_CORS_ORIGINS=http://${SRV_IP}:${HTTP_PORT},http://localhost:${HTTP_PORT},http://127.0.0.1:${HTTP_PORT}
ENV
  [ "${#YC_JWT_SECRET}" -ge 32 ] || die "JWT 密钥生成异常（长度 ${#YC_JWT_SECRET} < 32）"
  # license 文件先占位：compose 只读挂载时若文件不存在会被建成目录
  [ -f "$APP_DIR/license.lic" ] || : > "$APP_DIR/license.lic"
  chmod 600 "$APP_DIR/.env"
fi

# ---------- 3. 拷制品 ----------
cp -f "$PKG_DIR/app/yc-api.jar" "$APP_DIR/app/yc-api.jar"
rm -rf "$APP_DIR/app/dist" && cp -a "$PKG_DIR/app/dist" "$APP_DIR/app/dist"

# ---------- 4. 写编排与反代 ----------
sed -e "s#__APP_DIR__#$APP_DIR#g" -e "s#__HTTP_PORT__#$HTTP_PORT#g" \
  "$PKG_DIR/templates/docker-compose.yml.tpl" > "$APP_DIR/docker-compose.yml"
sed -e "s#__HTTP_PORT__#$HTTP_PORT#g" \
  "$PKG_DIR/templates/nginx.conf.tpl" > "$APP_DIR/nginx.conf"
cp -f "$PKG_DIR/templates/Dockerfile.app" "$APP_DIR/Dockerfile.app"
say "已生成 docker-compose.yml / nginx.conf / Dockerfile.app"

if [ "$DRY_RUN" = 1 ]; then
  say "dry-run 结束（未启动容器）。文件在 $APP_DIR"
  exit 0
fi

# ---------- 5. 启动 ----------
cd "$APP_DIR"
say "拉取镜像并启动（首次约 3-8 分钟，取决于网速）…"
docker compose up -d --build

# ---------- 6. 等健康 ----------
say "等待后端就绪…"
for i in $(seq 1 60); do
  # 用登录接口探活：返回 HTTP 200（哪怕业务 code 是 401）即说明后端已就绪
  CODE=$(curl -s -o /dev/null -m 3 -w '%{http_code}' -X POST \
    -H 'Content-Type: application/json' \
    -d '{"username":"__health__","password":"x"}' \
    "http://127.0.0.1:${HTTP_PORT}/api/v1/auth/login" || true)
  if [ "$CODE" = "200" ]; then
    READY=1; break
  fi
  sleep 3
done
[ "${READY:-0}" = 1 ] || {
  echo "-------- yc-api 日志尾部 --------"
  docker compose logs --tail 40 yc-api || true
  die "后端未在 3 分钟内就绪，请把上面的日志发给我们"
}

# ---------- 7. 完成 ----------
IP=$(hostname -I 2>/dev/null | awk '{print $1}')
[ -n "${IP:-}" ] || IP="<服务器IP>"
cat <<DONE

============================================================
 $APP_NAME 安装完成
------------------------------------------------------------
 访问地址： http://${IP}:${HTTP_PORT}/
 管理员：   admin
 初始密码： ${YC_ADMIN_PWD:-（见 $APP_DIR/.env 里的 YC_ADMIN_PWD）}
------------------------------------------------------------
 安装目录： $APP_DIR
 环境变量： $APP_DIR/.env（含数据库/JWT 口令，权限 600）
 重启：     cd $APP_DIR && docker compose restart
 升级：     替换 app/yc-api.jar 后 docker compose up -d --build
 卸载：     cd $APP_DIR && docker compose down -v（会删库，谨慎）
------------------------------------------------------------
 文档： $PKG_DIR/docs/（运维手册、实施清单、数据库字典、接口清单）
 授权：运维台 → 授权，把「机器码」发给厂商获取 license 文件
============================================================
DONE
