-- 581 急诊升级待办「点进去找不到人」修正
-- 现象：科主任（role 27）收到「急诊分诊升级：蔡兴全（II级危重 → I级濒危）」，点「前往急诊医生工作站处理」
--       被入口守卫弹回工作台；即使能进站，患者此时已转住院，在候诊队列里也搜不到这个人。
-- 三个成因，逐条修：
--   ① 消息没有 payload（patientId/急诊号都没带）→ 已在 EmergencyServiceImpl#notifyLevelUpgrade 补 EmergencyLevelUpgradePayloadVO；
--   ② 科主任角色没有 opd:emergencyDoctor:edit，弹框里的「接诊该患者」渲染不出来 → 本文件授隐藏按钮码 29607（menu_type=3，
--      is_visible=0，侧栏不出现任何页面；与 578 的 workflow:biz:read 同一手法：只给「在待办里把这件事办掉」的权利）；
--   ③ 患者接诊/留观/转住院后待办不闭环 → EmergencyServiceImpl#closeEmergencyTodos 已接管新数据，本文件把存量假待办收掉。
-- 前置核对：role 27 = 科主任（role_code 10037）；menu 29607 = 急诊医生工作站-接诊转归（permission opd:emergencyDoctor:edit）。

-- ① 科主任：待办内接诊（隐藏按钮码，不新增任何页面）
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 5810000000000000001, 27, 29607, 'admin', NOW(), 'admin', NOW(), 0, 0
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE id = 5810000000000000001)
  AND NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE role_id = 27 AND menu_id = 29607);

-- ② 存量假待办：急诊已结束（转住院/离院/死亡）的升级/催接诊/复评提醒 → 已关闭
UPDATE `sys_message` m
    INNER JOIN `biz_emergency` e ON e.id = m.biz_id
SET m.handle_status = 2
WHERE m.biz_type IN ('emg-wait', 'emg-reeval-up', 'emg-reeval')
  AND m.handle_status = 0
  AND e.emergency_status >= 4;

-- ③ 存量假待办：患者已在诊治中/留观（有人接手了）→ 已处理
UPDATE `sys_message` m
    INNER JOIN `biz_emergency` e ON e.id = m.biz_id
SET m.handle_status = 1
WHERE m.biz_type IN ('emg-wait', 'emg-reeval-up')
  AND m.handle_status = 0
  AND e.emergency_status IN (2, 3);

-- ④ 存量假待办：留观超时提醒只对「还在留观」有意义，人已转住院/离院的一律关闭
UPDATE `sys_message` m
    INNER JOIN `biz_emergency` e ON e.id = m.biz_id
SET m.handle_status = 2
WHERE m.biz_type = 'emg-obs'
  AND m.handle_status = 0
  AND e.emergency_status <> 3;

-- 回查（期望：role 27 出现 menu 29607 一行；两人无 PENDING 的 emg 待办）
-- SELECT role_id, menu_id FROM sys_role_menu WHERE role_id = 27 AND menu_id = 29607;
-- SELECT biz_type, handle_status, COUNT(*) FROM sys_message WHERE biz_type LIKE 'emg-%' GROUP BY biz_type, handle_status;
