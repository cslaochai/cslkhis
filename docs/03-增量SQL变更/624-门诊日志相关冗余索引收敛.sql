-- 624-门诊日志相关冗余索引收敛.sql
-- 背景：提速过程中先后给 biz_appoint_info / biz_queue 加了索引，叠到 15 / 9 个，
--       其中 4 个与既有索引「最左前缀重复」或「排序根本用不上」，属于白占写入开销，一并清掉。
-- 清理后：biz_appoint_info 12 个、biz_queue 7 个（含主键与唯一键），实测无一处性能退化。
--
-- ① biz_appoint_info.idx_visit_date (visit_date)
--    被 idx_visit_date_status (visit_date, del_flag, log_status, id) 的最左前缀完全覆盖。
-- ② biz_appoint_info.idx_log_status_id (log_status, del_flag, id)
--    被 idx_status_visit (log_status, del_flag, visit_date, id) 的最左前缀覆盖；
--    列表本身按 PK 倒扫（实测计划 key=PRIMARY），不依赖这条索引供排序。
-- ③ biz_queue.idx_regist_id (regist_id)
--    被 idx_queue_regist_log (regist_id, del_flag, id, queue_status, arrive_time, start_time, end_time) 最左前缀覆盖。
-- ④ biz_queue.idx_queue_triage_order (visit_date, queue_status, triage_level, sequence_no)
--    排序 SQL 写的是 ORDER BY IFNULL(triage_level, 4) ASC, sequence_no ASC（QueueServiceImpl 198/476/533 行），
--    函数包住首列后索引无法供排序用，只能当 (visit_date, queue_status) 过滤 —— 与 idx_queue_visit_time 前缀同形，
--    删后分诊队列接口 134ms → 95ms（反而少扫一条索引）。

ALTER TABLE biz_appoint_info DROP INDEX idx_visit_date;
ALTER TABLE biz_appoint_info DROP INDEX idx_log_status_id;
ALTER TABLE biz_queue DROP INDEX idx_regist_id;
ALTER TABLE biz_queue DROP INDEX idx_queue_triage_order;
