-- 459 大屏目录改名并前移到门户之后
-- 说明：大屏是一级目录（id 3770000000000000101），其下 11 块屏不动；只改目录名与排序。
--       门户 sort_order=1，本目录置 2，侧栏顺序即「门户 → 监控大屏 → 门（急）诊管理 …」。

UPDATE sys_menu SET menu_name = '监控大屏', sort_order = 2, update_time = NOW(), update_by = 'admin', update_by_id = 1
WHERE id = 3770000000000000101;

-- 执行后清 Redis his:perm:*。
