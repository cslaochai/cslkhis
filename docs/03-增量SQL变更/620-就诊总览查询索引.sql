-- 620-就诊总览（门诊日志）查询索引
-- 背景（2026-12-21 实测 dev 库 hn_biz_his：biz_appoint_info 1.8 万行 / biz_queue 1.5 万行）：
--   1) 本机 MySQL 一次随机行访问约 100~270µs（健康机器 1~2µs，磁盘近乎随机读），逐行回表就是秒级：
--      biz_queue 的 idx_regist_id 只有 regist_id 一列，取「最新排队行」的 MAX(id)、del_flag、queue_status
--      与三个时间列全要回表 —— 列表 count 3.1s、统计 3.3s、首屏合计 8.7s。
--   2) 列表原来 ORDER BY visit_date, arrive_time, regist_time 三列混排，
--      idx_visit_date 只能吃第一列，剩下两列必须物化整个筛选集再 filesort（1 万行 4.4s）。
--   3) 统计要按 regist_status / bill_id 聚合，两列不在任何索引里，1 万行全表扫 722ms。
-- 索引口径：
--   idx_queue_regist_log：regist_id 等值 → del_flag 等值 → id 取 MAX → queue_status + 三个时间列直接读。
--     七列齐全即覆盖「最新排队行」的全部取数（取号、状态、候诊/就诊时长），窗口去重与相关子查询都不再回表。
--     它是旧窄索引 (regist_id, del_flag, id) 的超集，故一并删掉旧的。
--   idx_visit_date_log：visit_date 范围 → del_flag 等值 → regist_status/bill_id 覆盖，
--     让列表 count 与统计的基表过滤走覆盖索引（722ms → 24ms）。
--   注：排序列仍以 visit_date 打头——(visit_date, ...) 索引反向扫描可直接吐出前 N 行；
--     若只按 id 倒排，查历史月份会退化成从最新一行倒扫整张表。
-- 幂等：重复执行报 Duplicate key name / Can't DROP 即视为已落地，无需重跑。

ALTER TABLE `biz_queue`
    ADD INDEX `idx_queue_regist_log` (`regist_id`, `del_flag`, `id`, `queue_status`, `arrive_time`, `start_time`, `end_time`);

ALTER TABLE `biz_appoint_info`
    ADD INDEX `idx_visit_date_log` (`visit_date`, `del_flag`, `regist_status`, `bill_id`);

-- 诊断期建的过渡索引，已被 idx_queue_regist_log 完全覆盖（前 4 列就是它的前缀）
ALTER TABLE `biz_queue` DROP INDEX `idx_queue_regist_status`;
