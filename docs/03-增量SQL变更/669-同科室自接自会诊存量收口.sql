-- 669-同科室自接自会诊存量收口
--
-- 背景：
--   仿真按 consult.in-dept-ratio（0.15）滚动发起科内会诊（consult_type=1，from_dept_id = to_dept_id），
--   接诊阶段用「受邀科室医师会话」，科内单的受邀科室就是申请科室，科室里只有一个医师会话时
--   申请人就接了自己的单。库里 15 条全是「科内 + 同科室 + 申请医师 = 接诊医师」，
--   病历上留的是一条没有会诊方的结论（例：HZ202612220011 内分泌科 肖金萍 → 肖金萍）。
--
--   HIS 侧已收口（InpatientConsultationServiceImpl）：
--     · save/update：科内会诊必须指定会诊医师（本科上级医师/专业组），且不能指定本人；
--     · accept：不能接诊本人发起的会诊。
--   仿真侧（cssimlab ConsultService）改为：科内会诊指定科主任为会诊医师、由科主任会话接诊。
--
-- 口径：
--   · 这 15 条不是临床业务数据，逻辑删除（del_flag=1），会诊单号段 HZ2026… 仍在快照表留档；
--   · 对应待办消息置「已关闭」（handle_status=2），不再留在医生收件箱里等人接；
--   · 幂等：条件只认「科内 + 同科室 + 申请=接诊」，重放 0 行；CREATE 用 IF NOT EXISTS。
--
-- 回查期望：命中 0 行；快照 15 行；sys_message 里这批单的待办 0 条（handle_status IN (0,1)）。

START TRANSACTION;

CREATE TABLE IF NOT EXISTS `bak_consult_in_dept_self_20261224` AS
SELECT *
FROM `biz_consultation`
WHERE del_flag = 0
  AND consult_type = 1
  AND from_dept_id = to_dept_id
  AND apply_doctor_id = accept_doctor_id;

UPDATE `sys_message` m
    JOIN `biz_consultation` c ON c.consultation_id = m.biz_id
SET m.handle_status = 2
WHERE m.biz_type = 'consult'
  AND m.handle_status IN (0, 1)
  AND c.del_flag = 0
  AND c.consult_type = 1
  AND c.from_dept_id = c.to_dept_id
  AND c.apply_doctor_id = c.accept_doctor_id;

UPDATE `biz_consultation`
SET del_flag = 1
WHERE del_flag = 0
  AND consult_type = 1
  AND from_dept_id = to_dept_id
  AND apply_doctor_id = accept_doctor_id;

COMMIT;
