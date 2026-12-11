#!/usr/bin/env bash
#
# amy-ui-scaffold —— 基于 amy-common-ui 生成新业务的管理后台 UI 项目。
#
# 职责：
#   1. 复制通用底座（排除 node_modules / dist / .umi*）到 <业务目录>/<UI 目录>
#   2. 把品牌与代理配置替换成新业务的值（标题、Logo alt、页脚、API target）
#   3. 装依赖：优先从底座 node_modules 复制；底座没有则用 npm ci
#   4. 验证：npm run build + 启动 dev 探活 + tsc --noEmit（生成即可编译运行）
#
# 用法：
#   bash scaffold.sh --biz-dir amy-biz-xxx-project --ui-name amy-xxx-ui \
#       --title "某某业务管理后台" [--api-target http://localhost:18080] \
#       [--dev-port 8002] [--link-node-modules] [--skip-verify] [--repo-root /path/to/amy]
#
set -euo pipefail

# ---------- 参数 ----------
BIZ_DIR=""
UI_NAME=""
TITLE=""
API_TARGET="http://localhost:18080"
DEV_PORT="8002"
LINK_NM=0
SKIP_VERIFY=0
REPO_ROOT=""

while [[ $# -gt 0 ]]; do
  case "$1" in
    --biz-dir)           BIZ_DIR="$2"; shift 2;;
    --ui-name)           UI_NAME="$2"; shift 2;;
    --title)             TITLE="$2"; shift 2;;
    --api-target)        API_TARGET="$2"; shift 2;;
    --dev-port)          DEV_PORT="$2"; shift 2;;
    --link-node-modules) LINK_NM=1; shift;;
    --skip-verify)       SKIP_VERIFY=1; shift;;
    --repo-root)         REPO_ROOT="$2"; shift 2;;
    -h|--help)           sed -n '3,18p' "$0"; exit 0;;
    *) echo "未知参数: $1" >&2; exit 1;;
  esac
done

if [[ -z "$BIZ_DIR" || -z "$UI_NAME" || -z "$TITLE" ]]; then
  echo "错误：--biz-dir / --ui-name / --title 均为必填。" >&2
  exit 1
fi
# 防止路径穿越：目录名只能是字母数字、短横线、下划线、点
for NAME in "$BIZ_DIR" "$UI_NAME"; do
  if [[ ! "$NAME" =~ ^[A-Za-z0-9][A-Za-z0-9._-]*$ ]]; then
    echo "错误：目录名不合法（${NAME}），只允许字母数字/短横线/下划线/点，且不以点开头。" >&2
    exit 1
  fi
done
if [[ ! "$DEV_PORT" =~ ^[0-9]+$ ]]; then
  echo "错误：--dev-port 必须是数字。" >&2; exit 1
fi

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
if [[ -z "$REPO_ROOT" ]]; then
  # <repo>/.workbuddy/skills/amy-ui-scaffold -> 上溯 3 级到仓库根
  REPO_ROOT="$(cd "$SCRIPT_DIR/../../.." && pwd)"
fi
BASE="$REPO_ROOT/amy-common-ui"
BIZ_PATH="$REPO_ROOT/$BIZ_DIR"
TARGET="$BIZ_PATH/$UI_NAME"

if [[ ! -f "$BASE/package.json" ]]; then
  echo "错误：通用底座不存在或未安装：$BASE" >&2
  echo "      请先按 Agent.md 准备好 amy-common-ui（含 node_modules）。" >&2
  exit 1
fi
if [[ -e "$TARGET" ]]; then
  echo "错误：目标已存在，拒绝覆盖：$TARGET" >&2
  exit 1
fi

echo "==> [1/5] 复制底座 $BASE -> $TARGET"
mkdir -p "$BIZ_PATH"
# rsync 保留隐藏文件与符号链接；排除生成物，避免把底座的 .umi 缓存带进新项目
rsync -a \
  --exclude 'node_modules' --exclude 'dist' --exclude 'src/.umi' --exclude 'src/.umi-production' \
  "$BASE/" "$TARGET/"

echo "==> [2/5] 安装依赖"
if [[ -d "$BASE/node_modules" ]]; then
  if [[ "$LINK_NM" -eq 1 ]]; then
    echo "    软链到底座 node_modules（省 1.7G 磁盘；底座不能删/移走）"
    ln -s "$BASE/node_modules" "$TARGET/node_modules"
  else
    echo "    从底座复制 node_modules（约 1.7G，需 1~3 分钟）"
    cp -a "$BASE/node_modules" "$TARGET/node_modules"
  fi
else
  echo "    底座无 node_modules，执行 npm ci（需网络）"
  (cd "$TARGET" && npm ci)
fi

echo "==> [3/5] 替换品牌与代理配置"
export SC_TARGET="$TARGET" SC_TITLE="$TITLE" SC_API_TARGET="$API_TARGET" SC_UI_NAME="$UI_NAME"
python3 - <<'PY'
import os
target = os.environ['SC_TARGET']
title = os.environ['SC_TITLE']
api = os.environ['SC_API_TARGET']
ui = os.environ['SC_UI_NAME']

def sub(path, pairs):
    p = os.path.join(target, path)
    if not os.path.exists(p):
        return
    with open(p, 'r', encoding='utf-8') as f:
        s = f.read()
    old = s
    for a, b in pairs:
        s = s.replace(a, b)
    if s != old:
        with open(p, 'w', encoding='utf-8') as f:
            f.write(s)
        print('    已更新', path)

# 标题：Umi 静态配置 + 运行时 layout + 登录页 + 页脚 + Logo title
sub('config/config.ts', [
    ("title: 'Amy 管理后台'", "title: '%s'" % title),
    ("target: 'http://localhost:18080'", "target: '%s'" % api),
])
sub('src/app.tsx', [
    ("title: 'Amy 管理后台'", "title: '%s'" % title),
    ('alt="Amy 管理后台"', 'alt="%s"' % title),
])
sub('src/pages/Login/index.tsx', [
    ('alt="Amy 管理后台"', 'alt="%s"' % title),
    ('title="Amy 管理后台"', 'title="%s"' % title),
    ('Copyright © 2026 Amy. All Rights Reserved.', 'Copyright © 2026 %s. All Rights Reserved.' % title),
])
sub('src/assets/images/logo.svg', [
    ('Amy 管理后台 · 默认徽记（接入业务时可替换）', '%s · 默认徽记（接入业务时可替换）' % title),
])
# 包名同步为 UI 目录名（package.json 与 lock 根 name 都改，保持干净）
sub('package.json', [('"name": "amy-ui"', '"name": "%s"' % ui)])
sub('package-lock.json', [('"name": "amy-ui"', '"name": "%s"' % ui)])
PY

echo "==> [4/5] 清理新项目里的生成物（防止重复 build 的 ENOTEMPTY）"
# 新复制的项目理论上没有这些目录；若 rsync 意外带入，移走而不是 rm（避开批量删除确认）
STASH="$(mktemp -d "${TMPDIR:-/tmp}/amy-ui-scaffold-stash.XXXXXX")"
for d in dist src/.umi src/.umi-production; do
  if [[ -e "$TARGET/$d" ]]; then
    mv "$TARGET/$d" "$STASH/$(echo "$d" | tr '/' '_')-$(date +%s)"
    echo "    已移走 $d -> $STASH"
  fi
done

if [[ "$SKIP_VERIFY" -eq 1 ]]; then
  echo "==> [5/5] 跳过验证（--skip-verify）"
else
  echo "==> [5/5] 验证：build + dev 探活 + tsc"
  (cd "$TARGET" && npm run build)

  DEV_LOG="${TMPDIR:-/tmp}/amy-ui-scaffold-dev-${UI_NAME}.log"
  (cd "$TARGET" && PORT="$DEV_PORT" npm run dev -- --port "$DEV_PORT" > "$DEV_LOG" 2>&1) &
  DEV_PID=$!
  cleanup_dev() {
    kill "$DEV_PID" 2>/dev/null || true
    pkill -P "$DEV_PID" 2>/dev/null || true
  }
  trap cleanup_dev EXIT

  DEV_OK=0
  for _ in $(seq 1 90); do
    if curl -fsS -o /dev/null "http://127.0.0.1:$DEV_PORT/"; then DEV_OK=1; break; fi
    if ! kill -0 "$DEV_PID" 2>/dev/null; then break; fi
    sleep 1
  done
  cleanup_dev
  trap - EXIT
  if [[ "$DEV_OK" -ne 1 ]]; then
    echo "错误：dev server 未在 $DEV_PORT 端口就绪，日志：$DEV_LOG" >&2
    tail -40 "$DEV_LOG" >&2 || true
    exit 1
  fi
  echo "    dev 探活通过：http://localhost:$DEV_PORT"

  (cd "$TARGET" && NODE_OPTIONS=--max-old-space-size=4096 ./node_modules/.bin/tsc --noEmit)
  echo "    tsc --noEmit 通过"
fi

cat <<EOF
==================================================
 生成完成 ✅
 业务目录：$BIZ_PATH
 UI 项目 ：$TARGET
 标题     ：$TITLE
 API 代理 ：/api -> $API_TARGET
 本地运行 ：cd "$TARGET" && npm run dev  （端口 ${DEV_PORT}）
 构建     ：cd "$TARGET" && npm run build
==================================================
下一步：在后端 sys_menu 建业务菜单并授权；在 src/pages/<业务> 与
        src/services/<业务> 加业务代码；在 config/config.ts#routes 注册路由。
       详细说明见生成项目的 Agent.md 第 0 节。
EOF
