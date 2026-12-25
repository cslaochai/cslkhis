-- ============================================================
-- 667 女性患者男性专属手术在途台次收口
-- 背景：外部仿真/历史数据可绕过申请保存接口直接形成在途台次。
--       排台、术前核对、开台已补性别复核；本脚本清理已挂在墙屏上的在途矛盾单。
-- 范围：operation_status IN (0,1,2)；已完成单可能已回写病历/首页，保留为质控缺陷，不做物理删除。
-- 幂等：收口后状态变为 4，重放 0 行。
-- ============================================================

SELECT a.id,
       a.apply_no,
       p.patient_name,
       p.gender,
       a.planned_operation_name,
       a.operation_room,
       a.operation_status,
       a.update_by,
       a.update_time
FROM `biz_operation_apply` a
JOIN `biz_patient` p ON p.id = a.patient_id
WHERE a.`del_flag` = 0
  AND p.`gender` = 2
  AND a.`operation_status` IN (0, 1, 2)
  AND a.`planned_operation_name` REGEXP '前列腺|睾丸|附睾|精索|阴茎|包皮|阴囊|精囊|隐睾|尿道下裂'
ORDER BY a.planned_start_time;

UPDATE `biz_operation_apply` a
JOIN `biz_patient` p ON p.id = a.patient_id
SET a.`operation_status` = 4,
    a.`cancel_reason` = '数据校正：女性患者不得安排男性专属生殖/泌尿术式（历史仿真数据，排台与术前核对已补拦截）',
    a.`cancel_time` = NOW(),
    a.`cancel_doctor_name` = '系统校正',
    a.`update_by` = 'admin',
    a.`update_time` = NOW()
WHERE a.`del_flag` = 0
  AND p.`gender` = 2
  AND a.`operation_status` IN (0, 1, 2)
  AND a.`planned_operation_name` REGEXP '前列腺|睾丸|附睾|精索|阴茎|包皮|阴囊|精囊|隐睾|尿道下裂';

SELECT COUNT(*) AS `剩余在途性别矛盾单`
FROM `biz_operation_apply` a
JOIN `biz_patient` p ON p.id = a.patient_id
WHERE a.`del_flag` = 0
  AND p.`gender` = 2
  AND a.`operation_status` IN (0, 1, 2)
  AND a.`planned_operation_name` REGEXP '前列腺|睾丸|附睾|精索|阴茎|包皮|阴囊|精囊|隐睾|尿道下裂';

-- 已完成/已取消历史单只回查，不自动改写：
-- SELECT a.id, a.apply_no, p.patient_name, a.operation_status,
--        a.planned_operation_name, a.operation_start_time, a.operation_end_time,
--        a.create_by, a.create_time, a.update_by, a.update_time, a.remark
-- FROM biz_operation_apply a
-- JOIN biz_patient p ON p.id = a.patient_id
-- WHERE a.del_flag = 0 AND p.gender = 2
--   AND a.planned_operation_name REGEXP '前列腺|睾丸|附睾|精索|阴茎|包皮|阴囊|精囊|隐睾|尿道下裂'
-- ORDER BY a.planned_start_time DESC;
