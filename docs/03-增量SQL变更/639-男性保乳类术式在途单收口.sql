-- ============================================================
-- 639 男性患者保乳类术式在途单收口（638 规则的存量清理）
-- 背景：638 补了性别词表与乳腺适应证，本号把仿真历史造出的在途单撤掉。
--       全库扫出 40 条「男性 + 乳腺术式」，其中 13 条还在途（待排期/已排期），
--       这批会挂在手术排台待排池里，屏上一眼假；已完成的 12 条不在此列
--       （已完成已回写病案首页与手术记录，撤销等于销毁证据，留作质控缺陷样本）。
-- 范围：只收「保乳/腺体类」术式（与 638 词表同口径）；乳腺癌根治/改良根治不在其中。
-- 幂等：按 operation_status IN (0,1) 收口，重放 0 行。
-- ============================================================

-- 执行前回查（预期 13 行）
SELECT a.id, p.patient_name, a.planned_operation_name, a.operation_status, a.preop_diagnosis
FROM `biz_operation_apply` a
JOIN `biz_patient` p ON p.id = a.patient_id
WHERE a.`del_flag` = 0 AND p.`gender` = 1 AND a.`operation_status` IN (0, 1)
  AND a.`planned_operation_name` REGEXP '乳腺部分切除|乳腺区段|乳腺旋切|乳腺活检|保乳'
ORDER BY a.id;

UPDATE `biz_operation_apply` a
JOIN `biz_patient` p ON p.id = a.patient_id
SET a.`operation_status` = 4,
    a.`cancel_reason` = '数据校正：男性患者不得申请保乳类乳腺术式（仿真造数缺陷，638 规则已补）',
    a.`cancel_time` = NOW(),
    a.`cancel_doctor_name` = '系统校正',
    a.`update_by` = 'admin',
    a.`update_time` = NOW()
WHERE a.`del_flag` = 0 AND p.`gender` = 1 AND a.`operation_status` IN (0, 1)
  AND a.`planned_operation_name` REGEXP '乳腺部分切除|乳腺区段|乳腺旋切|乳腺活检|保乳';

-- 执行后回查（预期 0 行）
SELECT COUNT(*) AS `剩余在途`
FROM `biz_operation_apply` a
JOIN `biz_patient` p ON p.id = a.patient_id
WHERE a.`del_flag` = 0 AND p.`gender` = 1 AND a.`operation_status` IN (0, 1)
  AND a.`planned_operation_name` REGEXP '乳腺部分切除|乳腺区段|乳腺旋切|乳腺活检|保乳';