-- 457 菜单按业务链重组（合并目录，不删任何菜单与页面）
-- 原则：所有页面 menu 行原样保留，只调整 parent_id / sort_order / is_visible；
--       被合并掉的目录行保留在库里（is_visible=0），不再出现在侧栏。

-- 1) 页面挂到新目录（顺序即侧栏顺序）
UPDATE sys_menu m
JOIN (
    SELECT '101' AS id, '100' AS pid, 1 AS sort_order
    UNION ALL SELECT '102' AS id, '100' AS pid, 2 AS sort_order
    UNION ALL SELECT '29654' AS id, '100' AS pid, 3 AS sort_order
    UNION ALL SELECT '201' AS id, '200' AS pid, 1 AS sort_order
    UNION ALL SELECT '202' AS id, '200' AS pid, 2 AS sort_order
    UNION ALL SELECT '203' AS id, '200' AS pid, 3 AS sort_order
    UNION ALL SELECT '204' AS id, '200' AS pid, 4 AS sort_order
    UNION ALL SELECT '205' AS id, '200' AS pid, 5 AS sort_order
    UNION ALL SELECT '29606' AS id, '200' AS pid, 6 AS sort_order
    UNION ALL SELECT '206' AS id, '200' AS pid, 7 AS sort_order
    UNION ALL SELECT '2180' AS id, '200' AS pid, 8 AS sort_order
    UNION ALL SELECT '208' AS id, '200' AS pid, 9 AS sort_order
    UNION ALL SELECT '207' AS id, '200' AS pid, 10 AS sort_order
    UNION ALL SELECT '2950' AS id, '200' AS pid, 11 AS sort_order
    UNION ALL SELECT '29607' AS id, '200' AS pid, 12 AS sort_order
    UNION ALL SELECT '301' AS id, '300' AS pid, 1 AS sort_order
    UNION ALL SELECT '302' AS id, '300' AS pid, 2 AS sort_order
    UNION ALL SELECT '303' AS id, '300' AS pid, 3 AS sort_order
    UNION ALL SELECT '304' AS id, '300' AS pid, 4 AS sort_order
    UNION ALL SELECT '317' AS id, '300' AS pid, 5 AS sort_order
    UNION ALL SELECT '314' AS id, '300' AS pid, 6 AS sort_order
    UNION ALL SELECT '2387' AS id, '300' AS pid, 7 AS sort_order
    UNION ALL SELECT '307' AS id, '300' AS pid, 8 AS sort_order
    UNION ALL SELECT '308' AS id, '300' AS pid, 9 AS sort_order
    UNION ALL SELECT '320' AS id, '300' AS pid, 10 AS sort_order
    UNION ALL SELECT '319' AS id, '300' AS pid, 11 AS sort_order
    UNION ALL SELECT '310' AS id, '300' AS pid, 12 AS sort_order
    UNION ALL SELECT '318' AS id, '300' AS pid, 13 AS sort_order
    UNION ALL SELECT '424' AS id, '300' AS pid, 14 AS sort_order
    UNION ALL SELECT '425' AS id, '300' AS pid, 15 AS sort_order
    UNION ALL SELECT '426' AS id, '300' AS pid, 16 AS sort_order
    UNION ALL SELECT '427' AS id, '300' AS pid, 17 AS sort_order
    UNION ALL SELECT '428' AS id, '300' AS pid, 18 AS sort_order
    UNION ALL SELECT '306' AS id, '29810' AS pid, 1 AS sort_order
    UNION ALL SELECT '2924' AS id, '29810' AS pid, 2 AS sort_order
    UNION ALL SELECT '309' AS id, '29810' AS pid, 3 AS sort_order
    UNION ALL SELECT '316' AS id, '29810' AS pid, 4 AS sort_order
    UNION ALL SELECT '2928' AS id, '29810' AS pid, 5 AS sort_order
    UNION ALL SELECT '8920614350000000001' AS id, '330' AS pid, 1 AS sort_order
    UNION ALL SELECT '332' AS id, '330' AS pid, 2 AS sort_order
    UNION ALL SELECT '334' AS id, '330' AS pid, 3 AS sort_order
    UNION ALL SELECT '333' AS id, '330' AS pid, 4 AS sort_order
    UNION ALL SELECT '2938' AS id, '2945' AS pid, 1 AS sort_order
    UNION ALL SELECT '804' AS id, '2945' AS pid, 2 AS sort_order
    UNION ALL SELECT '331' AS id, '2945' AS pid, 3 AS sort_order
    UNION ALL SELECT '29611' AS id, '2945' AS pid, 4 AS sort_order
    UNION ALL SELECT '29605' AS id, '2945' AS pid, 5 AS sort_order
    UNION ALL SELECT '2935' AS id, '2945' AS pid, 6 AS sort_order
    UNION ALL SELECT '806' AS id, '2945' AS pid, 7 AS sort_order
    UNION ALL SELECT '29616' AS id, '2945' AS pid, 8 AS sort_order
    UNION ALL SELECT '29627' AS id, '2945' AS pid, 9 AS sort_order
    UNION ALL SELECT '29604' AS id, '2945' AS pid, 10 AS sort_order
    UNION ALL SELECT '2937' AS id, '2945' AS pid, 11 AS sort_order
    UNION ALL SELECT '2936' AS id, '2945' AS pid, 12 AS sort_order
    UNION ALL SELECT '2983' AS id, '2945' AS pid, 13 AS sort_order
    UNION ALL SELECT '2939' AS id, '2945' AS pid, 14 AS sort_order
    UNION ALL SELECT '29609' AS id, '2945' AS pid, 15 AS sort_order
    UNION ALL SELECT '501' AS id, '500' AS pid, 1 AS sort_order
    UNION ALL SELECT '512' AS id, '500' AS pid, 2 AS sort_order
    UNION ALL SELECT '514' AS id, '500' AS pid, 3 AS sort_order
    UNION ALL SELECT '510' AS id, '500' AS pid, 4 AS sort_order
    UNION ALL SELECT '502' AS id, '500' AS pid, 5 AS sort_order
    UNION ALL SELECT '3540000000000000101' AS id, '500' AS pid, 6 AS sort_order
    UNION ALL SELECT '508' AS id, '500' AS pid, 7 AS sort_order
    UNION ALL SELECT '511' AS id, '500' AS pid, 8 AS sort_order
    UNION ALL SELECT '504' AS id, '500' AS pid, 9 AS sort_order
    UNION ALL SELECT '509' AS id, '500' AS pid, 10 AS sort_order
    UNION ALL SELECT '503' AS id, '500' AS pid, 11 AS sort_order
    UNION ALL SELECT '515' AS id, '500' AS pid, 12 AS sort_order
    UNION ALL SELECT '519' AS id, '500' AS pid, 13 AS sort_order
    UNION ALL SELECT '516' AS id, '500' AS pid, 14 AS sort_order
    UNION ALL SELECT '517' AS id, '500' AS pid, 15 AS sort_order
    UNION ALL SELECT '2922' AS id, '500' AS pid, 16 AS sort_order
    UNION ALL SELECT '518' AS id, '500' AS pid, 17 AS sort_order
    UNION ALL SELECT '1107' AS id, '500' AS pid, 18 AS sort_order
    UNION ALL SELECT '401' AS id, '400' AS pid, 1 AS sort_order
    UNION ALL SELECT '402' AS id, '400' AS pid, 2 AS sort_order
    UNION ALL SELECT '412' AS id, '400' AS pid, 3 AS sort_order
    UNION ALL SELECT '407' AS id, '400' AS pid, 4 AS sort_order
    UNION ALL SELECT '406' AS id, '400' AS pid, 5 AS sort_order
    UNION ALL SELECT '413' AS id, '400' AS pid, 6 AS sort_order
    UNION ALL SELECT '315' AS id, '400' AS pid, 7 AS sort_order
    UNION ALL SELECT '2929' AS id, '400' AS pid, 8 AS sort_order
    UNION ALL SELECT '903' AS id, '400' AS pid, 9 AS sort_order
    UNION ALL SELECT '2932' AS id, '400' AS pid, 10 AS sort_order
    UNION ALL SELECT '904' AS id, '400' AS pid, 11 AS sort_order
    UNION ALL SELECT '404' AS id, '400' AS pid, 12 AS sort_order
    UNION ALL SELECT '405' AS id, '400' AS pid, 13 AS sort_order
    UNION ALL SELECT '1001' AS id, '4101' AS pid, 1 AS sort_order
    UNION ALL SELECT '305' AS id, '4101' AS pid, 2 AS sort_order
    UNION ALL SELECT '2360' AS id, '4101' AS pid, 3 AS sort_order
    UNION ALL SELECT '1005' AS id, '4101' AS pid, 4 AS sort_order
    UNION ALL SELECT '2363' AS id, '4101' AS pid, 5 AS sort_order
    UNION ALL SELECT '2365' AS id, '4101' AS pid, 6 AS sort_order
    UNION ALL SELECT '2350' AS id, '4101' AS pid, 7 AS sort_order
    UNION ALL SELECT '313' AS id, '4101' AS pid, 8 AS sort_order
    UNION ALL SELECT '1004' AS id, '4101' AS pid, 9 AS sort_order
    UNION ALL SELECT '1008' AS id, '4101' AS pid, 10 AS sort_order
    UNION ALL SELECT '2320' AS id, '4101' AS pid, 11 AS sort_order
    UNION ALL SELECT '2367' AS id, '4101' AS pid, 12 AS sort_order
    UNION ALL SELECT '1007' AS id, '4101' AS pid, 13 AS sort_order
    UNION ALL SELECT '2340' AS id, '4101' AS pid, 14 AS sort_order
    UNION ALL SELECT '908' AS id, '4101' AS pid, 15 AS sort_order
    UNION ALL SELECT '1003' AS id, '4106' AS pid, 1 AS sort_order
    UNION ALL SELECT '1011' AS id, '4106' AS pid, 2 AS sort_order
    UNION ALL SELECT '1012' AS id, '4106' AS pid, 3 AS sort_order
    UNION ALL SELECT '1010' AS id, '4106' AS pid, 4 AS sort_order
    UNION ALL SELECT '907' AS id, '4106' AS pid, 5 AS sort_order
    UNION ALL SELECT '910' AS id, '4106' AS pid, 6 AS sort_order
    UNION ALL SELECT '909' AS id, '4106' AS pid, 7 AS sort_order
    UNION ALL SELECT '1006' AS id, '4106' AS pid, 8 AS sort_order
    UNION ALL SELECT '1009' AS id, '4106' AS pid, 9 AS sort_order
    UNION ALL SELECT '2923' AS id, '4106' AS pid, 10 AS sort_order
    UNION ALL SELECT '607' AS id, '29700' AS pid, 1 AS sort_order
    UNION ALL SELECT '604' AS id, '29700' AS pid, 2 AS sort_order
    UNION ALL SELECT '602' AS id, '29700' AS pid, 3 AS sort_order
    UNION ALL SELECT '608' AS id, '29700' AS pid, 4 AS sort_order
    UNION ALL SELECT '610' AS id, '29700' AS pid, 5 AS sort_order
    UNION ALL SELECT '609' AS id, '29700' AS pid, 6 AS sort_order
    UNION ALL SELECT '2159' AS id, '29700' AS pid, 7 AS sort_order
    UNION ALL SELECT '29626' AS id, '29700' AS pid, 8 AS sort_order
    UNION ALL SELECT '614' AS id, '29700' AS pid, 9 AS sort_order
    UNION ALL SELECT '613' AS id, '29700' AS pid, 10 AS sort_order
    UNION ALL SELECT '703' AS id, '700' AS pid, 1 AS sort_order
    UNION ALL SELECT '701' AS id, '700' AS pid, 2 AS sort_order
    UNION ALL SELECT '702' AS id, '700' AS pid, 3 AS sort_order
    UNION ALL SELECT '704' AS id, '700' AS pid, 4 AS sort_order
    UNION ALL SELECT '705' AS id, '700' AS pid, 5 AS sort_order
    UNION ALL SELECT '311' AS id, '700' AS pid, 6 AS sort_order
    UNION ALL SELECT '312' AS id, '700' AS pid, 7 AS sort_order
    UNION ALL SELECT '616' AS id, '700' AS pid, 8 AS sort_order
    UNION ALL SELECT '1130' AS id, '700' AS pid, 9 AS sort_order
    UNION ALL SELECT '1133' AS id, '700' AS pid, 10 AS sort_order
    UNION ALL SELECT '1136' AS id, '700' AS pid, 11 AS sort_order
    UNION ALL SELECT '2930' AS id, '700' AS pid, 12 AS sort_order
    UNION ALL SELECT '905' AS id, '700' AS pid, 13 AS sort_order
    UNION ALL SELECT '803' AS id, '800' AS pid, 1 AS sort_order
    UNION ALL SELECT '805' AS id, '800' AS pid, 2 AS sort_order
    UNION ALL SELECT '801' AS id, '800' AS pid, 3 AS sort_order
    UNION ALL SELECT '802' AS id, '800' AS pid, 4 AS sort_order
    UNION ALL SELECT '2920' AS id, '800' AS pid, 5 AS sort_order
    UNION ALL SELECT '29621' AS id, '800' AS pid, 6 AS sort_order
    UNION ALL SELECT '29620' AS id, '800' AS pid, 7 AS sort_order
    UNION ALL SELECT '901' AS id, '800' AS pid, 8 AS sort_order
    UNION ALL SELECT '2921' AS id, '800' AS pid, 9 AS sort_order
    UNION ALL SELECT '505' AS id, '800' AS pid, 10 AS sort_order
    UNION ALL SELECT '506' AS id, '800' AS pid, 11 AS sort_order
    UNION ALL SELECT '513' AS id, '800' AS pid, 12 AS sort_order
    UNION ALL SELECT '507' AS id, '800' AS pid, 13 AS sort_order
    UNION ALL SELECT '902' AS id, '800' AS pid, 14 AS sort_order
    UNION ALL SELECT '3800000000000000101' AS id, '800' AS pid, 15 AS sort_order
    UNION ALL SELECT '4320000000000000101' AS id, '800' AS pid, 16 AS sort_order
    UNION ALL SELECT '4210000000000000101' AS id, '800' AS pid, 17 AS sort_order
    UNION ALL SELECT '906' AS id, '1200' AS pid, 1 AS sort_order
    UNION ALL SELECT '1201' AS id, '1200' AS pid, 2 AS sort_order
    UNION ALL SELECT '2940' AS id, '1200' AS pid, 3 AS sort_order
    UNION ALL SELECT '2941' AS id, '1200' AS pid, 4 AS sort_order
    UNION ALL SELECT '2944' AS id, '1200' AS pid, 5 AS sort_order
) x ON x.id = m.id
SET m.parent_id = x.pid, m.sort_order = x.sort_order, m.update_time = NOW(), m.update_by = 'admin', m.update_by_id = 1;

-- 3) 目录本身：命名与排序
UPDATE sys_menu SET menu_name = '门户', sort_order = 1, parent_id = 0, update_time = NOW(), update_by = 'admin', update_by_id = 1 WHERE id = 100;
UPDATE sys_menu SET menu_name = '门（急）诊管理', sort_order = 3, parent_id = 0, update_time = NOW(), update_by = 'admin', update_by_id = 1 WHERE id = 200;
UPDATE sys_menu SET menu_name = '住院管理', sort_order = 4, parent_id = 0, update_time = NOW(), update_by = 'admin', update_by_id = 1 WHERE id = 300;
UPDATE sys_menu SET menu_name = '手术麻醉', sort_order = 5, parent_id = 0, update_time = NOW(), update_by = 'admin', update_by_id = 1 WHERE id = 29810;
UPDATE sys_menu SET menu_name = '护理管理', sort_order = 6, parent_id = 0, update_time = NOW(), update_by = 'admin', update_by_id = 1 WHERE id = 330;
UPDATE sys_menu SET menu_name = '排班值守中心', sort_order = 7, parent_id = 0, update_time = NOW(), update_by = 'admin', update_by_id = 1 WHERE id = 2945;
UPDATE sys_menu SET menu_name = '药品与药事', sort_order = 8, parent_id = 0, update_time = NOW(), update_by = 'admin', update_by_id = 1 WHERE id = 500;
UPDATE sys_menu SET menu_name = '医技医辅', sort_order = 9, parent_id = 0, update_time = NOW(), update_by = 'admin', update_by_id = 1 WHERE id = 400;
UPDATE sys_menu SET menu_name = '收费与结算', sort_order = 10, parent_id = 0, update_time = NOW(), update_by = 'admin', update_by_id = 1 WHERE id = 4101;
UPDATE sys_menu SET menu_name = '医保管理', sort_order = 11, parent_id = 0, update_time = NOW(), update_by = 'admin', update_by_id = 1 WHERE id = 4106;
UPDATE sys_menu SET menu_name = '医疗质量与病案', sort_order = 12, parent_id = 0, update_time = NOW(), update_by = 'admin', update_by_id = 1 WHERE id = 29700;
UPDATE sys_menu SET menu_name = '患者中心', sort_order = 13, parent_id = 0, update_time = NOW(), update_by = 'admin', update_by_id = 1 WHERE id = 700;
UPDATE sys_menu SET menu_name = '组织与资源', sort_order = 14, parent_id = 0, update_time = NOW(), update_by = 'admin', update_by_id = 1 WHERE id = 800;
UPDATE sys_menu SET menu_name = '报表统计', sort_order = 15, parent_id = 0, update_time = NOW(), update_by = 'admin', update_by_id = 1 WHERE id = 1200;

-- 4) 被合并的旧目录：隐藏，不删除
UPDATE sys_menu SET is_visible = 0, update_time = NOW(), update_by = 'admin', update_by_id = 1 WHERE id IN (8920614320000000001, 29800, 29801, 29802, 29803, 29804, 29805, 29811, 29812, 29813, 4102, 4103, 4104, 4105, 1000, 900, 1300, 1400, 29701);

-- 5) 授权补齐：角色能看到某页，就必须能看到它所在的目录
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4570000000000010000 + ROW_NUMBER() OVER (ORDER BY d.role_id, d.pid), d.role_id, d.pid,
       'admin', NOW(), 'admin', NOW(), 1, 1
FROM (
    SELECT DISTINCT rm.role_id, x.pid
    FROM (
        SELECT '101' AS page_id, '100' AS pid
        UNION ALL SELECT '102' AS page_id, '100' AS pid
        UNION ALL SELECT '29654' AS page_id, '100' AS pid
        UNION ALL SELECT '201' AS page_id, '200' AS pid
        UNION ALL SELECT '202' AS page_id, '200' AS pid
        UNION ALL SELECT '203' AS page_id, '200' AS pid
        UNION ALL SELECT '204' AS page_id, '200' AS pid
        UNION ALL SELECT '205' AS page_id, '200' AS pid
        UNION ALL SELECT '29606' AS page_id, '200' AS pid
        UNION ALL SELECT '206' AS page_id, '200' AS pid
        UNION ALL SELECT '2180' AS page_id, '200' AS pid
        UNION ALL SELECT '208' AS page_id, '200' AS pid
        UNION ALL SELECT '207' AS page_id, '200' AS pid
        UNION ALL SELECT '2950' AS page_id, '200' AS pid
        UNION ALL SELECT '29607' AS page_id, '200' AS pid
        UNION ALL SELECT '301' AS page_id, '300' AS pid
        UNION ALL SELECT '302' AS page_id, '300' AS pid
        UNION ALL SELECT '303' AS page_id, '300' AS pid
        UNION ALL SELECT '304' AS page_id, '300' AS pid
        UNION ALL SELECT '317' AS page_id, '300' AS pid
        UNION ALL SELECT '314' AS page_id, '300' AS pid
        UNION ALL SELECT '2387' AS page_id, '300' AS pid
        UNION ALL SELECT '307' AS page_id, '300' AS pid
        UNION ALL SELECT '308' AS page_id, '300' AS pid
        UNION ALL SELECT '320' AS page_id, '300' AS pid
        UNION ALL SELECT '319' AS page_id, '300' AS pid
        UNION ALL SELECT '310' AS page_id, '300' AS pid
        UNION ALL SELECT '318' AS page_id, '300' AS pid
        UNION ALL SELECT '424' AS page_id, '300' AS pid
        UNION ALL SELECT '425' AS page_id, '300' AS pid
        UNION ALL SELECT '426' AS page_id, '300' AS pid
        UNION ALL SELECT '427' AS page_id, '300' AS pid
        UNION ALL SELECT '428' AS page_id, '300' AS pid
        UNION ALL SELECT '306' AS page_id, '29810' AS pid
        UNION ALL SELECT '2924' AS page_id, '29810' AS pid
        UNION ALL SELECT '309' AS page_id, '29810' AS pid
        UNION ALL SELECT '316' AS page_id, '29810' AS pid
        UNION ALL SELECT '2928' AS page_id, '29810' AS pid
        UNION ALL SELECT '8920614350000000001' AS page_id, '330' AS pid
        UNION ALL SELECT '332' AS page_id, '330' AS pid
        UNION ALL SELECT '334' AS page_id, '330' AS pid
        UNION ALL SELECT '333' AS page_id, '330' AS pid
        UNION ALL SELECT '2938' AS page_id, '2945' AS pid
        UNION ALL SELECT '804' AS page_id, '2945' AS pid
        UNION ALL SELECT '331' AS page_id, '2945' AS pid
        UNION ALL SELECT '29611' AS page_id, '2945' AS pid
        UNION ALL SELECT '29605' AS page_id, '2945' AS pid
        UNION ALL SELECT '2935' AS page_id, '2945' AS pid
        UNION ALL SELECT '806' AS page_id, '2945' AS pid
        UNION ALL SELECT '29616' AS page_id, '2945' AS pid
        UNION ALL SELECT '29627' AS page_id, '2945' AS pid
        UNION ALL SELECT '29604' AS page_id, '2945' AS pid
        UNION ALL SELECT '2937' AS page_id, '2945' AS pid
        UNION ALL SELECT '2936' AS page_id, '2945' AS pid
        UNION ALL SELECT '2983' AS page_id, '2945' AS pid
        UNION ALL SELECT '2939' AS page_id, '2945' AS pid
        UNION ALL SELECT '29609' AS page_id, '2945' AS pid
        UNION ALL SELECT '501' AS page_id, '500' AS pid
        UNION ALL SELECT '512' AS page_id, '500' AS pid
        UNION ALL SELECT '514' AS page_id, '500' AS pid
        UNION ALL SELECT '510' AS page_id, '500' AS pid
        UNION ALL SELECT '502' AS page_id, '500' AS pid
        UNION ALL SELECT '3540000000000000101' AS page_id, '500' AS pid
        UNION ALL SELECT '508' AS page_id, '500' AS pid
        UNION ALL SELECT '511' AS page_id, '500' AS pid
        UNION ALL SELECT '504' AS page_id, '500' AS pid
        UNION ALL SELECT '509' AS page_id, '500' AS pid
        UNION ALL SELECT '503' AS page_id, '500' AS pid
        UNION ALL SELECT '515' AS page_id, '500' AS pid
        UNION ALL SELECT '519' AS page_id, '500' AS pid
        UNION ALL SELECT '516' AS page_id, '500' AS pid
        UNION ALL SELECT '517' AS page_id, '500' AS pid
        UNION ALL SELECT '2922' AS page_id, '500' AS pid
        UNION ALL SELECT '518' AS page_id, '500' AS pid
        UNION ALL SELECT '1107' AS page_id, '500' AS pid
        UNION ALL SELECT '401' AS page_id, '400' AS pid
        UNION ALL SELECT '402' AS page_id, '400' AS pid
        UNION ALL SELECT '412' AS page_id, '400' AS pid
        UNION ALL SELECT '407' AS page_id, '400' AS pid
        UNION ALL SELECT '406' AS page_id, '400' AS pid
        UNION ALL SELECT '413' AS page_id, '400' AS pid
        UNION ALL SELECT '315' AS page_id, '400' AS pid
        UNION ALL SELECT '2929' AS page_id, '400' AS pid
        UNION ALL SELECT '903' AS page_id, '400' AS pid
        UNION ALL SELECT '2932' AS page_id, '400' AS pid
        UNION ALL SELECT '904' AS page_id, '400' AS pid
        UNION ALL SELECT '404' AS page_id, '400' AS pid
        UNION ALL SELECT '405' AS page_id, '400' AS pid
        UNION ALL SELECT '1001' AS page_id, '4101' AS pid
        UNION ALL SELECT '305' AS page_id, '4101' AS pid
        UNION ALL SELECT '2360' AS page_id, '4101' AS pid
        UNION ALL SELECT '1005' AS page_id, '4101' AS pid
        UNION ALL SELECT '2363' AS page_id, '4101' AS pid
        UNION ALL SELECT '2365' AS page_id, '4101' AS pid
        UNION ALL SELECT '2350' AS page_id, '4101' AS pid
        UNION ALL SELECT '313' AS page_id, '4101' AS pid
        UNION ALL SELECT '1004' AS page_id, '4101' AS pid
        UNION ALL SELECT '1008' AS page_id, '4101' AS pid
        UNION ALL SELECT '2320' AS page_id, '4101' AS pid
        UNION ALL SELECT '2367' AS page_id, '4101' AS pid
        UNION ALL SELECT '1007' AS page_id, '4101' AS pid
        UNION ALL SELECT '2340' AS page_id, '4101' AS pid
        UNION ALL SELECT '908' AS page_id, '4101' AS pid
        UNION ALL SELECT '1003' AS page_id, '4106' AS pid
        UNION ALL SELECT '1011' AS page_id, '4106' AS pid
        UNION ALL SELECT '1012' AS page_id, '4106' AS pid
        UNION ALL SELECT '1010' AS page_id, '4106' AS pid
        UNION ALL SELECT '907' AS page_id, '4106' AS pid
        UNION ALL SELECT '910' AS page_id, '4106' AS pid
        UNION ALL SELECT '909' AS page_id, '4106' AS pid
        UNION ALL SELECT '1006' AS page_id, '4106' AS pid
        UNION ALL SELECT '1009' AS page_id, '4106' AS pid
        UNION ALL SELECT '2923' AS page_id, '4106' AS pid
        UNION ALL SELECT '607' AS page_id, '29700' AS pid
        UNION ALL SELECT '604' AS page_id, '29700' AS pid
        UNION ALL SELECT '602' AS page_id, '29700' AS pid
        UNION ALL SELECT '608' AS page_id, '29700' AS pid
        UNION ALL SELECT '610' AS page_id, '29700' AS pid
        UNION ALL SELECT '609' AS page_id, '29700' AS pid
        UNION ALL SELECT '2159' AS page_id, '29700' AS pid
        UNION ALL SELECT '29626' AS page_id, '29700' AS pid
        UNION ALL SELECT '614' AS page_id, '29700' AS pid
        UNION ALL SELECT '613' AS page_id, '29700' AS pid
        UNION ALL SELECT '703' AS page_id, '700' AS pid
        UNION ALL SELECT '701' AS page_id, '700' AS pid
        UNION ALL SELECT '702' AS page_id, '700' AS pid
        UNION ALL SELECT '704' AS page_id, '700' AS pid
        UNION ALL SELECT '705' AS page_id, '700' AS pid
        UNION ALL SELECT '311' AS page_id, '700' AS pid
        UNION ALL SELECT '312' AS page_id, '700' AS pid
        UNION ALL SELECT '616' AS page_id, '700' AS pid
        UNION ALL SELECT '1130' AS page_id, '700' AS pid
        UNION ALL SELECT '1133' AS page_id, '700' AS pid
        UNION ALL SELECT '1136' AS page_id, '700' AS pid
        UNION ALL SELECT '2930' AS page_id, '700' AS pid
        UNION ALL SELECT '905' AS page_id, '700' AS pid
        UNION ALL SELECT '803' AS page_id, '800' AS pid
        UNION ALL SELECT '805' AS page_id, '800' AS pid
        UNION ALL SELECT '801' AS page_id, '800' AS pid
        UNION ALL SELECT '802' AS page_id, '800' AS pid
        UNION ALL SELECT '2920' AS page_id, '800' AS pid
        UNION ALL SELECT '29621' AS page_id, '800' AS pid
        UNION ALL SELECT '29620' AS page_id, '800' AS pid
        UNION ALL SELECT '901' AS page_id, '800' AS pid
        UNION ALL SELECT '2921' AS page_id, '800' AS pid
        UNION ALL SELECT '505' AS page_id, '800' AS pid
        UNION ALL SELECT '506' AS page_id, '800' AS pid
        UNION ALL SELECT '513' AS page_id, '800' AS pid
        UNION ALL SELECT '507' AS page_id, '800' AS pid
        UNION ALL SELECT '902' AS page_id, '800' AS pid
        UNION ALL SELECT '3800000000000000101' AS page_id, '800' AS pid
        UNION ALL SELECT '4320000000000000101' AS page_id, '800' AS pid
        UNION ALL SELECT '4210000000000000101' AS page_id, '800' AS pid
        UNION ALL SELECT '906' AS page_id, '1200' AS pid
        UNION ALL SELECT '1201' AS page_id, '1200' AS pid
        UNION ALL SELECT '2940' AS page_id, '1200' AS pid
        UNION ALL SELECT '2941' AS page_id, '1200' AS pid
        UNION ALL SELECT '2944' AS page_id, '1200' AS pid
    ) x
    JOIN (SELECT DISTINCT role_id, menu_id FROM sys_role_menu) rm ON rm.menu_id = x.page_id
    WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu g WHERE g.role_id = rm.role_id AND g.menu_id = x.pid)
) d

-- 执行后清 Redis his:perm:*（或角色管理点一次「刷新全部缓存」）。
