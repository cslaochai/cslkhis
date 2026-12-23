-- 644-会诊邀请只发承接人：存量误发消息撤回
--
-- 背景：
--   住院会诊邀请（biz_type='consult'）过去按「会诊科室全部在职员工」群发
--   （InpatientConsultationServiceImpl#notifyNewConsultation → listActiveEmployeesByDept）。
--   病区护士长、住院护士、技师、排班员一起进了收件箱：她们不持 ipd:consultation:list /
--   ipd:nutrition:consult，既接不了诊，点消息「查看」还会被会诊详情接口 403「没有权限访问」。
--   实测 3306 条会诊消息落在 1548 个收件人头上：住院护士 1533、病区护士长 370（未读 218）、
--   门诊分诊护士 93、科室排班员 54…… 医生/科主任/营养师名下才是真会诊。
--
--   发送侧已改为「会诊科室里持该类会诊权限的人」（一个都没有则退回科主任）：
--     普通/急会诊 → ipd:consultation:list（医师、科主任）
--     营养会诊   → ipd:nutrition:consult（营养师）
--
-- 口径：
--   · 误发的待办消息是「撤回」，不是「标已读」：留在收件箱里她还得一条条点开看正文，
--     而正文讲的是别人的会诊，留着就是垃圾。会诊单本身在 biz_consultation 留档，不受影响。
--   · 只删「收件人名下岗位都持不到该类会诊权限」的行；医生/科主任/营养师一条不动。
--   · 删前整表快照 bak_consult_msg_misfire_full_20261223，要回滚按它插回。
--   · 幂等：条件只看权限归属，重放 0 行；CREATE 用 IF NOT EXISTS。

START TRANSACTION;

CREATE TABLE IF NOT EXISTS `bak_consult_msg_misfire_full_20261223` AS
SELECT m.*
FROM `sys_message` m
         JOIN `biz_consultation` c ON c.consultation_id = m.biz_id
WHERE m.biz_type = 'consult'
  AND NOT EXISTS (SELECT 1
                  FROM `sys_employee_post` p
                           JOIN `sys_role_menu` rm ON rm.role_id = p.role_id
                           JOIN `sys_menu` mu ON mu.id = rm.menu_id
                  WHERE p.employee_id = m.receiver_id
                    AND mu.del_flag = 0
                    AND mu.permission = (CASE WHEN c.consult_category = 2
                                              THEN 'ipd:nutrition:consult'
                                              ELSE 'ipd:consultation:list' END));

DELETE m
FROM `sys_message` m
         JOIN `biz_consultation` c ON c.consultation_id = m.biz_id
WHERE m.biz_type = 'consult'
  AND NOT EXISTS (SELECT 1
                  FROM `sys_employee_post` p
                           JOIN `sys_role_menu` rm ON rm.role_id = p.role_id
                           JOIN `sys_menu` mu ON mu.id = rm.menu_id
                  WHERE p.employee_id = m.receiver_id
                    AND mu.del_flag = 0
                    AND mu.permission = (CASE WHEN c.consult_category = 2
                                              THEN 'ipd:nutrition:consult'
                                              ELSE 'ipd:consultation:list' END));

COMMIT;

-- 回查期望：误发剩 0 行；快照 2297 行；病区护士长/住院护士名下会诊消息 0 条
-- SELECT COUNT(*) FROM `bak_consult_msg_misfire_full_20261223`;
-- SELECT COUNT(*) FROM `sys_message` m JOIN `biz_consultation` c ON c.consultation_id = m.biz_id
-- WHERE m.biz_type='consult' AND NOT EXISTS (SELECT 1 FROM `sys_employee_post` p
--   JOIN `sys_role_menu` rm ON rm.role_id=p.role_id JOIN `sys_menu` mu ON mu.id=rm.menu_id
--   WHERE p.employee_id=m.receiver_id AND mu.del_flag=0
--     AND mu.permission=(CASE WHEN c.consult_category=2 THEN 'ipd:nutrition:consult' ELSE 'ipd:consultation:list' END));
-- SELECT COUNT(*) FROM `sys_message` m JOIN `sys_employee_post` p ON p.employee_id=m.receiver_id
--   JOIN `sys_role` r ON r.id=p.role_id WHERE m.biz_type='consult' AND r.role_name IN ('病区护士长','住院护士');
