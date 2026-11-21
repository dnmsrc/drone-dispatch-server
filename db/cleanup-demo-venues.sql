-- ============================================================
-- 无人机派单系统 · 演示环境场地清理
-- 库：drone_dispatch
--
-- 目的：把联调期留下的测试场地清干净，只保留「云南已建档案」的演示数据
--   （db/seed-venues.sql 灌入的那批，city 非空、is_virtual=0）。
--
-- 删除对象两类：
--   1) 已软删的联调/测试残留（deleted = 1）：它们对接口不可见，但会污染 id 与统计；
--   2) 杭州联调场地（city 为空且地址以「杭州市」开头）：与云南政策混搭，
--      H5 会拿「杭州的场地」套「云南的适飞空域」，判定结论是错的。
--
-- 保留判据是「city 非空」而不是白名单名称：将来再加云南场地不用改本脚本。
--
-- !!! 这是物理 DELETE，不可回滚。执行前必须先备份：
--   mysqldump -uapp -p --no-create-info --complete-insert drone_dispatch venues > venues-backup.sql
--
-- 执行（app 账号，仅 DML）：
--   mysql -uapp -p --default-character-set=utf8mb4 drone_dispatch < db/cleanup-demo-venues.sql
-- ============================================================

SET NAMES utf8mb4;

-- 先看会被删掉什么（执行前人工确认这两段结果）
SELECT 'WILL_DELETE_SOFTDELETED' AS grp, id, name, address FROM venues WHERE deleted = 1 ORDER BY id;
SELECT 'WILL_DELETE_HANGZHOU'    AS grp, id, name, address FROM venues WHERE deleted = 0 AND city IS NULL ORDER BY id;

START TRANSACTION;

DELETE FROM venues WHERE deleted = 1;
DELETE FROM venues WHERE deleted = 0 AND city IS NULL;

COMMIT;

-- 核对：应只剩云南演示档案，city 全部非空
SELECT id, city, name, enabled, is_virtual FROM venues ORDER BY id;