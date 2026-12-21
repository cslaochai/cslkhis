-- 617-收费台与患者列表查询索引
-- 背景（2026-12-21 实测 dev 库 hn_biz_his）：
--   1) 收费结算窗口 selectPendingEncounterPage 一次请求把 biz_fee_record（21.9 万行）连扫三遍：
--      取就诊的 UNION、算待出账金额的派生表、算未收差额的派生表各扫一次。
--      现有 idx_fee_encounter(encounter_type, encounter_id) 只能吃掉 encounter_type，
--      fee_status=1 / del_flag=0 全靠回表过滤 36,965 行，实测 count 4163ms、首屏第 1 页 2113ms。
--   2) 患者管理 biz_patient（29.2 万行）没有任何 create_time 索引，
--      count 391ms + 首页 ORDER BY create_time DESC,id DESC 全表 filesort 1203ms。
-- 索引口径：
--   idx_fee_pending / idx_bill_pending：等值列在前、分组列 encounter_id 在后，
--     WHERE 三列等值 + GROUP BY encounter_id 可走索引，免临时表。
--   idx_patient_create：del_flag 过滤 + (create_time,id) 排序，count 也能走索引。
--   idx_patient_last_dept：原按「受限岗位按 last_visit_dept IN 授权科室过滤」推测建，
--     实测 3.3 天全量仿真负载零命中（performance_schema 索引使用计数 0），已由 622 撤回；此处保留定义仅用于回放完整性。
-- 幂等：重复执行会报 Duplicate key name，索引已存在即视为已落地，无需重跑。

ALTER TABLE `biz_fee_record`
    ADD INDEX `idx_fee_pending` (`encounter_type`, `fee_status`, `del_flag`, `encounter_id`);

ALTER TABLE `biz_settlement_bill`
    ADD INDEX `idx_bill_pending` (`encounter_type`, `bill_status`, `del_flag`, `encounter_id`);

ALTER TABLE `biz_patient`
    ADD INDEX `idx_patient_create` (`del_flag`, `create_time`, `id`),
    ADD INDEX `idx_patient_last_dept` (`last_visit_dept`, `del_flag`);
