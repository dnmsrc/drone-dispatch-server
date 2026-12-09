#!/usr/bin/env bash
# 通过 Docker 容器执行 mysql 客户端。
# 背景：本机 D:\environment\mysql 已移除，宿主机不再有 mysql 可执行文件，
# 回归脚本里的 sql() 助手改为经此包装在容器内执行，参数与用法完全兼容：
#   ./mysql-docker.sh -uapp -pXXX -N -B drone_dispatch <<<"SELECT 1;"
# 容器名可用 MYSQL_CONTAINER 覆盖（默认 drone-dispatch-mysql）。
set -euo pipefail

export PATH="/d/environment/docker/resources/bin:${PATH}"

if ! command -v docker >/dev/null 2>&1; then
  echo "mysql-docker.sh: docker CLI 未找到，请确认 Docker Desktop 已启动" >&2
  exit 127
fi

exec docker exec -i "${MYSQL_CONTAINER:-drone-dispatch-mysql}" mysql "$@"