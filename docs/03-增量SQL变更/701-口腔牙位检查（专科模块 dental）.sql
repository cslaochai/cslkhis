-- ============================================================
-- 701 口腔牙位检查（专科模块 dental）
-- 目的：口腔科缺一张真实的专科记录单。牙位图页面 + 后端接口 + 菜单码 + 科室开通一整套，
--       沿用 698/699 的「科室↔菜单模块」机制：菜单打 module_code='dental'，只给开通 dental 的科室看。
-- 前置：698（sys_menu.module_code / sys_department.module_scope）、700（字典 his_specialty_module）。
-- 执行：幂等，可重复跑；重跑预期 changed = 0。
-- ============================================================

-- 1) 建表：一次检查一张单，32 颗牙的状态压成 JSON 原地保存（不做牙位明细表）
--    abnormal_count 落库而不是每次解析 JSON：列表要按「异常牙数」排序/展示，逐行 parse 太重。
CREATE TABLE IF NOT EXISTS `biz_dental_exam` (
  `id` bigint NOT NULL COMMENT '主键',
  `exam_no` varchar(32) COMMENT '检查单号',
  `patient_id` bigint NOT NULL COMMENT '患者ID',
  `patient_no` varchar(32) COMMENT '患者编号（快照）',
  `patient_name` varchar(50) COMMENT '患者姓名（快照）',
  `visit_id` bigint COMMENT '就诊ID（门诊就诊或住院记录，可空）',
  `dept_id` bigint COMMENT '科室ID（快照）',
  `dept_name` varchar(100) COMMENT '科室名称（快照）',
  `dentition` tinyint NOT NULL DEFAULT '1' COMMENT '牙列（1-恒牙 2-乳牙）',
  `exam_time` datetime NOT NULL DEFAULT (now()) COMMENT '检查时间',
  `teeth_json` text COMMENT '牙位明细 JSON（toothCode/status/note）',
  `abnormal_count` int NOT NULL DEFAULT '0' COMMENT '异常牙数（保存时按牙位状态汇总）',
  `doctor_id` bigint COMMENT '检查医师（员工ID）',
  `doctor_name` varchar(50) COMMENT '检查医师姓名（快照）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（1-草稿 2-已确认）',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `remark` varchar(500) COMMENT '备注',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-已删除）',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_dental_patient` (`patient_id`, `exam_time`),
  KEY `idx_dental_dept_time` (`dept_id`, `exam_time`),
  KEY `idx_dental_exam_no` (`exam_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='口腔牙位检查';

-- 2) 菜单：一个页面 + 两个按钮码，全部打 module_code='dental'
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                     permission, module_code, is_frame, is_cache, open_type, is_visible, status,
                     create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 9210000000000081001, '口腔牙位图', 200, 13, 2, '/dental', 'dental/DentalChartView', 'opd.dental', 'FirstAidKit',
       'opd:dental:list', 'dental', 0, 0, 1, 1, 1,
       'sql701', NOW(), 'sql701', NOW(), 0,
       '口腔科专科页；菜单侧按 sys_department.module_scope 开通 dental 才可见', 1, 1
  FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 9210000000000081001);

INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                     permission, module_code, is_frame, is_cache, open_type, is_visible, status,
                     create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 9210000000000081002, '口腔牙位图-新增/修改', 200, 13, 3, '', '', 'opd.dental.edit', '',
       'opd:dental:edit', 'dental', 0, 0, 1, 0, 1,
       'sql701', NOW(), 'sql701', NOW(), 0,
       '按钮码；授口腔科医师与科主任', 1, 1
  FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 9210000000000081002);

INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                     permission, module_code, is_frame, is_cache, open_type, is_visible, status,
                     create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 9210000000000081003, '口腔牙位图-删除', 200, 13, 3, '', '', 'opd.dental.delete', '',
       'opd:dental:delete', 'dental', 0, 0, 1, 0, 1,
       'sql701', NOW(), 'sql701', NOW(), 0,
       '按钮码；只授科主任，医师不能删自己的检查单', 1, 1
  FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 9210000000000081003);

-- 3) 字典码值：科室/菜单维护界面的「专科模块」下拉靠它出选项
--    status 必须 1（启用）：前端 isDictEnabled 把 status=0 当停用过滤掉，写 0 等于下拉里永远不出现
INSERT INTO sys_dict_data (id, dict_type, dict_label, dict_value, dict_sort, dict_class, list_class,
                           is_default, status, create_by, create_time, update_by, update_time, del_flag, remark,
                           create_by_id, update_by_id)
SELECT 9223122300000007644, 'his_specialty_module', '口腔牙位', 'dental', 4, NULL, 'info',
       0, 1, 'sql701', NOW(), 'sql701', NOW(), 0, '口腔牙位图（701）',
       1, 1
  FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'his_specialty_module' AND dict_value = 'dental');

-- 3b) 兜底：若该行此前被写进 status=0（停用），一并扶正
UPDATE sys_dict_data SET status = 1, del_flag = 0, update_by = 'sql701', update_time = NOW()
 WHERE dict_type = 'his_specialty_module' AND dict_value = 'dental' AND status <> 1;

-- 4) 科室开通：口腔科
UPDATE sys_department
   SET module_scope = IF(module_scope IS NULL OR module_scope = '', 'dental', module_scope),
       update_by = 'sql701', update_time = NOW()
 WHERE id = 19580032 AND del_flag = 0
   AND FIND_IN_SET('dental', IFNULL(module_scope, '')) = 0;

-- 5) 授码：医师 10013 三码、科主任 10037 三码、系统管理员 10012 三码（超管要能进页面排障）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223122300000009401, 2, 9210000000000081001, 'sql701', NOW(), 'sql701', NOW(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 2 AND menu_id = 9210000000000081001);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223122300000009402, 2, 9210000000000081002, 'sql701', NOW(), 'sql701', NOW(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 2 AND menu_id = 9210000000000081002);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223122300000009403, 27, 9210000000000081001, 'sql701', NOW(), 'sql701', NOW(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 27 AND menu_id = 9210000000000081001);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223122300000009404, 27, 9210000000000081002, 'sql701', NOW(), 'sql701', NOW(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 27 AND menu_id = 9210000000000081002);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223122300000009405, 27, 9210000000000081003, 'sql701', NOW(), 'sql701', NOW(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 27 AND menu_id = 9210000000000081003);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223122300000009406, 1, 9210000000000081001, 'sql701', NOW(), 'sql701', NOW(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 1 AND menu_id = 9210000000000081001);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223122300000009407, 1, 9210000000000081002, 'sql701', NOW(), 'sql701', NOW(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 1 AND menu_id = 9210000000000081002);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223122300000009408, 1, 9210000000000081003, 'sql701', NOW(), 'sql701', NOW(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 1 AND menu_id = 9210000000000081003);

-- 授权后必须清权限缓存（his:perm:role:*），否则已登录账号看不到新菜单：
--   redis-cli -h 192.168.88.132 -a 123456 --scan --pattern 'his:perm:role:*' | xargs -r redis-cli -h 192.168.88.132 -a 123456 DEL
