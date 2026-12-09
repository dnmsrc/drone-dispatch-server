#!/usr/bin/env bash
# 通过 Docker 容器执行 mysql 客户端。
# 背景：本机 D:\\environment\\mysql 已移除，宿主机不再有 mysql 可执行文件，
# 回归脚本里的 sql() 助手改为经此包装在容器内执行，参数与用法完全兼容：
#   ./mysql-docker.sh -uapp -pXXX -N -B drone_dispatch <<<"SELECT 1;"
# 容器名可用 MYSQL_CONTAINER 覆盖（默认 drone-dispatch-mysql）。
set -euo pipefail

CONTAINER="${MYSQL_CONTAINER:-drone-dispatch-mysql}"

# 优先用 docker.exe，其次才是 PATH 里的 docker。
# 原因：Docker Desktop 的安装目录里同时有 `docker`（无扩展名）和 `docker.exe`。
# 在 WSL 下，无扩展名那个会被 CLI 判定为「本发行版未开启 WSL 集成」并直接报错
# （Error response from daemon: The command 'docker' could not be found in this WSL 2 distro），
# 而 docker.exe 经 WSL interop 调用可以正常工作。不要 unset WSL_INTEROP/WSL_DISTRO_NAME，
# 它们是 interop 的关键变量，清掉反而会破坏调用链。
for _e in /mnt/d/environment/docker/resources/bin/docker.exe \
          /d/environment/docker/resources/bin/docker.exe \
          /mnt/c/Program\ Files/Docker/Docker/resources/bin/docker.exe \
          /c/Program\ Files/Docker/Docker/resources/bin/docker.exe; do
  if [ -x "$_e" ]; then
    exec "$_e" exec -i "$CONTAINER" mysql "$@"
  fi
done

# 兜底：PATH 里已有可用的 docker（例如 Docker Desktop 开启了 WSL 集成，或自定义安装）
if command -v docker >/dev/null 2>&1; then
  exec docker exec -i "$CONTAINER" mysql "$@"
fi

echo "mysql-docker.sh: docker 未找到（Docker Desktop 未启动，或安装路径不在预期位置）" >&2
exit 127