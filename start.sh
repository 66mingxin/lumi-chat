#!/usr/bin/env bash
set -e
cd "$(dirname "$0")/server"
command -v node >/dev/null 2>&1 || { echo "请先安装 Node.js 22 LTS"; exit 1; }
( sleep 1.5; command -v open >/dev/null && open http://localhost:3000 || true ) &
node --no-warnings server.js
