-- ----------------------------
-- 480 出院记录补入院诊断展示、出院诊断明细（主+其他带 ICD）与上级审签
--
-- 背景：《病历书写基本规范》要求出院记录包含「入院诊断、出院诊断（主要+其他）、医师签名」，
-- 且由经治医师书写、上级医师审签。原表只有单条 diagnosis_name/diagnosis_code，
-- 也没有审签字段，打印出来的出院记录缺入院诊断栏、出院诊断只有一行、只有一级签名。
--
-- 口径：
-- 1) diagnosis_list 是**文书自身的诊断快照**（JSON），签名后冻结、打印复现；
--    病案首页（biz_inpatient_summary + biz_inpatient_diagnosis）由编码员继续修订，两者不互相覆盖。
-- 2) senior_* 是上级审签证据，与 sign_status/sign_id/signed_time（书写医师签名）分离：
--    重新签名会让原审签失效（senior_sign_status 回 0，须上级医师重新复签）。
-- ----------------------------

ALTER TABLE `biz_inpatient_record`
    ADD COLUMN `diagnosis_list` text COMMENT '出院诊断明细快照（JSON：诊断类型/ICD编码/诊断名称）',
    ADD COLUMN `senior_doctor_id` bigint COMMENT '上级审签医师ID',
    ADD COLUMN `senior_doctor_name` varchar(64) COMMENT '上级审签医师姓名',
    ADD COLUMN `senior_review_time` datetime COMMENT '上级审签时间',
    ADD COLUMN `senior_sign_status` tinyint NOT NULL DEFAULT '0' COMMENT '上级审签状态（0-未签名 1-已签名 2-签名已失效）',
    ADD COLUMN `senior_sign_id` bigint COMMENT '上级审签签名ID',
    ADD COLUMN `senior_signed_time` datetime COMMENT '上级审签签名时刻';
