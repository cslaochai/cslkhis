-- =============================================================
-- 650 结诊回填申请单加复合索引（消除 index_merge 死锁）
--
-- 背景：EmrServiceImpl#backfillApplyRecord 结诊回填一条宽 UPDATE：
--         UPDATE biz_laboratory_apply SET record_id=?, record_no=?
--          WHERE del_flag=0 AND regist_id=? AND record_id IS NULL
--       两张表在 regist_id、record_id 上各只有一条单列索引，
--       record_id IS NULL 在全表（10664 行）只命中 278 行，优化器因此选了
--         type=index_merge / Using intersect(idx_regist_id,idx_record_id) / Using temporary
--       两条索引各扫一遍再取交集，RR 下每扫到一条就加 X 锁：
--       一次只改 4 行的更新实测持锁 596 个，等于把全表「未回填申请单」整段锁住。
--       两个不同就诊的结诊并发时在两条索引上的加锁次序交错 →
--       2026-12-23 12:09:54 InnoDB 记录死锁（tx1 596 行锁 / tx2 18 行锁，regist_id 互不相干），
--       前端报 DeadlockLoserDataAccessException。
--
-- 改动：加复合索引 (regist_id, record_id)，让该 UPDATE 走单索引 ref/range，
--       锁范围收敛到本就诊的那几行，不再有多索引交集 → 不需要重试也不会再死锁。
--       idx_regist_id 变成复合索引的最左前缀（冗余），保留不动，避免改动其它查询的计划。
--
-- 影响：加索引在 MySQL 8 是 INPLACE + LOCK=NONE，不锁表；两张表当前分别 1.07 万 / 3.3 千行。
-- 回滚：ALTER TABLE ... DROP INDEX idx_regist_record;
-- =============================================================
SET NAMES utf8mb4;

ALTER TABLE `biz_laboratory_apply`
    ADD KEY `idx_regist_record` (`regist_id`, `record_id`), ALGORITHM = INPLACE, LOCK = NONE;

ALTER TABLE `biz_inspection_apply`
    ADD KEY `idx_regist_record` (`regist_id`, `record_id`), ALGORITHM = INPLACE, LOCK = NONE;
