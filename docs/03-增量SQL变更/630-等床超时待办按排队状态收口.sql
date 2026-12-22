-- 630-等床超时待办按排队记录状态收口
--
-- 背景：
--   等床超时协调（BedCenterServiceImpl#escalateWaitToDuty）只发不收：安排床位、办理入院、
--   取消排队三条结束路径都不关这条待办，于是「患者早收治了、待办还在喊已等 N 小时」。
--   加上收件人是「当日行政总值班」（按职能科室滚动排班），一个等床单挂着不动就会依次
--   落到当天轮值的人头上：dev 库现存 18 条未处理等床待办 = 6 张单 × 3 位总值班
--   （李金信 12-12、钱婷玲 12-13、余玉兰 12-14，每人每单一条）。
--
-- 口径（与代码同步，改动见 BedCenterServiceImpl）：
--   · 两个时间参数分开：「超时阈值」判等多久算超时（duty.coord.bed_wait_hours，默认 24 小时），
--     「重发间隔」判同单同人多久提醒一次（ESCALATE_REPEAT_HOURS，固定 24 小时）。
--     过去共用阈值参数，把阈值调成 2 小时就等于每 2 小时刷一遍收件箱。
--   · 状态推进即收口：安排床位 / 办理入院 → 已处理（1）；取消排队 / 住院证作废 → 已关闭（2）。
--   · 跨科调配协调（标题「跨科调配协调：」，biz_id = 调配单 ID）另算一条事，不在本脚本范围。
--
-- 本脚本做三件事：
--   ① 排队记录已不在「等待中」的等床待办收口（已收治/已安排 → 1，已取消/记录已不存在 → 2）
--   ② 同一张单同一个人名下多条待办只留最新一条，其余按「已关闭 2」折叠
--   ③ 两个协调参数的显示名对齐代码口径（阈值就是阈值，不再叫「催总值班时限」）
--
-- 幂等：只动 handle_status=0 的行，重放 0 行。
--
-- 回滚（须带时间界，只回滚本脚本动过的行）：
--   UPDATE sys_message SET handle_status = 0, read_status = 0, read_time = NULL
--     WHERE biz_type = 'duty-coord' AND title LIKE '等床%' AND handle_status IN (1,2)
--       AND update_time >= '<执行时刻>';

START TRANSACTION;

-- ===== ① 排队已终态的等床待办收口 =====
-- 只动标题以「等床」开头的行：duty-coord 还被转诊/跨科调配/值班日志共用，biz_id 跨表可能撞号。
-- 记录不存在（软删或数据重置）按「已关闭」处理：没有证据说这张单办成了。
UPDATE sys_message m
LEFT JOIN biz_bed_wait w ON w.id = m.biz_id AND w.del_flag = 0
SET m.handle_status = CASE WHEN w.wait_status IN (1, 2) THEN 1 ELSE 2 END,
    m.read_status = 1,
    m.read_time = NOW()
WHERE m.biz_type = 'duty-coord'
  AND m.title LIKE '等床%'
  AND m.handle_status = 0
  AND (w.id IS NULL OR w.wait_status IN (1, 2, 3));

-- ===== ② 同单同人多条待办只留最新一条 =====
UPDATE sys_message m
JOIN (
  SELECT biz_id, receiver_id, MAX(message_id) AS keep_id
  FROM sys_message
  WHERE biz_type = 'duty-coord' AND title LIKE '等床%' AND handle_status = 0
  GROUP BY biz_id, receiver_id
  HAVING COUNT(*) > 1
) k ON k.biz_id = m.biz_id AND k.receiver_id = m.receiver_id
SET m.handle_status = 2, m.read_status = 1, m.read_time = NOW()
WHERE m.biz_type = 'duty-coord'
  AND m.title LIKE '等床%'
  AND m.handle_status = 0
  AND m.message_id <> k.keep_id;

-- ===== ③ 参数显示名对齐（铺底 sys_config.sql 同步，幂等：值相同则 0 行） =====
UPDATE sys_config SET config_name = '等床超时提醒阈值'
WHERE config_key = 'duty.coord.bed_wait_hours' AND config_name <> '等床超时提醒阈值';

UPDATE sys_config SET config_name = '转诊待确认超时提醒阈值'
WHERE config_key = 'duty.coord.referral_pending_hours' AND config_name <> '转诊待确认超时提醒阈值';

COMMIT;

-- 回查 1：等床类未处理待办应为 0（dev 库执行前 18 条，6 张单 × 3 人）
-- SELECT COUNT(*) AS bed_wait_todo_left FROM sys_message
-- WHERE biz_type = 'duty-coord' AND title LIKE '等床%' AND handle_status = 0;

-- 回查 2：duty-coord 全量未处理应为 0（629 已清转诊类，本脚本清等床类）
-- SELECT receiver_name, LEFT(title, 6) AS t, COUNT(*) AS c FROM sys_message
-- WHERE biz_type = 'duty-coord' AND handle_status = 0 GROUP BY receiver_name, t;
