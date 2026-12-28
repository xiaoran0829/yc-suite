#!/usr/bin/env bash
# ============================================================
# 生成发行包：build/yc-suite-<version>.tar.gz
#
# 用法： ./make-release.sh 1.2.0
# 前置： backend 已 mvn package、frontend 已 pnpm build
# ============================================================
set -euo pipefail

VER="${1:-1.2.0}"
[[ "$VER" =~ ^[0-9]+\.[0-9]+\.[0-9]+([.-][0-9A-Za-z.-]+)?$ ]] || { echo '版本号无效' >&2; exit 2; }
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT="$(cd "$HERE/.." && pwd)"
OUT="$ROOT/build"
STAGE="$OUT/yc-suite-$VER"

JAR="$ROOT/backend/yc-api/target/yc-api.jar"
DIST="$ROOT/frontend/dist"

[ -f "$JAR" ] || { echo "缺 jar：$JAR（先 cd backend && mvn -DskipTests package）"; exit 1; }
[ -f "$DIST/index.html" ] || { echo "缺前端产物：$DIST（先 cd frontend && pnpm build）"; exit 1; }

for path in "$STAGE" "$STAGE.tar.gz" "$STAGE.tar.gz.sha256"; do
  [ ! -e "$path" ] && [ ! -L "$path" ] || { echo "发行产物已存在：$path" >&2; exit 1; }
done
mkdir -p "$STAGE/app"
cp -f "$JAR" "$STAGE/app/yc-api.jar"
cp -a "$DIST" "$STAGE/app/dist"
cp -f "$HERE/install/install.sh" "$STAGE/install.sh"
cp -a "$HERE/install/templates" "$STAGE/templates"
cp -f "$HERE/install/README.md" "$STAGE/README.md" 2>/dev/null || true
cp -f "$ROOT/LICENSE" "$ROOT/NOTICE" "$ROOT/docs/COMMUNITY.md" "$STAGE/"
if [ -f "$ROOT/docs/RELEASE-V1.2.md" ]; then
  cp -f "$ROOT/docs/RELEASE-V1.2.md" "$STAGE/"
fi
# 随包交付文档（运维/实施/字典/接口）
DOCS="${YC_DOCS_DIR:-/opt/yc-suite/docs}"
mkdir -p "$STAGE/docs"
for f in 19_实施交付清单.md 20_实施信息收集表.md 21_数据库字典.md 22_接口清单.md 23_运维手册.md; do
  [ -f "$DOCS/$f" ] && cp -f "$DOCS/$f" "$STAGE/docs/"
done
mkdir -p "$STAGE/docs/templates"
cp -f "$DOCS"/templates/*.csv "$STAGE/docs/templates/" 2>/dev/null || true
chmod +x "$STAGE/install.sh"

cd "$OUT"
tar czf "yc-suite-$VER.tar.gz" "yc-suite-$VER"
sha256sum "yc-suite-$VER.tar.gz" > "yc-suite-$VER.tar.gz.sha256"
echo "已生成：$OUT/yc-suite-$VER.tar.gz"
ls -lh "$OUT/yc-suite-$VER.tar.gz" | awk '{print "大小：" $5}'
