-- 550-设备报警中心更名与护士收回大屏/告警权限
-- 背景：
--   1) 告警中心（/iot-events，biz_iot_event 设备告警事件闭环）是设备科业务，不是护士工作台入口，
--      更名为「设备报警中心」。设备与供应室管理员(role 39) 已持有该菜单与按钮码，无需补授。
--   2) 护士(role 3) 当前被授了「监控大屏」目录(3770000000000000101) 及 病区患者监护(359...101)、
--      告警中心(386...101)、急诊大屏(453...102)。护士不应看到监控大屏目录与设备告警中心，
--      全部收回。病区护理墙屏走 /board/ward?deptId=&wardId=（不套布局、不进侧栏菜单）。
-- 影响：sys_menu 改 1 行；sys_role_menu 删 role 3 共 4 行。
-- 执行后需清权限缓存：his:perm:role:*（TTL 10 分钟，或手动 DEL）。

-- 1) 更名（原地改，menu_key/permission/路由不动，避免断引用）
UPDATE sys_menu
SET menu_name = '设备报警中心',
    remark = '设备科用：设备告警事件查询与处理闭环（biz_iot_event）',
    update_by = 'sql550',
    update_time = NOW()
WHERE id = 3860000000000000101;

-- 2) 护士(role_id=3) 收回监控大屏目录及其下病区患者监护、设备报警中心、急诊大屏
DELETE FROM sys_role_menu
WHERE role_id = 3
  AND menu_id IN (3770000000000000101, 3590000000000000101, 3860000000000000101, 4530000000000000102);

-- 回查
-- SELECT id, menu_name, parent_id, path, permission FROM sys_menu WHERE id IN (3770000000000000101, 3590000000000000101, 3860000000000000101, 4530000000000000102);
-- SELECT role_id, menu_id FROM sys_role_menu WHERE role_id = 3 AND menu_id IN (3770000000000000101, 3590000000000000101, 3860000000000000101, 4530000000000000102);  -- 期望 0 行
-- SELECT role_id, menu_id FROM sys_role_menu WHERE menu_id = 3860000000000000101 ORDER BY role_id;  -- 期望含 39 设备与供应室管理员