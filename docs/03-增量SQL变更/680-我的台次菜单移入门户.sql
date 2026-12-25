-- 680 我的台次统一移入门户
-- 五身份（主刀/助手/麻醉/巡回/洗手）共用的个人台次入口，从「手术管理」目录(29810)
-- 移到「门户」目录(100)，与统一待办、我的排班等个人入口并列。
-- 仅改 parent_id / sort_order：权限码 ipd:surgery:myList、sys_role_menu 授权、
-- 前端路由 path(/surgery-my-cases) 与 component(surgery/SurgeryMyCases) 全部不变。
-- role 2/8/27/31/32 均已持有门户目录 100，无需补授权。
-- 幂等：按主键更新，可重复执行。

UPDATE sys_menu
SET parent_id   = 100,
    sort_order  = 6,
    update_by   = 'sql680',
    update_time = NOW()
WHERE id = 8930000000000000120;
