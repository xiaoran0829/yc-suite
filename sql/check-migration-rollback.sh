#!/usr/bin/env bash
# ============================================================
# check-migration-rollback.sh —— 迁移/回滚配对完整性检查
# 用法：./check-migration-rollback.sh <code 仓库根目录>
# 退出码：0 = 全部配对；1 = 存在缺失
# 目的：杜绝「46 个迁移全部可回滚」这类无证据结论。
# ============================================================
set -uo pipefail

ROOT="${1:-.}"
MIG="$ROOT/sql/migration"
RB="$ROOT/sql/rollback"

[ -d "$MIG" ] || { echo "找不到 $MIG" >&2; exit 2; }
[ -d "$RB" ]  || { echo "找不到 $RB" >&2; exit 2; }

# 从迁移文件名提取版本号：V20261215140000__xxx.sql -> 20261215140000
ver_of() { basename "$1" | sed -E 's/^[VRU]?([0-9]+)__.*/\1/'; }

declare -A mig_ver
while IFS= read -r f; do
  v="$(ver_of "$f")"; [ -n "$v" ] && mig_ver["$v"]="$(basename "$f")"
done < <(ls "$MIG"/*.sql 2>/dev/null)

declare -A rb_ver
while IFS= read -r f; do
  v="$(ver_of "$f")"; [ -n "$v" ] && rb_ver["$v"]="$(basename "$f")"
done < <(ls "$RB"/*.sql 2>/dev/null)

missing=()
for v in "${!mig_ver[@]}"; do
  [ -n "${rb_ver[$v]:-}" ] || missing+=("$v  ${mig_ver[$v]}")
done

echo "迁移脚本：${#mig_ver[@]} 个"
echo "回滚脚本：${#rb_ver[@]} 个"

if [ ${#missing[@]} -eq 0 ]; then
  echo "结果：全部配对 ✔"
  exit 0
fi

echo "结果：缺失 ${#missing[@]} 个回滚 —"
printf '%s\n' "${missing[@]}" | sort
exit 1
