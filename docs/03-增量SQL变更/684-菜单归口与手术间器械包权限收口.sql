-- 684 菜单归口与手术间/器械包权限收口（2026-12-25）
-- 1) 「我的器械包」从门户移到医技医辅（与消毒供应作业同目录）：门户只放工作台/待办/我的台次这类个人入口，
--    器械包是供应室业务链上的一环，跟着消毒供应作业走，护士不必去门户里找。
-- 2) 手术间「装备清单」维护归设备科：收回手术室护士的装备清单按钮码与手术间管理页面（页面只剩一个她不能用的按钮）。
-- 3) 「急诊值班表」改成顶栏图标弹框（前端 Header 调用同一接口），侧栏菜单隐藏，权限码保留给按钮判定。
-- 4) 「门诊日志」是门诊办/公卫/分诊的台账，医生不查这个：收回科主任菜单（医生岗本来没有）。

-- 1) 我的器械包：门户 → 医技医辅，排在消毒供应作业之后
UPDATE sys_menu SET parent_id = 400, sort_order = 14 WHERE id = 8930000000000000693;

-- 2) 装备清单与手术间管理页面只留设备与供应室管理员
DELETE FROM sys_role_menu WHERE menu_id = 8930000000000000002 AND role_id = 32;
DELETE FROM sys_role_menu WHERE menu_id = 8930000000000000001 AND role_id = 32;

-- 3) 急诊值班表菜单隐藏（权限 schedule:erDuty:view 保留，顶栏图标按此码显隐）
UPDATE sys_menu SET is_visible = 0 WHERE id = 29605;

-- 4) 门诊日志收回科主任
DELETE FROM sys_role_menu WHERE menu_id = 207 AND role_id = 27;
