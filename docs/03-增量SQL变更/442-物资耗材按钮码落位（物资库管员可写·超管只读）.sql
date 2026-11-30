-- ============================================================
-- 442-物资耗材按钮码落位（物资库管员可写 · 超管维持只读）
-- 日期：2026-11-29
-- 背景：
--   ① 338 把 role 10012（系统管理员/超管）业务域收成「可见只读」，这是既定口径，本次不动；
--   ② 但 341 新建的 role 38（10048 物资库管员）只授了页面 901/2921，没授按钮 2123/2124，
--      导致「建批入库/科室领用/补货/出库」对全院所有角色都是死的（库管员也点不了）；
--   ③ 本次只给 38 补 2123（asset:supplies:add）+ 2124（asset:supplies:edit），
--      超管 10012 一个码都不补，保持只读。
-- 配套代码：SuppliesController 去掉类级 @PreAuthorize，读接口统一挂 asset:supplies:list，
--           写接口按 add/edit 落位；领用台账分页由 edit 改回 list（否则只有页面码的角色拉不到台账数据）。
-- 前置核对（已回查 dev 库）：
--   sys_menu 2123 permission=asset:supplies:add，2124 permission=asset:supplies:edit，状态正常；
--   两行当前 sys_role_menu 授权数 = 0。
-- 避坑：sys_role_menu 唯一键 uk_role_menu(role_id, menu_id)，用 NOT EXISTS 判重，幂等可重跑。
-- 落地后：清 his:perm:role:10048（TTL 10 分钟兜底），库管员重新登录/刷新页面拉 /auth/info。
-- 回滚：见同目录 442-回滚.sql。
-- ============================================================

SET @rm_id := (SELECT IFNULL(MAX(id), 0) FROM sys_role_menu);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT (@rm_id := @rm_id + 1), 38, b.menu_id, 'sql442', NOW(), 'sql442', NOW(), 0, 0
FROM (SELECT 2123 AS menu_id UNION ALL SELECT 2124) b
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 38 AND x.menu_id = b.menu_id)
  AND EXISTS (SELECT 1 FROM sys_role r WHERE r.id = 38 AND r.role_code = '10048' AND r.del_flag = 0)
  AND EXISTS (SELECT 1 FROM sys_menu m WHERE m.id = b.menu_id AND m.del_flag = 0);

-- 回查（可单独执行）
-- SELECT rm.menu_id, m.menu_name, m.permission FROM sys_role_menu rm
-- JOIN sys_menu m ON m.id = rm.menu_id WHERE rm.role_id = 38 AND rm.menu_id IN (2123, 2124);

