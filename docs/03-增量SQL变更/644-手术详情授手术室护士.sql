-- 644-手术详情授手术室护士（并收口其列表范围到「本人参与的台」）
--
-- 改前：ipd:surgery:detail（menu 8930000000000000115「手术详情」）授了 7 个角色
--   —— 系统管理员 / 医生 / 急诊医生 / 医务科管理员 / 科主任 / 麻醉医师 / 手术室调度，
--   唯独漏了手术室护士（10042）。
--   而护士手上是有 112 术前核对、113 手术开台、114 完成登记 三个按钮码的：
--   她能改单据状态，却点不进单据看一眼 —— 列表操作列只有按钮、没有「详情」。
--
-- 改后：
--   ① 补授 detail 给 role 32（role_code 10042）；
--   ② 配套代码（非 SQL）：OperationApplyServiceImpl#nurseSelfEmployeeId 把该角色的
--      列表范围收口到「本人为巡回护士或洗手护士」的台（biz_operation_apply.circulating_nurse_id /
--      scrub_nurse_id = 当前 employeeId），所以她看到的是「我今天要上哪几台」，不是全院排期。
--      收口按 currentRole 判断，多岗位账号切到调度/护士长岗位时视角恢复正常。
--
-- 为什么不给护士改 data_scope：role 10042 的 data_scope=1（全院）本身没错 ——
--   术前核对要读同台次的主刀、麻醉、器械包、患者过敏史，跨科室是常态；
--   错的是「拿全院范围去当列表过滤条件」。数据范围（能读什么）与列表默认视角（先看什么）是两件事，
--   所以在 service 层加参与人过滤，而不是把 data_scope 收到 3（那会让她核对不到别科的台）。

INSERT IGNORE INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
VALUES (8930000000000000366, 32, 8930000000000000115, 'sql644', NOW(), 'sql644', NOW(), 1, 1);
