-- 490 急诊值班表由「排班值守中心」移入「门户」
-- 依据：该菜单定位是全院公开只读的「今天谁值班」查询（permission = schedule:erDuty:view，
--       原备注「急诊值班表（公开只读）：急诊三科当天已发布医生值班，全院可查」），属消费侧信息；
--       排班值守中心其余 14 项均为排班生产（编制标准/各类排班/审核/调班/点位与字典配置/历史查询）。
-- 只改挂载位置、排序与名称，路由 /er-duty 与权限码 schedule:erDuty:view 一律不动（前后端契约）。
UPDATE `sys_menu`
SET `parent_id`    = 100,
    `sort_order`   = 4,
    `menu_name`    = '急诊值班表',
    `update_by`    = 'admin',
    `update_time`  = NOW(),
    `update_by_id` = 1
WHERE `id` = 29605;

-- 回查一：菜单本身
-- SELECT id, menu_name, parent_id, sort_order, menu_type, path, permission, is_visible, status
-- FROM sys_menu WHERE id = 29605;

-- 回查二：门户子项顺序（101 工作台 / 102 消息中心(已隐藏) / 29654 统一待办 / 29605 急诊值班表）
-- SELECT id, menu_name, parent_id, sort_order, is_visible FROM sys_menu WHERE parent_id = 100 ORDER BY sort_order;