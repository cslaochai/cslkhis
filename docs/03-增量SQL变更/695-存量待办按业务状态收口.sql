-- 695 存量待办业务判定收口：业务已推进/对象已消失的催办关闭，日报预警类转通知
-- 背景：694 之后待办池剩 499 条。逐类回查业务主表发现两类问题：
--   1) 结果告知/日报/预警被发成待办（DRG 每日待补编码、医保对账日报、证书到期预警、更正已批准）；
--   2) 催办指向的业务早已推进（住院文书停在草稿但患者已出院、出院记录缺失但患者已出院、
--      急诊交班班次已结束、患者已接诊、手术已完成或取消、转诊已确认、病历对象已不存在），
--      以及同一员工多岗位重复发签名资格催办（87 条发给同一个收件人）。
-- 口径：
--   A 段 结果告知 → handle_status=NULL（通知型，只计已读）
--   B 段 业务已推进 → handle_status=2（已关闭），不回写业务表
--   仍在等待中的不收口（等床 wait_status=0、转诊待确认 referral_status=0、外出未归 leave_status=3、
--   病历已提交待补签、清点中的手术清点单），留给对应岗位。
-- 回滚：快照表 sys_message_todo_bak2_20261225
-- 幂等：全部语句带 handle_status = 0，重跑 0 行。
-- 说明：B1/B2 是把「患者已出院、文书/出院记录没补」的历史造数遗留当历史待办收口，
--   不代表这些病历在质控上是干净的；真要补需在病案管理科按病历完整性流程处理。
-- ⚠ 执行记录（2026-12-25）：15 句全部 OK，待办 499 → 140。
--   A 段置通知 9 条；B1 关 200、B2 关 128、B3 关 10、B4 关 2、B5 关 2、B6 关 1、B7 关 6、B9 关 1；
--   B8 实际 0 行——87 条 sign-review 是 87 个不同员工各一条（biz_id 为 sys_employee.id），并非同人重复。
--   剩余 140 条：sign-review 87（同一个收件人蒋林浩，87 人待办证书）、sign 36（门诊病历待补签）、
--   op-count 10（12-24/25 手术的清点单未完成或无清点单）、duty-coord 6（3 张转诊待确认 + 3 个候床中）、
--   leave-overdue 1（12-25 请假逾期未归）。这些业务都没做完，不属僵尸，留给对应岗位。

DROP TABLE IF EXISTS sys_message_todo_bak2_20261225;
CREATE TABLE sys_message_todo_bak2_20261225 AS
SELECT * FROM sys_message WHERE handle_status = 0;

-- A 结果告知 / 日报 / 预警 → 通知型
UPDATE sys_message SET handle_status = NULL, update_time = NOW()
 WHERE handle_status = 0
   AND biz_type IN ('drg-ungrouped', 'ins-reconcile', 'emp-qual', 'emr-correction');

-- B1 住院文书超时未提交：文书仍是草稿，且患者已出院（或住院记录已不在）
UPDATE sys_message m
  JOIN biz_inpatient_record r ON r.id = m.biz_id
  LEFT JOIN biz_admission a ON a.admission_id = r.admission_id
   SET m.handle_status = 2, m.update_time = NOW()
 WHERE m.handle_status = 0 AND m.biz_type = 'inpat-draft-overdue'
   AND r.record_status = 1
   AND (a.admission_id IS NULL OR a.admit_status = 0);

-- B2 出院记录超时未建：患者已出院/已转出
UPDATE sys_message m
  JOIN biz_admission a ON a.admission_id = m.biz_id
   SET m.handle_status = 2, m.update_time = NOW()
 WHERE m.handle_status = 0 AND m.biz_type = 'inpat-discharge-missing'
   AND a.admit_status IN (0, 2);

-- B3 急诊交班接收：班次已结束
UPDATE sys_message m
  JOIN biz_emergency_handover h ON h.id = m.biz_id
   SET m.handle_status = 2, m.update_time = NOW()
 WHERE m.handle_status = 0 AND m.biz_type = 'emg-ho'
   AND h.period_end < NOW();

-- B4 急诊候诊超时 / 分诊升级：患者已不在候诊
UPDATE sys_message m
  JOIN biz_emergency e ON e.id = m.biz_id
   SET m.handle_status = 2, m.update_time = NOW()
 WHERE m.handle_status = 0 AND m.biz_type IN ('emg-wait', 'emg-reeval-up')
   AND e.emergency_status <> 1;

-- B5 手术器械清点：手术已完成/已取消，或清点单已完成
UPDATE sys_message m
  JOIN biz_operation_apply a ON a.id = m.biz_id
  LEFT JOIN biz_operation_count c ON c.apply_id = a.id
   SET m.handle_status = 2, m.update_time = NOW()
 WHERE m.handle_status = 0 AND m.biz_type = 'op-count'
   AND (a.operation_status IN (3, 4) OR c.status = 1);

-- B6 转诊协调：转诊已确认或已完成
UPDATE sys_message m
  JOIN biz_referral f ON f.referral_id = m.biz_id
   SET m.handle_status = 2, m.update_time = NOW()
 WHERE m.handle_status = 0 AND m.biz_type = 'duty-coord'
   AND f.referral_status <> 0;

-- B7 病历待补签：病历对象已不存在（门诊病历与住院病历都查不到）
UPDATE sys_message m
   SET m.handle_status = 2, m.update_time = NOW()
 WHERE m.handle_status = 0 AND m.biz_type = 'sign'
   AND NOT EXISTS (SELECT 1 FROM biz_medical_record r WHERE r.id = m.biz_id)
   AND NOT EXISTS (SELECT 1 FROM biz_inpatient_record r WHERE r.id = m.biz_id);

-- B8 签名资格办理：同一员工多岗位重复催办，只留最新一条
DROP TABLE IF EXISTS tmp_signreview_keep_20261225;
CREATE TABLE tmp_signreview_keep_20261225 AS
SELECT message_id FROM (
  SELECT message_id, ROW_NUMBER() OVER (PARTITION BY biz_id ORDER BY message_id DESC) rn
    FROM sys_message WHERE handle_status = 0 AND biz_type = 'sign-review'
) x WHERE x.rn > 1;

UPDATE sys_message m JOIN tmp_signreview_keep_20261225 k ON k.message_id = m.message_id
   SET m.handle_status = 2, m.update_time = NOW()
 WHERE m.handle_status = 0;

DROP TABLE tmp_signreview_keep_20261225;

-- B9 病危通知待上级审签：通知已签发/已签收
UPDATE sys_message m
  JOIN biz_critical_notice n ON n.id = m.biz_id
   SET m.handle_status = 2, m.update_time = NOW()
 WHERE m.handle_status = 0 AND m.biz_type = 'notice-review'
   AND n.notice_status IN (2, 3);
