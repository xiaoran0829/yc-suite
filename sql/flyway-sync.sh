#!/usr/bin/env bash
# Flyway 迁移副本 生成/校验 工具
#   副本 = 1 行标记 + 源文件（仅删去 CREATE DATABASE / USE yc_suite 行），其余逐字节一致
# 用法： ./flyway-sync.sh           校验（默认，不改文件）
#        ./flyway-sync.sh --write   按源文件重新生成副本
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
MIG="$HERE/../backend/yc-api/src/main/resources/db/migration"
MARK="-- Flyway 副本（勿手改）：源 = code/sql/%s ；生成/校验：code/sql/flyway-sync.sh"
HEAD_LINES=2   # 副本头部行数：1 标记行 + 1 回滚说明行
strip() { sed -E '/^[[:space:]]*CREATE DATABASE /d; /^[[:space:]]*USE yc_suite;/d' "$1"; }
gen() { # $1=源相对路径 $2=副本名 $3=回滚说明
  SRC="$HERE/$1"; DST="$MIG/$2"
  { printf -- "$MARK\n" "$1"; printf -- "-- 回滚：%s\n" "$3"; strip "$SRC"; } > "$DST"
}
chk() {
  SRC="$HERE/$1"; DST="$MIG/$2"
  [ -f "$DST" ] || { echo "❌ 缺副本 $2"; return 1; }
  strip "$SRC" > /tmp/.fw_src; tail -n +$((HEAD_LINES+1)) "$DST" > /tmp/.fw_dst
  if diff -q /tmp/.fw_src /tmp/.fw_dst >/dev/null; then echo "✅ $2 ← $1 正文逐字节一致"; else echo "❌ $2 与 $1 不一致:"; diff /tmp/.fw_src /tmp/.fw_dst | head -20; return 1; fi
}
if [ "${1:-}" = "--write" ]; then
  gen yc_suite_schema.sql                     V1__m1_baseline.sql \
      "基线不做迁移回滚；整库重建走备份 yc_suite-pre-*.sql（见 DB-MIGRATION.md）"
  gen migration/V20261012__oa_notice_apply.sql V20261012__oa_notice_apply.sql \
      "见本文件头部回滚块 / code/sql/rollback/"
  gen migration/V20261013__oa_apply_biz_type_index.sql V20261013__oa_apply_biz_type_index.sql \
      "见本文件头部回滚块 / code/sql/rollback/"
  gen migration/V20261006130000__sys_menu_align.sql V20261006130000__sys_menu_align.sql \
      "见本文件头部回滚块 / code/sql/rollback/"
  gen migration/V20261005190000__sys_menu_perms_seed.sql V20261005190000__sys_menu_perms_seed.sql \
      "见本文件头部回滚块 / code/sql/rollback/"
  gen migration/V20261005193000__sys_dept_menu_perms.sql V20261005193000__sys_dept_menu_perms.sql \
      "见本文件头部回滚块 / code/sql/rollback/"
  gen migration/V20261005200000__sys_role_dept.sql V20261005200000__sys_role_dept.sql \
      "见本文件头部回滚块 / code/sql/rollback/"
  gen migration/V20261005210000__crm_opportunity_dept_id.sql V20261005210000__crm_opportunity_dept_id.sql \
      "见本文件头部回滚块 / code/sql/rollback/"
  gen migration/V20261014093000__wf_def_graph_v2.sql V20261014093000__wf_def_graph_v2.sql \
      "见本文件头部回滚块 / code/sql/rollback/"
  gen migration/V20261015093000__wf_def_menu_perms.sql V20261015093000__wf_def_menu_perms.sql \
      "见本文件头部回滚块 / code/sql/rollback/"
  gen migration/V20261015180000__wf_task_record_graph.sql V20261015180000__wf_task_record_graph.sql \
      "见本文件头部回滚块 / code/sql/rollback/"
  echo "已重新生成副本"
fi
rc=0
chk yc_suite_schema.sql                   V1__m1_baseline.sql || rc=1
chk migration/V20261012__oa_notice_apply.sql V20261012__oa_notice_apply.sql || rc=1
chk migration/V20261013__oa_apply_biz_type_index.sql V20261013__oa_apply_biz_type_index.sql || rc=1
chk migration/V20261005190000__sys_menu_perms_seed.sql V20261005190000__sys_menu_perms_seed.sql || rc=1
chk migration/V20261005193000__sys_dept_menu_perms.sql V20261005193000__sys_dept_menu_perms.sql || rc=1
chk migration/V20261005200000__sys_role_dept.sql V20261005200000__sys_role_dept.sql || rc=1
chk migration/V20261005210000__crm_opportunity_dept_id.sql V20261005210000__crm_opportunity_dept_id.sql || rc=1
chk migration/V20261006130000__sys_menu_align.sql V20261006130000__sys_menu_align.sql || rc=1
chk migration/V20261014093000__wf_def_graph_v2.sql V20261014093000__wf_def_graph_v2.sql || rc=1
chk migration/V20261015093000__wf_def_menu_perms.sql V20261015093000__wf_def_menu_perms.sql || rc=1
chk migration/V20261015180000__wf_task_record_graph.sql V20261015180000__wf_task_record_graph.sql || rc=1
exit $rc
