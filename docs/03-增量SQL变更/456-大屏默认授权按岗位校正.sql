-- 456 大屏默认授权按岗位校正
-- 背景：453 铺底时「病区护理大屏」被无差别挂给了每个岗位，导致药剂师、药库管理员、手术室护士
--       登录后也能进病区墙屏；反过来急诊医生、门诊分诊护士、前台导诊一块屏都没有。
-- 本文件只重写下列 12 个岗位在「监控大屏」这一段菜单里的授权，其余菜单行不动；系统管理员不在此列（恒全量）。
--
-- 默认口径（真实医院岗位视角，管理员可在「系统管理 → 大屏授权」里随时改）：
--   医生            门诊候诊屏
--   护士            病区护理大屏、病区患者监护、急诊大屏、告警中心
--   护士长          病区护理大屏、病区患者监护、门诊候诊屏、急诊大屏、手术室公告屏、告警中心
--   科护士长        病区护理大屏、病区患者监护、告警中心
--   护理部主任      病区护理大屏、病区患者监护、告警中心
--   手术室护士      手术室公告屏、医用气体监测、告警中心
--   急诊医生        急诊大屏
--   门诊分诊护士    门诊候诊屏、急诊大屏
--   前台导诊        门诊候诊屏
--   药剂师          取药叫号屏、药房冷链监控、告警中心
--   药库管理员      药房冷链监控、告警中心
--   设备与供应室管理员 物联网设备监控、医用气体监测、资产定位与维保、告警中心

-- 1) 先撤掉这 12 个岗位在大屏目录这一段里的旧授权
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
WHERE r.role_code IN ('10013', '10014', '10021', '10040', '10039', '10042',
                      '10019', '10020', '10018', '10016', '10047', '10049')
  AND (rm.menu_id = 3770000000000000101
       OR rm.menu_id IN (SELECT id FROM sys_menu WHERE parent_id = 3770000000000000101));

-- 2) 按岗位重铺：每行都带目录 id，否则侧边栏整段不显示
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time,
                           create_by_id, update_by_id)
SELECT 4560000000000010000 + ROW_NUMBER() OVER (ORDER BY x.role_code, x.menu_id),
       r.id, x.menu_id, 'admin', NOW(), 'admin', NOW(), 1, 1
FROM (
    -- 屏行：role_code, menu_id
    SELECT '10013' AS role_code, 4530000000000000101 AS menu_id   -- 医生：门诊候诊
    UNION ALL SELECT '10014', 4500000000000000102                  -- 护士：病区护理
    UNION ALL SELECT '10014', 3590000000000000101                  -- 护士：患者监护
    UNION ALL SELECT '10014', 4530000000000000102                  -- 护士：急诊
    UNION ALL SELECT '10014', 3860000000000000101                  -- 护士：告警中心
    UNION ALL SELECT '10021', 4500000000000000102                  -- 护士长：病区护理
    UNION ALL SELECT '10021', 3590000000000000101                  -- 护士长：患者监护
    UNION ALL SELECT '10021', 4530000000000000101                  -- 护士长：门诊候诊
    UNION ALL SELECT '10021', 4530000000000000102                  -- 护士长：急诊
    UNION ALL SELECT '10021', 4530000000000000103                  -- 护士长：手术室公告
    UNION ALL SELECT '10021', 3860000000000000101                  -- 护士长：告警中心
    UNION ALL SELECT '10040', 4500000000000000102                  -- 科护士长：病区护理
    UNION ALL SELECT '10040', 3590000000000000101                  -- 科护士长：患者监护
    UNION ALL SELECT '10040', 3860000000000000101                  -- 科护士长：告警中心
    UNION ALL SELECT '10039', 4500000000000000102                  -- 护理部主任：病区护理
    UNION ALL SELECT '10039', 3590000000000000101                  -- 护理部主任：患者监护
    UNION ALL SELECT '10039', 3860000000000000101                  -- 护理部主任：告警中心
    UNION ALL SELECT '10042', 4530000000000000103                  -- 手术室护士：手术室公告
    UNION ALL SELECT '10042', 3680000000000000101                  -- 手术室护士：医用气体
    UNION ALL SELECT '10042', 3860000000000000101                  -- 手术室护士：告警中心
    UNION ALL SELECT '10019', 4530000000000000102                  -- 急诊医生：急诊
    UNION ALL SELECT '10020', 4530000000000000101                  -- 门诊分诊护士：门诊候诊
    UNION ALL SELECT '10020', 4530000000000000102                  -- 门诊分诊护士：急诊
    UNION ALL SELECT '10018', 4530000000000000101                  -- 前台导诊：门诊候诊
    UNION ALL SELECT '10016', 3540000000000000102                  -- 药剂师：取药叫号
    UNION ALL SELECT '10016', 3640000000000000101                  -- 药剂师：药房冷链
    UNION ALL SELECT '10016', 3860000000000000101                  -- 药剂师：告警中心
    UNION ALL SELECT '10047', 3640000000000000101                  -- 药库管理员：药房冷链
    UNION ALL SELECT '10047', 3860000000000000101                  -- 药库管理员：告警中心
    UNION ALL SELECT '10049', 3570000000000000101                  -- 设备管理员：设备监控
    UNION ALL SELECT '10049', 3680000000000000101                  -- 设备管理员：医用气体
    UNION ALL SELECT '10049', 3750000000000000101                  -- 设备管理员：资产定位
    UNION ALL SELECT '10049', 3860000000000000101                  -- 设备管理员：告警中心
) x
JOIN sys_role r ON r.role_code = x.role_code
JOIN sys_menu m ON m.id = x.menu_id;

-- 3) 目录行单独补一次（上面 join sys_menu 只覆盖屏，目录行不会命中）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time,
                           create_by_id, update_by_id)
SELECT 4560000000000020000 + ROW_NUMBER() OVER (ORDER BY d.role_code),
       r.id, 3770000000000000101, 'admin', NOW(), 'admin', NOW(), 1, 1
FROM (
    SELECT '10013' AS role_code UNION ALL SELECT '10014' UNION ALL SELECT '10021' UNION ALL
    SELECT '10040' UNION ALL SELECT '10039' UNION ALL SELECT '10042' UNION ALL
    SELECT '10019' UNION ALL SELECT '10020' UNION ALL SELECT '10018' UNION ALL
    SELECT '10016' UNION ALL SELECT '10047' UNION ALL SELECT '10049'
) d
JOIN sys_role r ON r.role_code = d.role_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_role_menu rm
    WHERE rm.role_id = r.id AND rm.menu_id = 3770000000000000101
);

-- 执行后清 Redis his:perm:*，或管理员点一次角色管理的「刷新全部缓存」。
