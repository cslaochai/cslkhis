-- ============================================================
-- 445-检查检验报告审核权限码（双签拆权）
-- 日期：2026-11-30
-- 背景：
--   检查工作站(401)、检验工作站(402) 原先只有一个 edit 码同时罩住「接收标本 / 录入结果 /
--   审核报告」——能写的人必然能审，同一账号可以一路做到「自己写、自己审」，双签制度形同虚设。
--   超声/内镜/放射/心电早已拆成 write / audit / publish 独立码（sql390、2373-2376、2395-2399），
--   通用检查与检验是最后两块没拆的，本次补齐 audit 码，只补审核这一环：
--     medtech:inspectionWorkstation:audit   检查报告-审核
--     medtech:laboratoryWorkstation:audit   检验报告-审核
--   录入仍走原 edit 码（写入环节的拆分涉及全站按钮，另行处理）。
-- 配套代码：
--   BizInspectionController#auditInspection / BizLaboratoryController#auditLaboratory
--   已挂 @PreAuthorize(hasAuthority(...audit))；
--   前端 InspectionView / LaboratoryView 的「审核」按钮与审核弹框确认键改挂 audit 码。
--   后端另有双签闸：审核人（登录态）不得等于报告医师（员工ID 比），本码只解决「谁能审」。
-- 铺底口径（AGENTS.md §8.1）：
--   凡被授页面的角色自动获该页全部按钮码 —— 初始授权按「当前持有 401 / 402 的角色」回填，
--   接线当下行为中性（原 edit 持有者不受影响），之后在「角色管理→菜单权限」里按岗位收口：
--   建议 检查技师(12) 保留录入、审核给医技人员(6)/放射诊断医师(20)；检验技师(11) 同理。
-- 前置核对（已回查 dev 库 2026-11-30）：
--   sys_menu 无 medtech:inspectionWorkstation:audit / medtech:laboratoryWorkstation:audit；
--   id 段 4450000000000000101-102、sys_role_menu 201-207 均未被占用；
--   401 持有角色 1/6/12/20，402 持有角色 1/6/11。
-- 避坑：sys_role_menu 唯一键 uk_role_menu(role_id, menu_id)，sys_menu 用 id + permission 双判重，
--       幂等可重跑（多会话共用 dev 库，撞别人占的 id 是静默跳过 0 行）。
-- 落地后：清 his:perm:role:*（TTL 10 分钟兜底），相关角色重新登录/刷新页面拉 /auth/info。
-- 回滚：见同目录 445-回滚.sql。
-- ============================================================

SET NAMES utf8mb4;

-- 1) 两个审核按钮码
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                      permission, is_frame, is_cache, is_visible, status, create_by, create_time,
                      update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 4450000000000000101, '检查报告-审核', 401, 3, 3, NULL, NULL,
       'medtech.inspectionWorkstation.audit', NULL,
       'medtech:inspectionWorkstation:audit', 0, 0, 1, 1, 'sql445', NOW(), 'sql445', NOW(), 0,
       '报告审核（双签：审核人不得为报告医师本人）', 0, 0
FROM (SELECT 1) t
WHERE NOT EXISTS (SELECT 1 FROM sys_menu x
                   WHERE x.id = 4450000000000000101
                      OR x.permission = 'medtech:inspectionWorkstation:audit');

INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                      permission, is_frame, is_cache, is_visible, status, create_by, create_time,
                      update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 4450000000000000102, '检验报告-审核', 402, 3, 3, NULL, NULL,
       'medtech.laboratoryWorkstation.audit', NULL,
       'medtech:laboratoryWorkstation:audit', 0, 0, 1, 1, 'sql445', NOW(), 'sql445', NOW(), 0,
       '报告审核（双签：审核人不得为报告医师本人）', 0, 0
FROM (SELECT 1) t
WHERE NOT EXISTS (SELECT 1 FROM sys_menu x
                   WHERE x.id = 4450000000000000102
                      OR x.permission = 'medtech:laboratoryWorkstation:audit');

-- 2) 初始授权：凡持有页面 401 / 402 的角色，分别获对应审核码（幂等）
SET @rm_id := (SELECT IFNULL(MAX(id), 0) FROM sys_role_menu);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT (@rm_id := @rm_id + 1), r.id, b.menu_id, 'sql445', NOW(), 'sql445', NOW(), 0, 0
FROM sys_role r
JOIN sys_role_menu pr ON pr.role_id = r.id AND pr.menu_id IN (401, 402)
JOIN (SELECT 401 AS page_id, 4450000000000000101 AS menu_id
      UNION ALL
      SELECT 402, 4450000000000000102) b
  ON b.page_id = pr.menu_id
WHERE r.del_flag = 0
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = r.id AND x.menu_id = b.menu_id)
ORDER BY r.id, b.menu_id;

-- 3) 回查（可单独执行）
-- SELECT id, menu_name, parent_id, permission FROM sys_menu
--  WHERE id IN (4450000000000000101, 4450000000000000102);
-- SELECT rm.role_id, r.role_code, r.role_name, m.permission
--   FROM sys_role_menu rm JOIN sys_role r ON r.id = rm.role_id JOIN sys_menu m ON m.id = rm.menu_id
--  WHERE rm.menu_id IN (4450000000000000101, 4450000000000000102) ORDER BY rm.menu_id, rm.role_id;
