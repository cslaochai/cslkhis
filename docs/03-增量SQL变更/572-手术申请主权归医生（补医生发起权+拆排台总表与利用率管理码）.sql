-- 572-手术申请主权归医生（补医生/急诊医生发起权 + 拆排台总表与利用率两枚管理码）
-- 背景：
--   568 把「发起/修改/取消手术申请」(2024/2025/2026) 从 32 手术室护士手里收走后，
--   306 手术排期页只剩 1 系统管理员 / 26 医务科 / 27 科主任 / 31 麻醉医师 / 32 手术室护士 / 45 手术室调度，
--   申请方医生(2) 与急诊医生(8) 反而没有任何入口 —— 结果申请单只能由麻醉或医务科代录，
--   与真实流程相反：手术申请由术者发起（apply_doctor_id 落术者本人），
--   麻醉医师负责术前访视评估与麻醉计划，手术室负责排台定版，手术室/麻醉代录只是例外
--   （OperationApplyServiceImpl#save 的 proxy 分支已按「申请人落术者、准入看术者资质」留痕）。
-- 本脚本：
--   1) 306「手术排期」授给 2 医生、8 急诊医生（页面入口）。
--   2) 2024 新增 / 2025 修改 / 2026 删除 / 115 详情 授给 2、8（申请方本人可见可改自己的单）。
--     31 麻醉医师保留 2024/2025 作为代录通道，remark 改写清语义，避免被当成本职。
--   3) 新增按钮码 116 ipd:surgery:matrix「排台总表」、117 ipd:surgery:utilization「手术间利用率」：
--      这两块是排程/运营管理视图，此前与 ipd:surgery:list 共用同一个码，只要进得去页面就能看见。
--      拆出后只授管理侧（调度/护士长/医务科/科主任/院领导/护理部），
--      配合 OperationApplyController#scheduleMatrix / #roomUtilization 的方法级 @PreAuthorize
--      与 SurgeryView.vue 两个 el-tab-pane 的 v-if=hasPerm。
-- 执行后需清权限缓存：his:perm:role:*（TTL 10 分钟）。

START TRANSACTION;

-- 1) 两枚管理码（幂等守卫：id / menu_key / permission 三道判重）
INSERT INTO sys_menu
  (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
   is_frame, is_cache, open_type, is_visible, status, create_by, create_time, update_by, update_time,
   del_flag, remark, create_by_id, update_by_id)
SELECT 8930000000000000116, '排台总表', 306, 8, 3, NULL, NULL, 'ipd.surgery.matrix', NULL, 'ipd:surgery:matrix',
       0, 0, 1, 0, 1, 'sql572', '2026-12-18 10:00:00', 'sql572', '2026-12-18 10:00:00',
       0, '某天×手术间排台矩阵（手术室调度/护士长/医务科/科主任看板，一线医护不看）', 1, 1
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM sys_menu
  WHERE id = 8930000000000000116 OR menu_key = 'ipd.surgery.matrix' OR permission = 'ipd:surgery:matrix'
);

INSERT INTO sys_menu
  (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
   is_frame, is_cache, open_type, is_visible, status, create_by, create_time, update_by, update_time,
   del_flag, remark, create_by_id, update_by_id)
SELECT 8930000000000000117, '手术间利用率', 306, 9, 3, NULL, NULL, 'ipd.surgery.utilization', NULL, 'ipd:surgery:utilization',
       0, 0, 1, 0, 1, 'sql572', '2026-12-18 10:00:00', 'sql572', '2026-12-18 10:00:00',
       0, '区间内各手术间台数/急诊/占用/利用率（护理部与运营管理指标，一线医护不看）', 1, 1
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM sys_menu
  WHERE id = 8930000000000000117 OR menu_key = 'ipd.surgery.utilization' OR permission = 'ipd:surgery:utilization'
);

-- 2) 306 页面入口授给申请方（2 医生 / 8 急诊医生）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000341, 2, 306, 'sql572', '2026-12-18 10:00:00', 'sql572', '2026-12-18 10:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 2 AND menu_id = 306)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000341);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000342, 8, 306, 'sql572', '2026-12-18 10:00:00', 'sql572', '2026-12-18 10:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 8 AND menu_id = 306)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000342);

-- 3) 发起/修改/取消/详情 授给申请方（2 医生 / 8 急诊医生）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000343, 2, 2024, 'sql572', '2026-12-18 10:00:00', 'sql572', '2026-12-18 10:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 2 AND menu_id = 2024)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000343);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000344, 8, 2024, 'sql572', '2026-12-18 10:00:00', 'sql572', '2026-12-18 10:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 8 AND menu_id = 2024)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000344);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000345, 2, 2025, 'sql572', '2026-12-18 10:00:00', 'sql572', '2026-12-18 10:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 2 AND menu_id = 2025)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000345);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000346, 8, 2025, 'sql572', '2026-12-18 10:00:00', 'sql572', '2026-12-18 10:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 8 AND menu_id = 2025)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000346);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000347, 2, 2026, 'sql572', '2026-12-18 10:00:00', 'sql572', '2026-12-18 10:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 2 AND menu_id = 2026)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000347);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000348, 8, 2026, 'sql572', '2026-12-18 10:00:00', 'sql572', '2026-12-18 10:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 8 AND menu_id = 2026)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000348);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000349, 2, 8930000000000000115, 'sql572', '2026-12-18 10:00:00', 'sql572', '2026-12-18 10:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 2 AND menu_id = 8930000000000000115)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000349);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000350, 8, 8930000000000000115, 'sql572', '2026-12-18 10:00:00', 'sql572', '2026-12-18 10:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 8 AND menu_id = 8930000000000000115)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000350);

-- 4) 排台总表：45 手术室调度 / 10 护士长 / 26 医务科 / 27 科主任
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000351, 45, 8930000000000000116, 'sql572', '2026-12-18 10:00:00', 'sql572', '2026-12-18 10:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 45 AND menu_id = 8930000000000000116)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000351);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000352, 10, 8930000000000000116, 'sql572', '2026-12-18 10:00:00', 'sql572', '2026-12-18 10:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 10 AND menu_id = 8930000000000000116)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000352);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000353, 26, 8930000000000000116, 'sql572', '2026-12-18 10:00:00', 'sql572', '2026-12-18 10:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 26 AND menu_id = 8930000000000000116)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000353);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000354, 27, 8930000000000000116, 'sql572', '2026-12-18 10:00:00', 'sql572', '2026-12-18 10:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 27 AND menu_id = 8930000000000000116)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000354);

-- 5) 手术间利用率：45 调度 / 10 护士长 / 26 医务科 / 18 院领导 / 29 护理部主任
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000355, 45, 8930000000000000117, 'sql572', '2026-12-18 10:00:00', 'sql572', '2026-12-18 10:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 45 AND menu_id = 8930000000000000117)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000355);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000356, 10, 8930000000000000117, 'sql572', '2026-12-18 10:00:00', 'sql572', '2026-12-18 10:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 10 AND menu_id = 8930000000000000117)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000356);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000357, 26, 8930000000000000117, 'sql572', '2026-12-18 10:00:00', 'sql572', '2026-12-18 10:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 26 AND menu_id = 8930000000000000117)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000357);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000358, 18, 8930000000000000117, 'sql572', '2026-12-18 10:00:00', 'sql572', '2026-12-18 10:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 18 AND menu_id = 8930000000000000117)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000358);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8930000000000000359, 29, 8930000000000000117, 'sql572', '2026-12-18 10:00:00', 'sql572', '2026-12-18 10:00:00', 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 29 AND menu_id = 8930000000000000117)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 8930000000000000359);

-- 6) 按钮语义写清：新增/修改是「术者本人发起」，手术室/麻醉为代录通道
UPDATE sys_menu
SET remark = '申请手术（术者本人发起，apply_doctor_id 落术者；手术室/麻醉可代录，代录人与术者分别留痕）',
    update_by = 'sql572', update_time = NOW()
WHERE id = 2024;

UPDATE sys_menu
SET remark = '修改手术申请（仅「待排期」可改，限申请方本人/代录岗）',
    update_by = 'sql572', update_time = NOW()
WHERE id = 2025;

UPDATE sys_menu
SET remark = '取消手术（仅「待排期/已排期」可取消，已核对不可取消）',
    update_by = 'sql572', update_time = NOW()
WHERE id = 2026;

COMMIT;

-- 回查（期望：306 新增 role 2/8 两行；2024/2025/2026/115 各新增 2/8；116 授 45/10/26/27；117 授 45/10/26/18/29）
-- SELECT rm.role_id, m.menu_name, m.permission
--   FROM sys_role_menu rm LEFT JOIN sys_menu m ON m.id = rm.menu_id
--  WHERE rm.menu_id IN (306, 2024, 2025, 2026, 8930000000000000115,
--                       8930000000000000116, 8930000000000000117)
--  ORDER BY CAST(rm.menu_id AS UNSIGNED), rm.role_id;
