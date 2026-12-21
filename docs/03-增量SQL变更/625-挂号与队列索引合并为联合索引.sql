-- 625-挂号与队列索引合并为联合索引.sql
-- 背景：624 删掉纯前缀冗余后，biz_appoint_info 仍有 11 个普通索引、biz_queue 6 个，
--       对一张 2 万行的业务表来说太多（写入放大、优化器选择困难）。本轮按「一类查询一个联合索引」重排：
--       原先「单列索引 + 日期索引」两两并存的组合，改由「业务列 + visit_date」的联合索引一次吃下。
--
-- 结果：biz_appoint_info 11 → 8 个普通索引，biz_queue 6 → 5 个，实测所有查询形状耗时不变或更快。

-- ============ 一、biz_appoint_info 新增联合索引 ============
-- 日期优先族：门诊日志/挂号管理/挂号状态数（visit_date 区间 + del_flag + regist_status + log_status）
-- 一条索引同时服务「纯日期区间」「日期+挂号状态」「日期+就诊状态」，扫描范围都在索引内，无需回表
ALTER TABLE biz_appoint_info ADD INDEX idx_visit_log (visit_date, del_flag, regist_status, log_status, id);
-- 患者/科室/医生三个维度都必然带日期倒序或日期区间，把 visit_date 并进联合索引，替掉三个单列索引
ALTER TABLE biz_appoint_info ADD INDEX idx_patient_visit (patient_id, visit_date);
ALTER TABLE biz_appoint_info ADD INDEX idx_dept_visit (dept_id, visit_date);
ALTER TABLE biz_appoint_info ADD INDEX idx_doctor_visit (doctor_id, visit_date);
-- 代码里有 4 处按 schedule_id 查未退号记录（重复挂号校验），原先没有索引，实测 35ms → 2ms
ALTER TABLE biz_appoint_info ADD INDEX idx_schedule_id (schedule_id);

-- ============ 二、删除被联合索引覆盖的单列索引 ============
ALTER TABLE biz_appoint_info DROP INDEX idx_visit_date_log;      -- 被 idx_visit_log 覆盖
ALTER TABLE biz_appoint_info DROP INDEX idx_visit_date_status;   -- 被 idx_visit_log 覆盖
ALTER TABLE biz_appoint_info DROP INDEX idx_patient_id;          -- 被 idx_patient_visit 最左前缀覆盖
ALTER TABLE biz_appoint_info DROP INDEX idx_dept_id;             -- 被 idx_dept_visit 最左前缀覆盖
ALTER TABLE biz_appoint_info DROP INDEX idx_doctor_id;           -- 被 idx_doctor_visit 最左前缀覆盖
-- 以下三个在 80 小时采样里 0 次使用，且语义已被其他索引承担
ALTER TABLE biz_appoint_info DROP INDEX idx_patient_no;          -- 患者号只用于 LIKE 模糊搜（索引本就无效），关联一律走 patient_id
ALTER TABLE biz_appoint_info DROP INDEX idx_slot_id;             -- 号源扣减按 schedule_id 查，不按 slot_id
ALTER TABLE biz_appoint_info DROP INDEX idx_revisit_record_id;   -- 复诊关联未按该列反查

-- ============ 三、biz_queue 收敛 ============
-- patient_id 在采样期 0 次使用：患者维度的候诊历史一律从挂号表 patient_id 进
ALTER TABLE biz_queue DROP INDEX idx_patient_id;
