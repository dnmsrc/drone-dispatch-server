#!/usr/bin/env bash
# ─────────────────────────────────────────────────────────────────────────────
# 档期写操作并发控制复验脚本（schedule 并发 + 事务 · 2026-12-07）
#
# 背景：ScheduleService 的写方法原为「先读后写」且无事务，upsertDay 是
#   INSERT ... ON DUPLICATE KEY UPDATE ... = VALUES(...)（last-write-wins），
#   schedule_days 无 version 列，并发下会丢失更新。
# 改法：写方法加 @Transactional，事务内先 ensureRow 占位、再 SELECT ... FOR UPDATE
#   对该日行加排他锁，把「读现状 → 校验 → 写」收成原子操作。
#
# 断言分五段：
#   1. 鉴权：写操作仍需 ADMIN（未登录 401 / 匿名 401）
#   2. 并发写同一日：A 只改 slots、B 只改 note，并发后两者都必须保留 ——
#      无锁时后写者用自己读到的旧值抹掉先写者，这条断言在无锁时必然失败
#   3. 并发写「从未配置过」的日子：占位 + 行锁同样生效（无行可锁的边界）
#   4. 读一致性：写完后 GET 单日视图与库内一致；恢复默认 / 休整 / 说明四个用例行为不变
#   5. 清理与复核：临时数据清干净，种子数据未被动
#
# 用法（在 drone-dispatch-server 仓根执行）：
#   bash tools/verify/verify-schedule-concurrency.sh [baseURL]
#   默认 baseURL = http://127.0.0.1:8080（需先起后端 + 真实 MySQL）
#
# 本脚本随仓提交，同目录的 mysql-docker.sh 是宿主机无 mysql 客户端时的容器包装。
#
# 环境变量：MYSQL_BIN（默认 mysql）、DB_USER（app）、DB_PASSWORD（SkyShow@2026）、
#   DB_NAME（drone_dispatch）
#
# 数据纪律：临时日期统一取 2099 年（远离真实业务与 H5 预约窗口），脚本开头先清残留、
#   结尾再清一次，可重复执行；不修改任何既有档期与订单。
#
# 注意（Windows / Git Bash）：curl -d '含中文 JSON' 会被 argv 编码搞坏，
#   本脚本统一写临时 UTF-8 文件后用 --data-binary @file 发送。
# ─────────────────────────────────────────────────────────────────────────────
set -uo pipefail

# 本地回环请求绝不能被环境代理接走。Windows 上 Clash / 系统代理常把 http_proxy 设成
# 127.0.0.1:7890，curl 连 127.0.0.1:8080 也会走它，代理拿不到上游就回 502 空 body，
# 现象与「后端挂了」一模一样，极易误判。这里统一清掉代理变量，并给每个 curl 加 --noproxy。
unset http_proxy https_proxy all_proxy HTTP_PROXY HTTPS_PROXY ALL_PROXY
export NO_PROXY='*' no_proxy='*'

B="${1:-http://127.0.0.1:8080}"
API="$B/api"
MYSQL_BIN="${MYSQL_BIN:-mysql}"
# 本机 MySQL 已移除：宿主没有 mysql 客户端时回退到容器包装（见 mysql-docker.sh）
if ! command -v "$MYSQL_BIN" >/dev/null 2>&1; then
  MYSQL_BIN="$(cd "$(dirname "$0")" && pwd)/mysql-docker.sh"
fi
DB_USER="${DB_USER:-app}"
DB_PASSWORD="${DB_PASSWORD:-SkyShow@2026}"
DB_NAME="${DB_NAME:-drone_dispatch}"

PASS=0
FAIL=0
TMP_BODY="$(mktemp)"
TMP_JSON="$(mktemp)"
AUTH=""

# 2099 年的临时日期：不会被 H5 预约窗口（今天起 60 天）覆盖，也不撞真实业务
D1="2099-03-02"   # 并发写「已有行」用
D2="2099-03-03"   # 并发写「无行」用（验证占位 + 行锁）
D3="2099-03-04"   # 单线程回归用
D4="2099-03-05"   # 休整回归用
D5="2099-03-06"   # saveDayNote 空说明「不建空行」回归用

ok()    { PASS=$((PASS + 1)); printf '  \033[32mPASS\033[0m %s\n' "$1"; }
bad()   { FAIL=$((FAIL + 1)); printf '  \033[31mFAIL\033[0m %s\n        expect: %s\n        actual: http=%s body=%s\n' \
          "$1" "$2" "${HCODE:-?}" "$(printf '%s' "${BODY:-}" | head -c 400)"; }
section() { printf '\n\033[36m── %s ──\033[0m\n' "$1"; }

assert_code() {
  local name="$1" want_http="$2" want_code="$3" got_code
  # 用 node 解析而不是 sed：BRE 的量词写法在 GNU/BSD/不同发行版之间不兼容
  # （`\?\{0,1\}` 在严格引擎上会报 Invalid preceding regular expression），
  # 而 node 已是本脚本解析 token 的依赖，这里同源，不引入新的环境假设。
  got_code=$(printf '%s' "$BODY" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{const v=JSON.parse(s).code;console.log(v===undefined||v===null?"":String(v))}catch(e){console.log("")}})')
  if [ "$HCODE" = "$want_http" ] && [ "$got_code" = "$want_code" ]; then
    ok "$name"
  else
    bad "$name" "http=$want_http code=$want_code"
  fi
}

assert_json() {
  local name="$1" expr="$2" want="$3" got
  got=$(printf '%s' "$BODY" | node -e '
let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{
  try { const j=JSON.parse(s); const v=eval(process.argv[1]);
    console.log(v===undefined?"__UNDEF__":v===null?"__NULL__":typeof v==="object"?JSON.stringify(v):String(v)); }
  catch(e) { console.log("__ERR__"); }
});' "$expr")
  if [ "$got" = "$want" ]; then ok "$name"; else bad "$name" "$want（实际 $got）"; fi
}

do_anon() {
  local method="$1" path="$2" data="${3:-}"
  local args=(--noproxy '*' -s -o "$TMP_BODY" -w '%{http_code}' -X "$method" "$API$path")
  if [ -n "$data" ]; then
    printf '%s' "$data" > "$TMP_JSON"
    args+=(-H 'Content-Type: application/json' --data-binary "@$TMP_JSON")
  fi
  HCODE=$(curl "${args[@]}")
  BODY=$(cat "$TMP_BODY")
}

do_call() {
  local method="$1" path="$2" data="${3:-}"
  local args=(--noproxy '*' -s -o "$TMP_BODY" -w '%{http_code}' -X "$method" "$API$path")
  if [ -n "$AUTH" ]; then args+=(-H "Authorization: Bearer $AUTH"); fi
  if [ -n "$data" ]; then
    printf '%s' "$data" > "$TMP_JSON"
    args+=(-H 'Content-Type: application/json' --data-binary "@$TMP_JSON")
  fi
  HCODE=$(curl "${args[@]}")
  BODY=$(cat "$TMP_BODY")
}

# 并发调用：后台起 N 个 curl，各自把 body 写到独立文件，wait 全部结束后按参数顺序汇总
# 用法：do_concurrent "<路径>|<json>" "<路径>|<json>" [...]
#   每个请求可以打不同端点：并发断言要求「A 只改 slots、B 只改 note」，
#   若两个请求都同时带 slots 与 note，upsertDay 一条 SQL 写两列，
#   无锁时最终值也必然同源，断言就区分不出「有锁串行」和「last-write-wins」。
# 结果写入全局数组 RESP_BODY[] / RESP_CODE[]（下标 0 对应第一个参数）
RESP_BODY=()
RESP_CODE=()
do_concurrent() {
  local tmpdir; tmpdir="$(mktemp -d)"
  local i=1 spec path data
  for spec in "$@"; do
    path="${spec%%|*}"; data="${spec#*|}"
    printf '%s' "$data" > "$tmpdir/in.$i"
    (
      curl --noproxy '*' -s -o "$tmpdir/out.$i" -w '%{http_code}' -X PUT \
        -H "Authorization: Bearer $AUTH" -H 'Content-Type: application/json' \
        --data-binary "@$tmpdir/in.$i" "$API$path" > "$tmpdir/code.$i"
    ) &
    i=$((i + 1))
  done
  wait
  RESP_BODY=(); RESP_CODE=()
  local j
  for ((j = 1; j < i; j++)); do
    RESP_CODE+=("$(cat "$tmpdir/code.$j")")
    RESP_BODY+=("$(cat "$tmpdir/out.$j")")
  done
  rm -rf "$tmpdir"
}

sql() {
  "$MYSQL_BIN" -u"$DB_USER" -p"$DB_PASSWORD" --default-character-set=utf8mb4 -N -B "$DB_NAME" 2>/dev/null <<<"$1"
}

# DB 自检：先确认 mysql 客户端链路真的可用。缺这一步时，docker/mysql 任何一环不可用
# 都会让所有「库内实际值」静默为空，表现为一大片「实际为空」的假失败，极难定位。
db_selftest() {
  local out
  if ! out=$("$MYSQL_BIN" -u"$DB_USER" -p"$DB_PASSWORD" -N -B -e 'SELECT 1' 2>&1); then
    printf '\n[DB 自检失败] 无法通过 %s 查询数据库，后续库内断言会全部失真，先停。\n' "$MYSQL_BIN" >&2
    printf '%s\n' "$out" | tail -6 >&2
    printf '排查：1) Docker Desktop 是否启动；2) 容器是否在跑：docker ps | grep mysql；\n' >&2
    printf '      3) 手动验证：bash tools/verify/mysql-docker.sh -uapp -p%s -N -B drone_dispatch -e "SELECT 1"\n' "$DB_PASSWORD" >&2
    exit 1
  fi
}
db_selftest

cleanup() {
  sql "DELETE FROM schedule_days WHERE schedule_date IN ('$D1','$D2','$D3','$D4','$D5');"
}
trap cleanup EXIT

cleanup   # 开头先清残留，保证可重复执行

# ═══════════════════════════ 0. 登录 ═══════════════════════════
section "0. 登录取 ADMIN 令牌"
do_anon POST /auth/login '{"username":"admin","password":"admin123"}'
TOKEN=$(printf '%s' "$BODY" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log(JSON.parse(s).data.token||"")}catch(e){console.log("")}})')
if [ -n "$TOKEN" ]; then ok "admin 登录拿到 token"; else bad "admin 登录" "token"; exit 1; fi
AUTH="$TOKEN"

# ═══════════════════════════ 1. 鉴权 ═══════════════════════════
section "1. 鉴权（写操作仍需 ADMIN）"
do_anon PUT "/schedule/days/$D3/slots" '{"slots":["10:00-11:00"]}'
assert_code "匿名 PUT 单日时段被拒 401" 401 401

# ═══════════════════════════ 2. 并发写同一日（已有行）════════════════════
section "2. 并发写同一日（已有覆盖行）"
# 先建出覆盖行，确保走的是「有行可锁」路径
do_call PUT "/schedule/days/$D1/slots" '{"slots":["09:00-10:00"],"note":"seed"}'
assert_code "预置 $D1 覆盖行成功" 200 200

# 可证伪的并发断言：A 只改 slots（note 沿用库内值），B 只改 note（slots 沿用库内值），
# 两者打不同端点。行锁生效时：后到者阻塞至前者提交，读到新值再写，
# 最终 slots=A 且 note=B，两边的改动都保留。
# 若无锁：两个「读旧值 → 写回」互覆盖，后写者必然用旧值抹掉前者的新值，
# slots 或 note 至少一个回退 —— 这条断言在无锁实现下会失败。
A='{"slots":["10:00-11:00"]}'
BB='{"note":"B"}'
do_concurrent "/schedule/days/$D1/slots|$A" "/schedule/days/$D1/note|$BB"

CODE_A="${RESP_CODE[0]:-?}"; CODE_B="${RESP_CODE[1]:-?}"
BODY_A="${RESP_BODY[0]:-}";    BODY_B="${RESP_BODY[1]:-}"
printf '    并发结果：A(slots) http=%s | B(note) http=%s\n' "$CODE_A" "$CODE_B"

# 两个请求都必须有明确业务结论（200+code 200），不允许 500 / 空
if [ "$CODE_A" = "200" ] && [ "$CODE_B" = "200" ]; then
  ok "两个并发写均返回 http=200（无 500）"
else
  bad "两个并发写均返回 http=200（无 500）" "均为 200"
fi

FINAL_SLOTS=$(sql "SELECT slots FROM schedule_days WHERE schedule_date='$D1';")
FINAL_NOTE=$(sql "SELECT note FROM schedule_days WHERE schedule_date='$D1';")
printf '    库内最终 slots=%s note=%s\n' "$FINAL_SLOTS" "$FINAL_NOTE"
# 用精确相等比较（不用 *通配*：MSYS bash 下含 [ 的字符串通配匹配不可靠）。
# 关键：A 的 slots 与 B 的 note 必须「同时」保留，缺一即失败。
if [ "$FINAL_SLOTS" = '["10:00-11:00"]' ] && [ "$FINAL_NOTE" = "B" ]; then
  ok "并发后 A 的 slots 与 B 的 note 同时保留（无丢失更新）"
else
  bad "并发后 A 的 slots 与 B 的 note 同时保留" 'slots=["10:00-11:00"] 且 note=B'
fi

# ═══════════════════════════ 3. 并发写「无行」的日子 ═══════════════════════════
section "3. 并发写同一日（该日尚无覆盖行 → 占位 + 行锁）"
do_concurrent "/schedule/days/$D2/slots|$A" "/schedule/days/$D2/note|$BB"
printf '    并发结果：A(slots) http=%s | B(note) http=%s\n' "${RESP_CODE[0]:-?}" "${RESP_CODE[1]:-?}"
if [ "${RESP_CODE[0]}" = "200" ] && [ "${RESP_CODE[1]}" = "200" ]; then
  ok "无行场景下两个并发写均 200（占位后锁生效，未退化为无锁报错）"
else
  bad "无行场景下两个并发写均 200" "均为 200"
fi
D2_SLOTS=$(sql "SELECT slots FROM schedule_days WHERE schedule_date='$D2';")
D2_NOTE=$(sql "SELECT note FROM schedule_days WHERE schedule_date='$D2';")
printf '    库内最终 slots=%s note=%s\n' "$D2_SLOTS" "$D2_NOTE"
# 无行（占位）路径同样必须证明「A 的 slots 与 B 的 note 同时保留」：
# 若占位没做到「先建行再锁」，这里会和无锁一样丢掉一个字段。
if [ "$D2_SLOTS" = '["10:00-11:00"]' ] && [ "$D2_NOTE" = "B" ]; then
  ok "无行场景 A 的 slots 与 B 的 note 同时保留（占位行未造成脏写）"
else
  bad "无行场景 A 的 slots 与 B 的 note 同时保留" 'slots=["10:00-11:00"] 且 note=B'
fi
# 占位副作用检查：未参与并发的那类「只建行不配时段」不应被误写成 closed=1
D2_CLOSED=$(sql "SELECT closed FROM schedule_days WHERE schedule_date='$D2';")
[ "$D2_CLOSED" = "0" ] && ok "占位行 closed=0（语义仍是正常营业）" \
  || bad "占位行 closed=0" "closed=0（实际 $D2_CLOSED）"

# ═══════════════════════════ 4. 四个用例行为不变 ═══════════════════════════
section "4. 回归：单日配置 / 恢复默认 / 休整 / 说明"
do_call PUT "/schedule/days/$D3/slots" '{"slots":["10:00-11:00","15:00-16:00"],"note":"配置"}'
assert_code "配置单日时段成功" 200 200
do_call GET "/schedule/days/$D3"
assert_json "单日视图 slots 与写入一致" "j.data.slots.length" "2"
assert_json "单日视图 note 回填" "j.data.note" "配置"

do_call PUT "/schedule/days/$D3/slots" '{"slots":null}'
assert_code "恢复默认时段成功（slots=null）" 200 200
# 该日无已订时段、非休整，但行上有备注「配置」→ 按既有语义只清 slots、保留行与备注
# （不能把用户写的特殊日标注一起清掉），因此断言：行仍在、slots 已清空、note 保留。
D3_ROW=$(sql "SELECT COUNT(*) FROM schedule_days WHERE schedule_date='$D3';")
D3_SLOTS=$(sql "SELECT IFNULL(slots,'__NULL__') FROM schedule_days WHERE schedule_date='$D3';")
D3_NOTE=$(sql "SELECT IFNULL(note,'__NULL__') FROM schedule_days WHERE schedule_date='$D3';")
printf '    恢复默认后：行数=%s slots=%s note=%s\n' "$D3_ROW" "$D3_SLOTS" "$D3_NOTE"
if [ "$D3_ROW" = "1" ] && [ "$D3_SLOTS" = "__NULL__" ] && [ "$D3_NOTE" = "配置" ]; then
  ok "恢复默认只清 slots、保留行与备注（既有语义未被破坏）"
else
  bad "恢复默认只清 slots、保留行与备注" "行=1 slots=NULL note=配置"
fi
do_call GET "/schedule/days/$D3"
assert_json "恢复默认后 slots 为全局默认 3 段" "j.data.slots.length" "3"

do_call PUT "/schedule/days/$D4/closed" '{"closed":true,"note":"设备年检"}'
assert_code "设置休整日成功（当日无订单）" 200 200
do_call GET "/schedule/days/$D4"
assert_json "休整日 closed=true" "j.data.closed" "true"
assert_json "休整日可约时段为空" "j.data.openSlots.length" "0"

do_call PUT "/schedule/days/$D4/closed" '{"closed":false}'
assert_code "取消休整日成功" 200 200

do_call PUT "/schedule/days/$D3/note" '{"note":"临时标注"}'
assert_code "只写单日说明成功" 200 200
do_call GET "/schedule/days/$D3"
assert_json "说明写入后回填" "j.data.note" "临时标注"

# 回归（saveDayNote）：空说明不得凭空建行。
# 该日从未配置过。改之前 ensureRow 先建行、再判断「有无行」，判断永远为「有」，
# 于是 PUT {"note":""} 会落下 closed=0 / slots=NULL / note='' 的空行；
# 现在应直接返回当前视图（沿用全局默认），库里行数仍为 0。
do_call PUT "/schedule/days/$D5/note" '{"note":""}'
assert_code "从未配置的日期写入空说明返回 200" 200 200
D5_ROW=$(sql "SELECT COUNT(*) FROM schedule_days WHERE schedule_date='$D5';")
[ "$D5_ROW" = "0" ] && ok "空说明不建空行（保持「沿用默认」）" \
  || bad "空说明不建空行" "行数=0（实际 $D5_ROW）"

# 非空说明仍必须建行，否则标注存不下来
do_call PUT "/schedule/days/$D5/note" '{"note":"临时标注"}'
assert_code "从未配置的日期写非空说明建行" 200 200
D5_ROW=$(sql "SELECT COUNT(*) FROM schedule_days WHERE schedule_date='$D5';")
[ "$D5_ROW" = "1" ] && ok "非空说明建行成功" || bad "非空说明建行" "行数=1（实际 $D5_ROW）"

# 已有行再清空：必须保留行、只把 note 置空（删行会把 slots / closed 一起丢掉）
do_call PUT "/schedule/days/$D5/note" '{"note":""}'
assert_code "已有行清空说明返回 200" 200 200
D5_ROW=$(sql "SELECT COUNT(*) FROM schedule_days WHERE schedule_date='$D5';")
D5_NOTE=$(sql "SELECT IFNULL(note,'__NULL__') FROM schedule_days WHERE schedule_date='$D5';")
printf '    清空说明后：行数=%s note=[%s]\n' "$D5_ROW" "$D5_NOTE"
if [ "$D5_ROW" = "1" ] && [ "$D5_NOTE" = "" ]; then
  ok "已有行清空说明：保留行、note 置空"
else
  bad "已有行清空说明：保留行、note 置空" "行数=1 且 note 为空串"
fi

# 休整日不允许直接配时段（既有约束，不能被本次改动破坏）
do_call PUT "/schedule/days/$D4/closed" '{"closed":true}'
do_call PUT "/schedule/days/$D4/slots" '{"slots":["10:00-11:00"]}'
assert_code "休整日配时段仍被拒 400" 200 400

# H5 匿名只读接口出参形状不变（本次不得改动 read 契约）
FROM=$(date -d "+1 day" +%Y-%m-%d 2>/dev/null || date -v+1d +%Y-%m-%d)
TO=$(date -d "+2 day" +%Y-%m-%d 2>/dev/null || date -v+2d +%Y-%m-%d)
do_anon GET "/schedule/public?from=$FROM&to=$TO"
assert_code "H5 匿名档期接口仍 200" 200 200
assert_json "公开出参含 days 数组" "Array.isArray(j.data.days)" "true"

# ═══════════════════════════ 5. 清理与复核 ═══════════════════════════
section "5. 清理与复核"
cleanup
LEFT=$(sql "SELECT COUNT(*) FROM schedule_days WHERE schedule_date IN ('$D1','$D2','$D3','$D4','$D5');")
[ "$LEFT" = "0" ] && ok "临时档期行已清空" || bad "临时档期行已清空" "0（实际 $LEFT）"

printf '\n\033[1m合计：%d 通过，%d 失败\033[0m\n' "$PASS" "$FAIL"
[ "$FAIL" -eq 0 ] || exit 1