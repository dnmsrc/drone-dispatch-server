-- ============================================================
-- 无人机派单系统 · 数据迁移：order_status 标记为系统内置（system_flag=1）
-- 库：drone_dispatch
--
-- 背景：seed-dict.sql 早期把 order_status 的 system_flag 写成 0（= 自定义类型），
--   导致两处错误行为：
--     1. 管理端把它当普通类型展示，删除按钮可点；
--     2. DELETE /api/dict/types/order_status 会级联删掉 9 个订单状态项
--        （DictService.deleteType 只拒绝 system_flag=1 的类型）。
--   seed 已改为 1，但 INSERT IGNORE 不会覆盖已存在的行，已部署的库必须跑本迁移。
--
-- 可重复执行（幂等）。
-- 执行（应用业务账号 app 即可，仅 DML）：
--   mysql -uapp -p --default-character-set=utf8mb4 drone_dispatch < db/alter-dict-order-status-system-flag.sql
-- ============================================================

SET NAMES utf8mb4;

UPDATE sys_dict
SET system_flag = 1
WHERE dict_code = 'order_status'
  AND system_flag <> 1;

-- 核对：应返回 system_flag = 1
SELECT dict_code, dict_name, system_flag
FROM sys_dict
WHERE dict_code = 'order_status';