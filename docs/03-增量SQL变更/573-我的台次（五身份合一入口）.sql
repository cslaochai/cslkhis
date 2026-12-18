-- =====================================================================================
-- 573-我的台次（主刀 / 助手 / 麻醉 / 巡回 / 洗手 五身份合一入口）
--
-- 背景（2026-12-18）：手术室护士（巡回 / 器械）在系统里没有任何「我今天站哪台」的入口。
--   她能进的 306 手术排期是按「手术申请单」排的列表，答不了三件事：
--     ① 我今天有几台、几点、在几号间；
--     ② 我在这台是主刀还是巡回还是洗手（五类身份混在一张表的不同列里）；
--     ③ 上一台谁交给我、我这台交给谁（接台找人）。
--   排台总表 / 利用率是调度、护士长、医务处看的（572 已独立成 ipd:surgery:matrix /
--   ipd:surgery:utilization 两枚码，护士角色没有），不能用它们顶替一线入口。
--
-- 本脚本只做一件事：加一枚页面菜单 ipd:surgery:myList + 后端端点 listMyCases。
--   五类身份由后端按【当前登录人】在 surgeon_id / assistant_ids / anesthetist_id /
--   circulating_nurse_id / scrub_nurse_id 五列上自匹配，前端不传 employeeId、不选人。
--
-- ⚠ 二期（本次不做，做完才能收回 306）：
--   护士现在还留着 306，因为她要的「术前核对 / 开台 / 完成登记」按钮都挂在
--   手术申请列表的行操作上。等「我的台次」卡片挂上这三个动作后，再从角色 32 收回 306，
--   否则收早了 = 护士当天没法核对、没法开台。
--
-- 幂等：三条 insert 都带 NOT EXISTS 三重判重（id / menu_key / permission / role+menu），
--       dev 库多会话共用，撞别人占的 id 会静默跳 0 行。
-- =====================================================================================

-- 1) 页面菜单（挂 29810 手术麻醉目录，sort=2 紧跟「手术排期」306；306 占 1，309 占 3）
INSERT INTO sys_menu
  (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
   is_frame, is_cache, open_type, is_visible, status, create_by, create_time, update_by, update_time,
   del_flag, remark, create_by_id, update_by_id)
SELECT 8930000000000000120, '我的台次', 29810, 2, 2, '/surgery-my-cases', 'surgery/SurgeryMyCases',
       'ipd.surgery.myCases', 'Calendar', 'ipd:surgery:myList',
       0, 0, 1, 1, 1, 'sql573', '2026-12-18 11:00:00', 'sql573', '2026-12-18 11:00:00',
       0, '医护本人当天台次（主刀/助手/麻醉/巡回/洗手五身份合一，含上一台/下一台交接人）；排台总表与利用率不在此处',
       1, 1
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM sys_menu
  WHERE id = 8930000000000000120 OR menu_key = 'ipd.surgery.myCases' OR permission = 'ipd:surgery:myList'
);

-- 2) 父目录 29810 补齐（侧边栏按父目录渲染，缺父目录则整片不可见）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000360, 32, 29810, 'sql573', '2026-12-18 11:00:00', 'sql573', '2026-12-18 11:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 32 AND menu_id = 29810)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000360);

-- 3) 授我的台次：2 医生 / 8 急诊医生 / 27 科主任 / 31 麻醉医师 / 32 手术室护士
--    45 手术室调度不给（她看排台总表，不需要「我的台次」）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000361, 2, 8930000000000000120, 'sql573', '2026-12-18 11:00:00', 'sql573', '2026-12-18 11:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 2 AND menu_id = 8930000000000000120)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000361);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000362, 8, 8930000000000000120, 'sql573', '2026-12-18 11:00:00', 'sql573', '2026-12-18 11:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 8 AND menu_id = 8930000000000000120)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000362);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000363, 27, 8930000000000000120, 'sql573', '2026-12-18 11:00:00', 'sql573', '2026-12-18 11:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 27 AND menu_id = 8930000000000000120)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000363);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000364, 31, 8930000000000000120, 'sql573', '2026-12-18 11:00:00', 'sql573', '2026-12-18 11:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 31 AND menu_id = 8930000000000000120)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000364);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000365, 32, 8930000000000000120, 'sql573', '2026-12-18 11:00:00', 'sql573', '2026-12-18 11:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 32 AND menu_id = 8930000000000000120)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000365);

-- 4) 回查（跑完必须看：菜单 1 行 + 授权 6 行；缺行说明 id 被别人占了，换段重跑）
SELECT id, menu_name, parent_id, path, component, permission, status
FROM sys_menu
WHERE id = 8930000000000000120;

SELECT rm.id, rm.role_id, r.role_name, rm.menu_id
FROM sys_role_menu rm
         LEFT JOIN sys_role r ON r.id = rm.role_id AND r.del_flag = 0
WHERE rm.menu_id IN (29810, 8930000000000000120)
  AND rm.role_id IN (2, 8, 27, 31, 32)
ORDER BY rm.menu_id, rm.role_id;

-- 5) 清权限缓存（10 分钟 TTL；不清则前端切角色看不到新菜单）
--    在 redis-cli 执行：DEL his:perm:role:*
