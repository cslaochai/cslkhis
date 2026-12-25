-- 689 费用日报汇总覆盖索引（biz_fee_record）
--
-- 背景（2026-12-25 实测）：
--   BizFeeDailySummaryMapper.insertDay 是每小时跑的费用日报汇总：
--     INSERT INTO biz_fee_daily_summary (...)
--     SELECT book_date, IFNULL(dept_id,0), item_type, encounter_type, SUM(amount), COUNT(*)
--     FROM biz_fee_record WHERE del_flag=0 AND book_date=?
--     GROUP BY book_date, IFNULL(dept_id,0), item_type, encounter_type
--   原索引 idx_fee_bookdate_type(book_date,item_type,amount,del_flag) 缺 dept_id/encounter_type，
--   GROUP BY 只能走临时表：单日 3.4 万行、单次 631ms，日志里高峰到 2.7s。
--   而 insertDay 在 RR 隔离级别下对 biz_fee_record 压共享锁，业务记账同时在写这张表，
--   是当时 MySQL 死锁 / 50 秒锁等待的主要热点之一。
--
-- 加覆盖索引后同一条 SELECT：631ms → 69~89ms（EXPLAIN = Using index），分组数不变（303）。
-- 索引把 WHERE(book_date,del_flag) + GROUP BY(dept_id,item_type,encounter_type) + SUM(amount) 全部覆盖。
--
-- 执行记录：本机 hn_biz_his 已在线建好（ALGORITHM=INPLACE, LOCK=NONE，耗时 4.2s）。
-- 索引名在存量库若已存在会报 Duplicate key name，重复执行前先查 information_schema.STATISTICS。

SET NAMES utf8mb4;

ALTER TABLE biz_fee_record
    ADD INDEX idx_fee_daily_cover (book_date, del_flag, dept_id, item_type, encounter_type, amount),
    ALGORITHM = INPLACE, LOCK = NONE;
