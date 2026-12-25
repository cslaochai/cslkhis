-- 698-医生工作台待办计数联合索引.sql
-- 医生工作台首屏（WorkbenchMetricMapper.doctorStats）7 个 COUNT 里两条按「医生 + 状态」过滤，却只有与医生无关的状态索引，
-- 等于每次开工作台都把全表按状态数一遍：
--   待审医嘱   biz_inpatient_order(doctor_id, order_status)           1.9 万行  281ms → 4ms
--   待归档病案 biz_medical_record_archive(doctor_id, archive_status)   1.66 万行 134ms → 3ms
-- 两条索引均已在 hn_biz_his 执行（INPLACE/LOCK=NONE，在线建表不锁写）。

ALTER TABLE biz_inpatient_order
    ADD INDEX idx_io_doctor_status (doctor_id, order_status, del_flag), ALGORITHM = INPLACE, LOCK = NONE;

ALTER TABLE biz_medical_record_archive
    ADD INDEX idx_mra_doctor_status (doctor_id, archive_status, del_flag), ALGORITHM = INPLACE, LOCK = NONE;
