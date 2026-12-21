-- 622-患者表索引瘦身（撤掉我加的未命中索引 + 撤掉历史重复索引）.sql
-- 依据：performance_schema.table_io_waits_summary_by_index_usage（实例启动至今约 3.3 天，含全量仿真负载）
--   biz_patient.idx_patient_create  hits = 13,731,146   → 列表/详情主力，保留
--   biz_patient.idx_patient_last_dept hits = 0          → 617 里我按「可能按科室筛」猜的，一次都没命中，撤
--   biz_patient.idx_id_card / idx_patient_idcard        → 列完全相同（id_card），idx_id_card 有 23 次命中，撤后建的
--   biz_patient.idx_phone   / idx_patient_phone         → 列完全相同（phone），idx_phone 保留，撤后建的
-- 结果：biz_patient 从 14 个二级索引降到 11 个，写入维护成本同步下降；查询能力不变（同列索引仍各留一个）。

ALTER TABLE `biz_patient`
    DROP INDEX `idx_patient_last_dept`,
    DROP INDEX `idx_patient_idcard`,
    DROP INDEX `idx_patient_phone`,
    ALGORITHM = INPLACE, LOCK = NONE;
