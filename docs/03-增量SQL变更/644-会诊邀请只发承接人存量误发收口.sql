-- 644-会诊邀请只发承接人：存量误发消息收口
--
-- 背景：
--   住院会诊邀请（biz_type='consult'，待办型）过去按「会诊科室全部在职员工」群发
--   （InpatientConsultationServiceImpl#notifyNewConsultation → listActiveEmployeesByDept）。
--   病区护士长、住院护士、技师、分诊护士一起进了收件箱：她们不持 ipd:consultation:list /
--   ipd:nutrition:consult，既接不了诊，点消息「查看」还会被会诊详情接口 403「没有权限访问」；
--   未读数还挂在顶栏铃铛上（实测病区护士长 370 条会诊消息、218 条未读，住院护士 1533 条）。
--
--   发送侧已改为「会诊科室里持该类会诊权限的人」：
--     普通/急会诊 → ipd:consultation:list（医师、科主任）
--     营养会诊   → ipd:nutrition:consult（营养科营养师）
--   本脚本只收口历史误发，不动医生/科主任/营养师名下任何一条。
--
-- 口径：
--   · 只命中「收件人名下岗位都持不到该类会诊权限」的 consult 消息。
--   · 会诊单本身早已完成/取消（这些待办已被 closeConsultTodo 收口），所以只把未读清掉；
--     handle_status=0 的顺带置「已关闭(2)」——收件人本就办不了，不该占待办位。
--   · 快照落 bak_consult_msg_misfire_20261223（216 行，全是病区护士长的未读邀请），需要回滚按它改回。
--   · 幂等：条件带 read_status=0 OR handle_status=0，重放 0 行；CREATE 用 IF NOT EXISTS。

START TRANSACTION;

CREATE TABLE IF NOT EXISTS `bak_consult_msg_misfire_20261223` AS
SELECT m.message_id,
       m.receiver_id,
       m.receiver_name,
       m.title,
       m.biz_id,
       c.consult_category,
       m.read_status,
       m.handle_status,
       m.send_time
FROM `sys_message` m
         JOIN `biz_consultation` c ON c.consultation_id = m.biz_id
WHERE m.biz_type = 'consult'
  AND (m.read_status = 0 OR m.handle_status = 0)
  AND NOT EXISTS (SELECT 1
                  FROM `sys_employee_post` p
                           JOIN `sys_role_menu` rm ON rm.role_id = p.role_id
                           JOIN `sys_menu` mu ON mu.id = rm.menu_id
                  WHERE p.employee_id = m.receiver_id
                    AND mu.del_flag = 0
                    AND mu.permission = (CASE WHEN c.consult_category = 2
                                              THEN 'ipd:nutrition:consult'
                                              ELSE 'ipd:consultation:list' END));

UPDATE `sys_message` m
    JOIN `biz_consultation` c ON c.consultation_id = m.biz_id
SET m.read_status   = 1,
    m.read_time     = IFNULL(m.read_time, NOW()),
    m.handle_status = CASE WHEN m.handle_status = 0 THEN 2 ELSE m.handle_status END
WHERE m.biz_type = 'consult'
  AND (m.read_status = 0 OR m.handle_status = 0)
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

-- 回查期望：剩余误发 0 行；快照 216 行
-- SELECT COUNT(*) FROM `sys_message` m JOIN `biz_consultation` c ON c.consultation_id = m.biz_id
-- WHERE m.biz_type='consult' AND (m.read_status=0 OR m.handle_status=0)
--   AND NOT EXISTS (SELECT 1 FROM `sys_employee_post` p JOIN `sys_role_menu` rm ON rm.role_id=p.role_id
--                   JOIN `sys_menu` mu ON mu.id=rm.menu_id
--                   WHERE p.employee_id=m.receiver_id AND mu.del_flag=0
--                     AND mu.permission=(CASE WHEN c.consult_category=2 THEN 'ipd:nutrition:consult' ELSE 'ipd:consultation:list' END));
-- SELECT COUNT(*) FROM `bak_consult_msg_misfire_20261223`;
