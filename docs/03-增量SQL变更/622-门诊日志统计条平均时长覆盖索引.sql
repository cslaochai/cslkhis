-- 622-门诊日志统计条平均时长覆盖索引.sql
-- 背景：`GET /queue/opdLogStats` 原来把「各状态计数」和「平均候诊/平均就诊」压在同一条聚合里，
--       后者要向 biz_queue 逐行取 arrive_time/start_time/end_time（先扫 1.5 万行覆盖索引，
--       再按主键回查挂号宽行 1.2 万次），实测本月 700~1200ms、无日期 900~1000ms。
--       拆分后计数走 biz_appoint_info.log_status（纯主表聚合 40~60ms），
--       平均时长改由 biz_queue 单表算 —— 需要一条能吃下「日期范围 + queue_status + 三个时间列」的覆盖索引。
-- 口径：AVG(开始-到达) 只统计 [0,720] 分钟、AVG(结束-开始) 只统计 (0,720] 分钟，与拆分前逐字一致。
-- 实测：本月 22ms、今天 6ms、无日期 24ms（原 700~1200ms）。

ALTER TABLE biz_queue
    ADD INDEX idx_queue_visit_time (visit_date, queue_status, del_flag, arrive_time, start_time, end_time);
