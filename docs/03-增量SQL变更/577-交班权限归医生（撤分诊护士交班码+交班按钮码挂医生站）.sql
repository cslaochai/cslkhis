-- 577 交班权限归医生
-- 依据：交班台账的语义是「责任医生过户」，biz_emergency 只有 doctor_id 责任绑定，
--       分诊护士名下没有患者池，交班无可交之物（护理交班是病区整份报告，不是逐患者过户）。
-- 动作：① 撤销急诊分诊护士（role 44）的 opd:emergency:handover
--       ② 交班按钮码 2601 从分诊工作台 205 迁到急诊医生工作站 29606
-- 回查：SELECT id,parent_id,permission FROM sys_menu WHERE id=2601;
--       SELECT role_id FROM sys_role_menu WHERE menu_id=2601;   -- 应只剩 8（急诊医生）

DELETE FROM sys_role_menu WHERE menu_id = 2601 AND role_id = 44;

UPDATE sys_menu SET parent_id = 29606, sort_order = 13 WHERE id = 2601;
