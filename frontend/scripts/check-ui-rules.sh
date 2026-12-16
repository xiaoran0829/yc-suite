#!/usr/bin/env bash
# ============================================================
# check-ui-rules.sh —— 前端交付约束的 CI 检查（可本地跑，也可进流水线）
#
# 为什么用 grep 而不是只靠 ESLint：本项目没有 eslint 配置文件，
# 新增依赖风险高；这几条规则用文本检查就能 100% 拦住回流。
#
# 规则：
#   R1 业务页面禁止裸用 ElMessageBox（只能出现在 composables/useFeedback.ts）
#   R2 业务页面禁止直接写 <el-dialog>（应使用统一弹窗组件 AppDialog）
#   R3 标准列宽不允许手写 100/140/150 等魔数（状态/日期/编号列）
#   R4 桌面上不允许出现「确定」二字的破坏性确认按钮文案
#
# 用法：bash scripts/check-ui-rules.sh
# 退出码：0 通过；1 有违规
# ============================================================
set -uo pipefail
cd "$(dirname "$0")/.." || exit 2

fail=0
hit() { printf '\n[%s] %s\n' "$1" "$2"; }

# ---------- R1 裸 ElMessageBox ----------
r1=$(grep -rn "ElMessageBox" src --include='*.vue' --include='*.ts' \
      | grep -v 'src/composables/useFeedback.ts' || true)
if [ -n "$r1" ]; then
  hit R1 "业务页面禁止裸用 ElMessageBox，请改走 useFeedback"
  printf '%s\n' "$r1" | sed 's/^/    /'
  fail=1
fi

# ---------- R2 裸 el-dialog ----------
# 统一弹窗组件落地后再开这条；当前只做统计提示，不阻断。
r2=$(grep -rln "<el-dialog" src/views || true)
if [ -n "$r2" ]; then
  printf '\n[R2-提示] 仍有页面直接使用 <el-dialog>（统一弹窗组件 AppDialog 尚未落地）：%s 个文件\n' "$(printf '%s\n' "$r2" | wc -l)"
fi

# ---------- R3 标准列手写宽度 ----------
r3=$(grep -rnE 'kind="(status|date|code)"' src --include='*.vue' || true)
r3b=$(grep -rnE 'label="(状态|日期|编号|单号)".*width="(100|140|150)"' src/views --include='*.vue' || true)
if [ -n "$r3b" ]; then
  printf '\n[R3-基线] 标准列仍手写宽度 %s 处（ProTable 落地前允许，落地后本规则转为阻断）\n' "$(printf '%s\n' "$r3b" | wc -l)"
fi

# ---------- R4 破坏性确认按钮用「确定」 ----------
r4=$(grep -rnE "confirmButtonText: *'确定'" src --include='*.vue' || true)
if [ -n "$r4" ]; then
  hit R4 "破坏性确认按钮文案请用动词（删除/撤回/停用），不要用「确定」"
  printf '%s\n' "$r4" | sed 's/^/    /'
  fail=1
fi

echo
if [ $fail -eq 0 ]; then
  echo "UI 约束检查：通过"
  exit 0
else
  echo "UI 约束检查：存在违规（见上）"
  exit 1
fi
