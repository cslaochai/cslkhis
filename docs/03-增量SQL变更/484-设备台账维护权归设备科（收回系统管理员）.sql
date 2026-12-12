-- 484-设备台账维护权归设备科（收回系统管理员）
-- 背景：设备建档/编辑/停用/维保登记/计量登记共用同一 upsert 与状态入口，前端按钮码 asset:equipment:add(2125)、
--       删除码 2126，页面 902。目前系统管理员(10012) 与设备与供应室管理员(10049) 同时持有，
--       设备台账的实际维护动作应由设备科承担，管理员不再代办。
-- 本脚本：按权限码前缀收回系统管理员的 asset:equipment:%（902/2125/2126 一并摘掉，菜单入口同时消失）。
--       菜单行与按钮码本体保留，将来需要可在「角色管理」重新勾选；设备科 10049 的授权不动。
-- 影响：管理员侧栏「物资设备 → 设备管理」入口消失，后端 asset:equipment:* 一律 403；
--       物资耗材(901)/CSSD(903)/医废(904)/耗材字典(2921)/器械包模板(2932) 不受影响。
-- 执行后：清 his:perm:role:* 缓存（TTL 10 分钟）。

START TRANSACTION;

-- ① 收回：系统管理员不再持有设备的任何码
DELETE rm FROM sys_role_menu rm
    INNER JOIN sys_menu m ON m.id = rm.menu_id
    INNER JOIN sys_role r ON r.id = rm.role_id
WHERE r.role_code = '10012'
  AND m.permission LIKE 'asset:equipment:%';

COMMIT;

-- 回查 1：现在持设备码的角色（预期只有 10049 设备与供应室管理员）
SELECT r.role_code, r.role_name, m.id AS menu_id, m.menu_name, m.permission
FROM sys_role_menu rm
         JOIN sys_role r ON r.id = rm.role_id
         JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.permission LIKE 'asset:equipment:%'
ORDER BY r.role_code, m.id;

-- 回查 2：系统管理员在设备域残留的码（预期空）
SELECT m.id, m.menu_name, m.permission
FROM sys_role_menu rm
         JOIN sys_role r ON r.id = rm.role_id
         JOIN sys_menu m ON m.id = rm.menu_id
WHERE r.role_code = '10012'
  AND m.permission LIKE 'asset:%'
ORDER BY m.id;

-- 回滚（把设备码还给系统管理员；仅本脚本回退用）：
-- INSERT IGNORE INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
-- VALUES (4840000000000000101, 1, 902, 'admin', NOW(), 'admin', NOW(), 0, 0),
--        (4840000000000000102, 1, 2125, 'admin', NOW(), 'admin', NOW(), 0, 0),
--        (4840000000000000103, 1, 2126, 'admin', NOW(), 'admin', NOW(), 0, 0);