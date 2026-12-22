-- 629-转诊协调归口医务科，收口转诊僵尸待办
--
-- 背景：
--   转诊协调待办一直发给「当日行政总值班」。行政总值班按职能科室滚动排班，轮到信息中心就是
--   信息科管理员接单：2026-12-12 一天，李金信（信息中心）名下收到 16 条转诊协调待办，
--   全部指向 2026-09-28 登记后长期挂「待确认」的 4 张老单（每 2 小时催一次 × 4 张 × 当天 4 轮）。
--   那 4 张单 2026-12-15 已由刘冬琳确认 2 张、取消 2 张，但 16 条待办到今天还挂在待办里
--   ——待办 2026-12-12 发出、单子 2026-12-15 就办完了，用户看到「12 月 12 日的转诊」就是这个错位。
--
-- 口径（与代码同步，代码改动见 ReferralServiceImpl / ReferralCoordRoleConst）：
--   · 转诊归属是医务科：国卫办医政发〔2024〕21 号要求「医疗机构要设立转诊中心，或指定固定
--     职能部门承担转诊服务」；总值班的定位是「非办公时间代表院长处理事务」。
--   · 办公时间 08:00–18:00（与全院总值班白/夜班分界同口径）发医务科转诊协调岗：
--     角色 10036 医务科管理员 + 10045 医务调配员的全部在岗人员都发，谁先办谁闭环，
--     办完由 closeTodoByBiz 把其他人的同名待办一起收口（不会留下两人各挂一条）。
--   · 非办公时间仍发当日总值班代接，正文写明「次日 08:00 前回交医务科」——代接不改归属。
--   · 确认/完成/取消三处已补收口（closeTodoByBiz），本脚本清存量。
--   · 同一张单对同一人 24 小时只催一次（超时阈值 2 小时仍由 duty.coord.referral_pending_hours 管）。
--
-- 本脚本做三件事：
--   ① 给 10036 / 10045 补授「双向转诊」页与办理按钮（不授「新增」：登记是开单科室的动作）
--   ② 转诊单已终态的协调待办收口（已完成→已处理 1，已取消→已关闭 2）
--   ③ 同一张单同一个人名下多条待办只留最新一条，其余按「已关闭 2」折叠
--
-- 幂等：①靠 NOT EXISTS；②③只动 handle_status=0 的行，重放 0 行。
--
-- 回滚：
--   UPDATE sys_message SET handle_status = 0, read_status = 0, read_time = NULL
--     WHERE biz_type = 'duty-coord' AND title LIKE '转诊%' AND handle_status IN (1,2)
--       AND update_time >= '<执行时刻>';   -- 只回滚本脚本动过的行，须带时间界
--   DELETE FROM sys_role_menu WHERE id BETWEEN 6290000000000000001 AND 6290000000000000008;

START TRANSACTION;

-- ===== ① 转诊协调岗补授页面与按钮（菜单 312 + 按钮 2042 修改 / 2043 删除=退回） =====
-- 10036 医务科管理员（role_id=26）：双向转诊办公室主岗
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time)
SELECT 6290000000000000001, 26, 300, 'sql629', NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 26 AND menu_id = 300);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time)
SELECT 6290000000000000002, 26, 312, 'sql629', NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 26 AND menu_id = 312);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time)
SELECT 6290000000000000003, 26, 2042, 'sql629', NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 26 AND menu_id = 2042);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time)
SELECT 6290000000000000004, 26, 2043, 'sql629', NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 26 AND menu_id = 2043);

-- 10045 医务调配员（role_id=35）：主岗无人时的备份承接人（此前连「住院管理」目录都没有）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time)
SELECT 6290000000000000005, 35, 300, 'sql629', NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 35 AND menu_id = 300);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time)
SELECT 6290000000000000006, 35, 312, 'sql629', NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 35 AND menu_id = 312);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time)
SELECT 6290000000000000007, 35, 2042, 'sql629', NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 35 AND menu_id = 2042);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time)
SELECT 6290000000000000008, 35, 2043, 'sql629', NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 35 AND menu_id = 2043);

-- ===== ② 终态转诊单的协调待办收口 =====
-- 只动标题以「转诊」开头的行：duty-coord 还被等床/值班日志共用，biz_id 跨表可能撞号
-- 已完成（2）：协调动作确实做完了 → 已处理（1）
UPDATE sys_message m
JOIN biz_referral r ON r.referral_id = m.biz_id
SET m.handle_status = 1, m.read_status = 1, m.read_time = NOW()
WHERE m.biz_type = 'duty-coord'
  AND m.title LIKE '转诊%'
  AND m.handle_status = 0
  AND r.referral_status = 2;

-- 已取消（3）：单子退掉了，没人再需要这条待办 → 已关闭（2）
UPDATE sys_message m
JOIN biz_referral r ON r.referral_id = m.biz_id
SET m.handle_status = 2, m.read_status = 1, m.read_time = NOW()
WHERE m.biz_type = 'duty-coord'
  AND m.title LIKE '转诊%'
  AND m.handle_status = 0
  AND r.referral_status = 3;

-- ===== ③ 同单同人多条待办只留最新一条 =====
-- 判重窗口从 2 小时放到 24 小时之前，同一张单一天能催 8 轮；历史重复行按「已关闭」折叠，
-- 留最新一条继续跟着业务走（它才是收件人需要点的那一条）。
UPDATE sys_message m
JOIN (
  SELECT biz_id, receiver_id, MAX(message_id) AS keep_id
  FROM sys_message
  WHERE biz_type = 'duty-coord' AND title LIKE '转诊%' AND handle_status = 0
  GROUP BY biz_id, receiver_id
  HAVING COUNT(*) > 1
) k ON k.biz_id = m.biz_id AND k.receiver_id = m.receiver_id
SET m.handle_status = 2, m.read_status = 1, m.read_time = NOW()
WHERE m.biz_type = 'duty-coord'
  AND m.title LIKE '转诊%'
  AND m.handle_status = 0
  AND m.message_id <> k.keep_id;

COMMIT;

-- 回查 1：转诊类未处理待办应为 0（本脚本执行前 dev 库 222 条，涉及 166 张单、5 个收件人）
-- SELECT COUNT(*) AS referral_todo_left FROM sys_message
-- WHERE biz_type = 'duty-coord' AND title LIKE '转诊%' AND handle_status = 0;

-- 回查 2：授权（期望 4 行/角色，role 26 已含 300 时仍为 4 行）
-- SELECT r.role_code, rm.menu_id FROM sys_role r JOIN sys_role_menu rm ON rm.role_id = r.id
-- WHERE r.role_code IN ('10036','10045') AND rm.menu_id IN (300,312,2042,2043) ORDER BY r.role_code, rm.menu_id;

-- 回查 3：李金信（信息中心）名下转诊待办应为 0，等床类不受影响
-- SELECT receiver_name, LEFT(title,6) AS t, COUNT(*) AS c FROM sys_message
-- WHERE biz_type = 'duty-coord' AND handle_status = 0 GROUP BY receiver_name, t ORDER BY c DESC;
