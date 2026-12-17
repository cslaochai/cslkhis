-- 557-系统管理员收回业务写权限（只保留只读查看/导出/打印 + 系统管理）
-- 背景：554 把全库有效菜单（含 329 枚按钮）一次性补授给系统管理员(role_id=1, role_code=10012)，
--       结果临床/收费/药房/医技等业务写按钮全对管理员开放，违背岗位定位
--       「负责用户、角色、菜单、参数、字典与安全审计；不承担业务操作」。
-- 方案：
--   1. 554 新增的按钮（sys_role_menu.id >= 9223000000000554000 且 menu_type=3）中，
--      只保留只读类（list/export/print/statExport/download/view/detail/query/preview），
--      其余 317 枚写/操作类按钮全部收回（目录与页面入口保留，管理员仍可进去查看）。
--   2. 544 之前遗留的业务操作写按钮一并收回（临床执行、收费对账、排班、患者档案等）；
--      系统管理类（用户/角色/菜单/部门/科室/员工/参数/字典/医嘱字典/白话词典/排班字典/
--      流程定义/签名证书/知识库/欠费管控/复诊收费策略）保留。
-- 幂等：按 (role_id, menu_id) 物理删除，可重复执行。
-- 影响：sys_role_menu 删除约 360 行。执行后需清权限缓存：his:perm:role:*。

START TRANSACTION;

-- 1) 收回 554 补授的写/操作类按钮（保留 554 补授的目录、页面与只读按钮）
DELETE rm FROM sys_role_menu rm
  JOIN sys_menu m ON m.id = rm.menu_id
 WHERE rm.role_id = 1
   AND rm.id >= 9223000000000554000
   AND m.menu_type = 3
   AND NOT (m.permission REGEXP ':(list|export|print|statExport|download|view|detail|query|preview)$');

-- 2) 收回 554 之前遗留的业务操作写按钮
DELETE rm FROM sys_role_menu rm
  JOIN sys_menu m ON m.id = rm.menu_id
 WHERE rm.role_id = 1
   AND m.menu_type = 3
   AND m.permission IN (
     'emr:correction:apply', 'emr:correction:deptApprove', 'emr:correction:medicalApprove',
     'emr:medicalRecord:handover', 'emr:medicalReview:edit',
     'finance:payChannel:diff', 'finance:payChannel:import', 'finance:payChannel:match',
     'ipd:bedCenter:admit', 'ipd:bedTeam:edit', 'ipd:icu:add', 'ipd:icu:edit',
     'ipd:inpatient:add', 'ipd:inpatient:edit', 'ipd:nurse:add', 'ipd:nurse:edit',
     'ipd:transfer:add', 'ipd:transfer:delete', 'ipd:transfer:edit',
     'medtech:specimen:edit',
     'org:duty:log:delete', 'org:duty:log:edit', 'org:duty:log:handover',
     'org:techAuth:add', 'org:techAuth:delete', 'org:techAuth:edit', 'org:techAuth:override',
     'outpatient:schedule:add', 'outpatient:schedule:delete', 'outpatient:schedule:edit',
     'patient:empi:delete', 'patient:empi:edit',
     'patient:profile:add', 'patient:profile:delete', 'patient:profile:edit',
     'patient:tag:mark:add', 'patient:tag:mark:delete',
     'qc:dispute:add', 'qc:dispute:edit', 'qc:survey:add', 'qc:survey:edit',
     'report:perf:add', 'staff:schedule:audit'
   );

COMMIT;

-- 回查 1：管理员剩余按钮按权限末段分布（只读 + 系统管理）
-- SELECT SUBSTRING_INDEX(m.permission, ':', -1) suffix, COUNT(*) c
--   FROM sys_role_menu rm JOIN sys_menu m ON m.id = rm.menu_id
--  WHERE rm.role_id = 1 AND m.menu_type = 3 AND m.del_flag = 0 AND m.status = 1
--  GROUP BY suffix ORDER BY c DESC;
-- 回查 2：管理员残留的业务写码（期望只剩系统管理类）
-- SELECT m.permission, m.menu_name FROM sys_role_menu rm JOIN sys_menu m ON m.id = rm.menu_id
--  WHERE rm.role_id = 1 AND m.menu_type = 3 AND m.del_flag = 0 AND m.status = 1
--    AND NOT (m.permission REGEXP ':(list|export|print|statExport)$')
--  ORDER BY m.permission;
-- 回查 3：管理员页面/目录授权数不变（应仍为全库有效目录+页面数）
-- SELECT m.menu_type, COUNT(*) FROM sys_role_menu rm JOIN sys_menu m ON m.id = rm.menu_id
--  WHERE rm.role_id = 1 AND m.del_flag = 0 AND m.status = 1 GROUP BY m.menu_type;