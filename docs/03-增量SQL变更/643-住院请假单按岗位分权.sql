-- 643-住院请假单按岗位分权：申请归护理、审批归医师
--
-- 背景：
--   现状授权把「填写/修改」2623 同时挂医生(2)与护士长(10)，「审批/取消」2624 也挂护士长(10)，
--   住院护士(3)反而整页不可见。按真实医院归口：患者/家属意向先到护士站，责任/当班护士登记申请
--   （护理动作）；是否允许外出由责任/主管医师评估并签名批准（医疗决定，执业医师负责），
--   护士长知情督导，不替医生审批落款。
--
-- 口径：
--   · 申请（2623 填写/修改）：授 住院护士(3)、病区护士长(10)；收回 医生(2)。
--   · 审批/取消（2624）：只留 医生(2)；收回 护士长(10)。后端 approve 另补在岗医师岗位校验
--     （hasStaffType DOCTOR），护理岗即便有证书也不能以医师身份批准/拒绝。
--   · 打印备案单（2625）：维持现状（医生/护士长/超管），本次不动。
--   · 住院护士(3) 在 567 被整页收回，本次补回页面 320 + 申请按钮 2623，不授审批 2624 / 打印 2625。
--   · 幂等：INSERT IGNORE；收回用 DELETE（与 567 同一物理收回口径）。

START TRANSACTION;

-- 收回医生(2) 的申请登记按钮：申请由护理岗发起
DELETE FROM `sys_role_menu` WHERE role_id = 2 AND menu_id = 2623;

-- 收回护士长(10) 的审批/取消按钮：审批落款只能是医师
DELETE FROM `sys_role_menu` WHERE role_id = 10 AND menu_id = 2624;

-- 补住院护士(3)：页面入口 + 申请登记按钮（不授审批 2624 / 打印 2625）
INSERT IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
VALUES (9223000000006430001, 3, 320, 'sql643', '2026-12-23 10:00:00', 'sql643', '2026-12-23 10:00:00', 1, 1),
       (9223000000006430002, 3, 2623, 'sql643', '2026-12-23 10:00:00', 'sql643', '2026-12-23 10:00:00', 1, 1);

-- 请假状态字典补 3 已离院 / 4 已返回（547 曾下线，本次闭环重新启用）
INSERT IGNORE INTO `sys_dict_data` (`id`, `dict_type`, `dict_label`, `dict_value`, `dict_sort`, `dict_class`, `list_class`, `is_default`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`, `dict_source`, `create_by_id`, `update_by_id`)
VALUES (891620000000000117, 'his_leave_status', '已离院', '3', 3, NULL, NULL, 0, 1, 'sql643', '2026-12-23 10:00:00', 'sql643', '2026-12-23 10:00:00', 0, NULL, 1, 1, 1),
       (891620000000000118, 'his_leave_status', '已返回', '4', 4, NULL, NULL, 0, 1, 'sql643', '2026-12-23 10:00:00', 'sql643', '2026-12-23 10:00:00', 0, NULL, 1, 1, 1);

COMMIT;

-- 执行后清权限缓存：his:perm:role:*（role_code 10013 / 10014 / 10021，TTL 10 分钟）。
-- 回查期望：
--   role 2  → 320, 2624, 2625（无 2623）
--   role 10 → 320, 2623, 2625（无 2624）
--   role 3  → 320, 2623（无 2624, 2625）
-- SELECT rm.role_id, rm.menu_id, m.menu_name, m.permission
-- FROM sys_role_menu rm LEFT JOIN sys_menu m ON m.id = rm.menu_id
-- WHERE rm.menu_id IN (320, 2623, 2624, 2625) ORDER BY rm.role_id, rm.menu_id;
