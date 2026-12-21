-- 621 门诊日志状态冗余列：就诊总览/门诊日志的「就诊状态」筛选与排序走索引
--
-- 背景：就诊状态由 biz_queue.queue_status / biz_appoint_info.regist_status / biz_settlement_bill.bill_status
--       三方派生（口径见 OpdLogStatusEnum）。原先每次列表都在 WHERE 里逐行求值，
--       1.9 万行时「本月+已就诊」604~709ms、关键字 647~1016ms，且无法走索引。
-- 做法：把派生结果落成 biz_appoint_info.log_status 冗余列，由 OpdLogStatusService 在状态变更时同步，
--       每 10 分钟对账兜底；查询侧只认这一列。
-- 口径唯一真源仍是 ClincOpdLogMapper.xml#logStatusExpr（同步 SQL 直接 include 同一段表达式）。

ALTER TABLE biz_appoint_info
    ADD COLUMN log_status TINYINT NULL COMMENT '门诊日志状态（0-未缴费 1-待签到 2-候诊中 3-就诊中 4-已就诊 5-已退号 6-已过号 7-未就诊 8-爽约）' AFTER regist_status;

-- 状态筛选 + 主键倒排（列表默认形状）
ALTER TABLE biz_appoint_info
    ADD INDEX idx_log_status_id (log_status, del_flag, id);

-- 日期区间 + 状态筛选（统计、带日期的列表）
ALTER TABLE biz_appoint_info
    ADD INDEX idx_visit_date_status (visit_date, del_flag, log_status, id);

-- 存量回填：与 ClincOpdLogMapper.xml#logStatusExpr 逐字一致（口径只有那一段 CASE）。
-- 1.9 万行实测 18s，逐行要取「最新队列行」+ 挂号费账单状态，慢是正常的，跑一次即可。
UPDATE biz_appoint_info r
LEFT JOIN biz_queue q ON q.id = (SELECT MAX(q2.id) FROM biz_queue q2 WHERE q2.regist_id = r.id AND q2.del_flag = 0)
SET r.log_status = (CASE
    WHEN q.id IS NOT NULL AND q.queue_status IN (2, 3, 4, 5, 6) THEN q.queue_status
    WHEN q.id IS NOT NULL AND q.queue_status = 7 THEN 7
    WHEN q.id IS NOT NULL THEN NULL
    WHEN r.regist_status = 8 THEN 7
    WHEN r.regist_status = 7 THEN 8
    WHEN r.regist_status = 6 THEN 6
    WHEN r.regist_status = 5 THEN 5
    WHEN r.regist_status = 4 THEN 4
    WHEN r.regist_status = 3 THEN 3
    WHEN r.regist_status = 2 THEN 1
    WHEN r.regist_status = 1 THEN (CASE
        WHEN r.bill_id IS NULL THEN 1
        WHEN (SELECT b.bill_status FROM biz_settlement_bill b WHERE b.id = r.bill_id AND b.del_flag = 0) = 3 THEN 1
        ELSE 0 END)
    ELSE NULL END)
WHERE r.del_flag = 0;
