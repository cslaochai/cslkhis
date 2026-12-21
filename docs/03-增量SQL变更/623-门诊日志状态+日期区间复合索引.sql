-- 623-门诊日志状态+日期区间复合索引.sql
-- 背景：默认视图（不选状态）已经 40~120ms，但点「已就诊（4）」这类「状态 + 日期区间」组合筛选仍 300~425ms。
--       现有索引都只有单一前缀：
--         idx_visit_date_status (visit_date, del_flag, log_status, id) —— 日期 range 之后 log_status 只能逐项过滤；
--         idx_log_status_id     (log_status, del_flag, id)             —— 没有 visit_date，日期只能回表判断。
--       把「状态」提到最前、日期紧随其后，range 就落在索引内部，计数不必再回表。
-- 实测：本月 + log_status=4 的 COUNT 285ms → 16ms（列表分页自身走 PK 倒扫，一直 7~9ms）。

ALTER TABLE biz_appoint_info
    ADD INDEX idx_status_visit (log_status, del_flag, visit_date, id);
