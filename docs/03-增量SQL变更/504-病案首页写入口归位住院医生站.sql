-- 504 病案首页写入口归位「住院医生站」
-- 三甲口径：病案首页（含诊断明细、手术操作、费用归集）由主管医生填写、科主任审核；
-- 病区护士站只办入出院，病案编码员在病案模块编码，系统管理员只读。
-- 前端入口：在院患者页的「病案首页」按钮撤掉，改挂住院医生站（InpatientOrderWorkspace）页头；
-- 后端 InpatientController.saveSummary 收口到 ROLE_10013（医生）/ ROLE_10037（科主任）。
-- 医生原有 2016（sql500 保留），科主任只有 302 页面、缺 2016，这里补授，否则按钮永不出现。

-- id 用 8929 段（本文件专属），三道键（id / role_id+menu_id）判重：
-- 撞别人已占的主键是静默跳过 0 行，后果是「按钮永久不出现、保存 403」。
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8929000000002016, 27, 2016, 'admin', NOW(), 'admin', NOW(), 1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE id = 8929000000002016)
  AND NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE role_id = 27 AND menu_id = 2016);

-- 回查：科主任应有 302 + 2016；跑完清一遍权限缓存（his:perm:role:*，TTL 10 分钟）
-- SELECT rm.role_id, m.id, m.menu_name, m.permission
-- FROM sys_role_menu rm
--          JOIN sys_menu m ON m.id = rm.menu_id
-- WHERE rm.role_id = 27
--   AND m.id IN (302, 2016);
