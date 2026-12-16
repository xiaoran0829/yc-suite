#!/usr/bin/env bash
# ============================================================
# YC Suite 数据库迁移入口（Flyway · 独立命令，不随应用启动）
# 用法：  ./flyway.sh info        # 看已应用/待执行
#         ./flyway.sh validate    # 校验校验和
#         ./flyway.sh migrate     # 执行待迁移
#         ./flyway.sh repair      # 修复历史表（失败标记等）
# 凭据：  默认读 /opt/yc-suite/yc-migrate.env（600，仅 yc_suite.* 的 DDL，无 GRANT/SUPER）
#         可用 YC_MIGRATE_ENV=/path/to/xxx.env 覆盖；明文不回显、不入库。
# 约定：  既有库基线版本 = 已应用的最高迁移版本（当前 20261012 = OA 迁移）。
#         该数字在 pom / application.yml / 本脚本三处，本脚本会做一致性自检，防止改漏。
# ============================================================
set -euo pipefail
BASELINE=20261012
CMD=${1:-info}
HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/.." && pwd)

case "$CMD" in info|validate|migrate|repair|baseline) ;; *) echo "❌ 不支持的子命令：$CMD（用 info/validate/migrate/repair）"; exit 2 ;; esac

ENVF=${YC_MIGRATE_ENV:-/opt/yc-suite/yc-migrate.env}
[ -f "$ENVF" ] || { echo "❌ 缺少迁移凭据文件：$ENVF"; exit 2; }
# 逐行解析（不用 `.` 直接 source）：env 文件里的 JDBC URL 含 `&`，不加引号时 source 会把
# 值拆成后台命令（变量丢失/被截断）。这里按行取字面值，既兼容带引号也兼容不带引号。
while IFS= read -r line || [ -n "$line" ]; do
  case "$line" in
    ''|'#'*) continue ;;
    [A-Za-z_]*=*) name=${line%%=*}; val=${line#*=}
                  # 去掉成对首尾引号（如有）
                  case "$val" in \"*\") val=${val#\"}; val=${val%\"};; \'*\') val=${val#\'}; val=${val%\'};; esac
                  # 环境变量优先：shell 里显式传的同名变量可覆盖文件值（用于空库重放/演练，如
                  # YC_DB_MIGRATE_URL=jdbc:mysql://127.0.0.1:3306/yc_suite_test?... deploy/flyway.sh migrate）
                  if [ -n "${!name:-}" ]; then echo "  · $name 由环境变量覆盖（不改 env 文件）"; continue; fi
                  export "$name=$val" ;;
  esac
done < "$ENVF"
: "${YC_DB_MIGRATE_URL:?env 缺 YC_DB_MIGRATE_URL}"
: "${YC_DB_MIGRATE_USER:?env 缺 YC_DB_MIGRATE_USER}"
: "${YC_DB_MIGRATE_PWD:?env 缺 YC_DB_MIGRATE_PWD}"

# --- 三处基线版本一致性自检（改漏就报错，不带着不一致去连库） ---
pom_bv=$(sed -n 's|.*<baselineVersion>\([0-9]*\)</baselineVersion>.*|\1|p' "$ROOT/backend/pom.xml" | head -1)
yml_bv=$(sed -n 's|.*baseline-version:[[:space:]]*\([0-9]*\).*|\1|p' "$ROOT/backend/yc-api/src/main/resources/application.yml" | head -1)
for pair in "pom:${pom_bv:-空}" "yml:${yml_bv:-空}" "脚本:$BASELINE"; do :; done
if [ "$pom_bv" != "$BASELINE" ] || [ "$yml_bv" != "$BASELINE" ]; then
  echo "❌ 基线版本不一致：pom=${pom_bv:-空} yml=${yml_bv:-空} 脚本=$BASELINE"; exit 3
fi

echo "▶ flyway:$CMD · 库=$(echo "$YC_DB_MIGRATE_URL" | sed -E 's|\?.*||') · 用户=$YC_DB_MIGRATE_USER · 基线=$BASELINE"

# --- 基线下限 + 命名预检（产品负责人 2026-10-05 口径：基线须 ≥ 20261012；新迁移一律 14 位全时间戳） ---
if [ "$BASELINE" -lt 20261012 ]; then
  echo "❌ 基线 $BASELINE < 20261012：会把已手工应用的 OA 迁移当待应用重放（建表冲突）"; exit 4
fi
LEGACY=" V1__m1_baseline.sql V20261012__oa_notice_apply.sql V20261013__oa_apply_biz_type_index.sql "
badname=""
for f in "$ROOT"/backend/yc-api/src/main/resources/db/migration/V*.sql; do
  [ -e "$f" ] || continue
  b=$(basename "$f")
  case "$LEGACY" in *" $b "*) continue ;; esac
  case "$b" in V[0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9]__*.sql) ;; *) badname="$badname $b" ;; esac
done
if [ -n "$badname" ]; then
  echo "❌ 新迁移命名不合规（须 VyyyyMMddHHmmss__desc.sql，避免小于基线 20261012 被静默跳过）：$badname"; exit 4
fi
cd "$ROOT/backend"
# -N：只跑根项目（聚合 pom），不递归到子模块——迁移命令不需要业务模块依赖
exec mvn -N "flyway:$CMD"
