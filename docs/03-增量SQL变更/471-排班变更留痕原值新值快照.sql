-- 471 排班变更留痕补「原值/新值」快照：导诊台要回答「原来谁、在哪个诊室，现在换到哪」
SET NAMES utf8mb4;

ALTER TABLE biz_clinic_source_log
    ADD COLUMN from_doctor_name VARCHAR(50) NULL COMMENT '原出诊医生' AFTER doctor_name,
    ADD COLUMN to_doctor_name   VARCHAR(50) NULL COMMENT '现出诊医生' AFTER from_doctor_name,
    ADD COLUMN from_room_name   VARCHAR(100) NULL COMMENT '原诊室' AFTER to_doctor_name,
    ADD COLUMN to_room_name     VARCHAR(100) NULL COMMENT '现诊室' AFTER from_room_name,
    ADD COLUMN from_start_time  VARCHAR(10) NULL COMMENT '原开始时间' AFTER to_room_name,
    ADD COLUMN from_end_time    VARCHAR(10) NULL COMMENT '原结束时间' AFTER from_start_time,
    ADD COLUMN to_start_time    VARCHAR(10) NULL COMMENT '现开始时间' AFTER from_end_time,
    ADD COLUMN to_end_time      VARCHAR(10) NULL COMMENT '现结束时间' AFTER to_start_time;

-- 回滚：ALTER TABLE biz_clinic_source_log DROP COLUMN from_doctor_name, ...;
