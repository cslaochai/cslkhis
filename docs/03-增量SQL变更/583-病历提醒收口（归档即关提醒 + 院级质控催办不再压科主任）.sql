-- ============================================================
-- 583 病历类提醒收口（两处）
--
-- 背景：以周海永（急诊内科·科主任）登录，收件箱 687 条里 152 条「病历超期未归档」、
--       36 条「门诊病历长期未提交（质控跟进）」，用户质疑「这些为什么塞给我」。
-- 查明：都不是投错了人，但都该消项。
--
-- ① emr-arch（病历超期未归档）：接收人取 archive.doctor_id，即病历书写医生本人——人是对的。
--    问题在闭环：这类 38 份病案的 archive_status 早已是 2（已归档），提醒却一条没关，而
--    MedicalRecordArchiveServiceImpl#doArchive 归档成功后压根没关该 archiveId 的提醒，
--    于是「每天催一条、归档当天起就该消失」，越积越多（38 份 × 每份 2 条档案记录 × 多天 = 152）。
--    → 代码已补 closeTodoByBiz（并在 SysMessageServiceImpl 里补了通知型消息的已读闭环），
--      本脚本清理存量里「病案已归档/已封存」的未读提醒。
--
-- ② emr-draft-overdue 的 L3 层：L3 语义是「科室督办后仍未闭环 → 交质控/医务纳入考核」，
--    但 sys_role_menu 把「病历质控」菜单（qc:recordQc:list）也授给了科主任角色——他确实要
--    看本科室质控台，于是按权限码圈 L3 接收人时把他算成了「质控/医务岗」，全院的长期未提交
--    病历天天压到科主任身上。L2（科室督办）本来就该到他，L3 不该。
--    → 代码已在 QualityControlServiceImpl#resolveQcHolders 排除 role:10037；
--      本脚本清掉存量里错投给科主任的 L3 通知。
--
-- 只删系统自动发出的这两类通知，人工发起的消息一律不动。
-- ============================================================

-- ① 病案已归档/已封存，名下的「超期未归档」提醒作废（未读的那些）
DELETE m
FROM `sys_message` m
INNER JOIN `biz_medical_record_archive` a ON a.`id` = m.`biz_id`
WHERE m.`biz_type` = 'emr-arch'
  AND m.`handle_status` IS NULL
  AND a.`archive_status` IN (2, 3);

-- ② 错投给科主任的院级质控催办（L3）
DELETE m
FROM `sys_message` m
INNER JOIN (
    SELECT DISTINCT p.`employee_id`
    FROM `sys_employee_post` p
    INNER JOIN `sys_role` r ON r.`id` = p.`role_id`
    WHERE r.`role_code` = '10037'
      AND r.`del_flag` = 0
) leader ON leader.`employee_id` = m.`receiver_id`
WHERE m.`biz_type` = 'emr-draft-overdue'
  AND JSON_EXTRACT(m.`payload`, '$.escalateLevel') = 3;

-- 回查（均应 0）：
-- select count(*) from sys_message m join biz_medical_record_archive a on a.id=m.biz_id
--   where m.biz_type='emr-arch' and a.archive_status in (2,3);
-- select count(*) from sys_message where biz_type='emr-draft-overdue'
--   and JSON_EXTRACT(payload,'$.escalateLevel')=3 and receiver_id in (9301,9302,9303);
