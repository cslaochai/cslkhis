-- 687 传染病报卡闭环与公卫授权归口
-- 背景：医师端「传染病待报自查」点「去报卡」跳 /infectious-report，但该页没有菜单行，
--       前端守卫按「菜单树里有没有这个 path」判权 → 医生点一下就弹回工作台，闭环在开卡这步断掉。
--       同时审核/退报/直报借用了「医师改卡」的 emr:infectiousReport:edit，拿到改卡权限就能直报疾控。
-- 做法：① 门（急）诊管理下补一条可见菜单「传染病报告卡」给临床角色（permission 复用 list 码）；
--       ② 审核/退报/直报/催报独立成 emr:infectiousReport:audit（隐藏按钮码，只授系统管理员与公卫医师）；
--       ③ 医师补 add/edit，改卡由后端限定「只能改本人填的卡」。
-- 幂等：全部 NOT EXISTS 保护，可重放。

-- ① 页面菜单：/infectious-report 挂到门（急）诊管理
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                      permission, is_frame, is_cache, open_type, is_visible, status, create_by, update_by, del_flag)
SELECT 8920000000000000800, '传染病报告卡', 200, 12, 2, '/infectious-report',
       'infectious-report/InfectiousReportView', 'opd.infectiousReport', 'Notebook',
       'emr:infectiousReport:list', 0, 0, 1, 1, 1, 'sql687', 'sql687', 0
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 8920000000000000800);

-- ② 审核/退报/直报/催报：公卫科归口按钮码（隐藏，不进侧栏）
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, menu_key,
                      permission, is_frame, is_cache, open_type, is_visible, status, create_by, update_by, del_flag)
SELECT 8920000000000000801, '传染病报告卡-审核/直报', 613, 3, 3, 'emr.infectiousReport:audit',
       'emr:infectiousReport:audit', 0, 1, 1, 0, 1, 'sql687', 'sql687', 0
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 8920000000000000801);

-- ③ 授权（role_id 取 sys_role.id：1 系统管理员 / 2 医师 / 8 急诊医师 / 22 公卫医师 / 27 科主任 / 49 重症医师）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT t.rid, t.role_id, t.menu_id, 'sql687', 'sql687'
FROM (
    -- 页面菜单：临床开卡方 + 公卫台账方
              SELECT 9223122300000009301 AS rid, 1  AS role_id, 8920000000000000800 AS menu_id
    UNION ALL SELECT 9223122300000009302, 2,  8920000000000000800
    UNION ALL SELECT 9223122300000009303, 8,  8920000000000000800
    UNION ALL SELECT 9223122300000009304, 22, 8920000000000000800
    UNION ALL SELECT 9223122300000009305, 27, 8920000000000000800
    UNION ALL SELECT 9223122300000009306, 49, 8920000000000000800
    -- 审核/直报码：只给系统管理员与公卫医师
    UNION ALL SELECT 9223122300000009311, 1,  8920000000000000801
    UNION ALL SELECT 9223122300000009312, 22, 8920000000000000801
    -- 填卡（2100）：医师/急诊医师/科主任/重症医师补授
    UNION ALL SELECT 9223122300000009321, 2,  2100
    UNION ALL SELECT 9223122300000009322, 8,  2100
    UNION ALL SELECT 9223122300000009323, 27, 2100
    UNION ALL SELECT 9223122300000009324, 49, 2100
    -- 改卡（2101）：同上，服务端限定只能改本人填的卡
    UNION ALL SELECT 9223122300000009331, 2,  2101
    UNION ALL SELECT 9223122300000009332, 8,  2101
    UNION ALL SELECT 9223122300000009333, 27, 2101
    UNION ALL SELECT 9223122300000009334, 49, 2101
) t
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = t.role_id AND x.menu_id = t.menu_id);
