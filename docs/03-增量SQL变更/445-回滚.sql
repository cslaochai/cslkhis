-- ============================================================
-- 445-回滚：撤掉检查/检验报告审核码
-- 前置：后端已把 audit 接口改回挂 edit 码、前端 v-perm 已改回 edit，再执行本脚本；
--       否则审核按钮与接口会因「码不存在」直接失效（403 / 按钮消失）。
-- 顺序：先撤授权，再删菜单行（只删本文件的 id 且 permission 逐字匹配，防误删他人在同段的行）。
-- ============================================================
SET NAMES utf8mb4;

DELETE FROM sys_role_menu
 WHERE menu_id IN (4450000000000000101, 4450000000000000102)
   AND create_by = 'sql445'
   AND EXISTS (SELECT 1 FROM sys_menu m
                WHERE m.id = sys_role_menu.menu_id
                  AND m.permission IN ('medtech:inspectionWorkstation:audit',
                                       'medtech:laboratoryWorkstation:audit'));

DELETE FROM sys_menu
 WHERE id IN (4450000000000000101, 4450000000000000102)
   AND permission IN ('medtech:inspectionWorkstation:audit',
                      'medtech:laboratoryWorkstation:audit');

-- 回查（应为 0 行）
-- SELECT id, permission FROM sys_menu WHERE id IN (4450000000000000101, 4450000000000000102);
-- SELECT role_id, menu_id FROM sys_role_menu WHERE menu_id IN (4450000000000000101, 4450000000000000102);
