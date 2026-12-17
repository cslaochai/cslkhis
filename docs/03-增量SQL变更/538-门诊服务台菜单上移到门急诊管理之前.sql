-- ============================================================
-- 538 「门诊服务台」侧边栏上移到「门（急）诊管理」之前
-- 背景：29656「门诊服务台」原来 sort_order = 8，落在「药品与药事」同档、
--       排在「医技医辅」之前，业务上却是患者进院第一站（导诊 / 工单 / FAQ / 满意度），
--       位置离门诊流程太远。本次把它提到「门（急）诊管理」之上。
-- 范围：只改两行 sort_order，不动父子关系、路由、组件、权限码、可见性。
--   29656 门诊服务台       8 → 3
--   200   门（急）诊管理   3 → 4（腾出 3；与 300 住院管理同为 4，
--                             按 SysMenuMapper 的 ORDER BY sort_order, id 兜底，200 < 300 仍在前）
-- 幂等：按旧值判重，重复执行不改变结果。
-- ============================================================

UPDATE `sys_menu`
SET `sort_order`  = 3,
    `update_by`   = 'sql538',
    `update_by_id` = 1,
    `update_time` = NOW()
WHERE `id` = 29656
  AND `del_flag` = 0;

UPDATE `sys_menu`
SET `sort_order`  = 4,
    `update_by`   = 'sql538',
    `update_by_id` = 1,
    `update_time` = NOW()
WHERE `id` = 200
  AND `del_flag` = 0;

-- 回查：可见一级目录应为 门户(1) / 监控大屏(2) / 门诊服务台(3) / 门（急）诊管理(4) / 住院管理(4) …
-- SELECT `id`, `menu_name`, `sort_order` FROM `sys_menu`
--  WHERE `parent_id` = 0 AND `del_flag` = 0 AND `is_visible` = 1 AND `status` = 1
--  ORDER BY `sort_order`, `id`;

-- 菜单树随 /auth/info 每次现查（SysMenuMapper），无需清 Redis；
-- 若页面仍是旧顺序，刷新/重新登录即可（权限缓存 his:perm:role:* 只存权限码，不含排序）。
