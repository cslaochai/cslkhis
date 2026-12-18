-- 593 科室片区命名规范统一（长沙麓康医院仿真库 hn_biz_his）
-- 依据：docs/01-初始化DDL/科室命名规范.md；《医疗机构诊疗科目名录》；《三级医院评审标准（2025 年版）》
-- 内容：① 8 个管理片区后缀统一为「××系统」（行政后勤部保留「部」）；
--      ② 科室级去括号英文缩写（重症医学科(ICU)→重症医学科）、去「VIP/普通」非规范词（VIP体检中心→特需体检中心、普通体检科→体检科）；
--      ③ 同步常驻表快照（人事主档/排班/值班/护理备案/设备/医疗组/在办业务）；已发生凭证与日志不动。
-- 未动：科室层级与归属（ICU 是否独立、手术部建科、门诊护理单元、急诊床位床型），见 594 待决稿。
-- 幂等：每条 UPDATE 带 id + 旧名双条件，重复执行影响 0 行。
-- 执行：mysql -h192.168.88.132 -uxz_feng -p hn_biz_his < 593-科室片区命名规范统一.sql

-- ① 管理片区（node_type=1）
UPDATE sys_department SET dept_name='五官与皮肤系统', update_by='sql593', update_time=NOW() WHERE id=19580029 AND dept_name='五官及皮肤科';
UPDATE sys_department SET dept_name='医技系统',       update_by='sql593', update_time=NOW() WHERE id=19580034 AND dept_name='医技科室';
UPDATE sys_department SET dept_name='药学系统',       update_by='sql593', update_time=NOW() WHERE id=19580042 AND dept_name='药剂科';
UPDATE sys_department SET dept_name='急诊系统',       update_by='sql593', update_time=NOW() WHERE id=19580047 AND dept_name='急危重症中心';
UPDATE sys_department SET dept_name='精神心理系统',   update_by='sql593', update_time=NOW() WHERE id=19580063 AND dept_name='精神心理科';
UPDATE sys_department SET dept_name='感染性疾病系统', update_by='sql593', update_time=NOW() WHERE id=19580067 AND dept_name='感染疾病科';
UPDATE sys_department SET dept_name='健康管理系统',   update_by='sql593', update_time=NOW() WHERE id=19580071 AND dept_name='预防保健与健康管理中心';
UPDATE sys_department SET dept_name='康复医学系统',   update_by='sql593', update_time=NOW() WHERE id=19580097 AND dept_name='康复医学中心';

-- ② 科室级
UPDATE sys_department SET dept_name='重症医学科',   update_by='sql593', update_time=NOW() WHERE id=19580050 AND dept_name='重症医学科(ICU)';
UPDATE sys_department SET dept_name='特需体检中心', update_by='sql593', update_time=NOW() WHERE id=19580073 AND dept_name='VIP体检中心';
UPDATE sys_department SET dept_name='体检科',       update_by='sql593', update_time=NOW() WHERE id=19580072 AND dept_name='普通体检科';

-- 挂号显示名跟随（片区与被改科室的 display_name 原先等于旧名；重症医学科已是'重症医学科'无需动）
UPDATE sys_department SET display_name='五官与皮肤系统', update_by='sql593', update_time=NOW() WHERE display_name='五官及皮肤科';
UPDATE sys_department SET display_name='医技系统',       update_by='sql593', update_time=NOW() WHERE display_name='医技科室';
UPDATE sys_department SET display_name='药学系统',       update_by='sql593', update_time=NOW() WHERE display_name='药剂科';
UPDATE sys_department SET display_name='急诊系统',       update_by='sql593', update_time=NOW() WHERE display_name='急危重症中心';
UPDATE sys_department SET display_name='精神心理系统',   update_by='sql593', update_time=NOW() WHERE display_name='精神心理科';
UPDATE sys_department SET display_name='感染性疾病系统', update_by='sql593', update_time=NOW() WHERE display_name='感染疾病科';
UPDATE sys_department SET display_name='健康管理系统',   update_by='sql593', update_time=NOW() WHERE display_name='预防保健与健康管理中心';
UPDATE sys_department SET display_name='康复医学系统',   update_by='sql593', update_time=NOW() WHERE display_name='康复医学中心';
UPDATE sys_department SET display_name='特需体检中心',   update_by='sql593', update_time=NOW() WHERE display_name='VIP体检中心';
UPDATE sys_department SET display_name='体检科',         update_by='sql593', update_time=NOW() WHERE display_name='普通体检科';

-- ③ 常驻表快照同步（凭证类/日志类/病历类一律不动：那是审计快照）
UPDATE sys_employee            SET dept_name='五官与皮肤系统' WHERE dept_name='五官及皮肤科';
UPDATE sys_employee            SET dept_name='医技系统'       WHERE dept_name='医技科室';
UPDATE sys_employee            SET dept_name='药学系统'       WHERE dept_name='药剂科';
UPDATE sys_employee            SET dept_name='急诊系统'       WHERE dept_name='急危重症中心';
UPDATE sys_employee            SET dept_name='精神心理系统'   WHERE dept_name='精神心理科';
UPDATE sys_employee            SET dept_name='感染性疾病系统' WHERE dept_name='感染疾病科';
UPDATE sys_employee            SET dept_name='健康管理系统'   WHERE dept_name='预防保健与健康管理中心';
UPDATE sys_employee            SET dept_name='康复医学系统'   WHERE dept_name='康复医学中心';
UPDATE sys_employee            SET dept_name='重症医学科'     WHERE dept_name='重症医学科(ICU)';
UPDATE sys_employee            SET dept_name='特需体检中心'   WHERE dept_name='VIP体检中心';
UPDATE sys_employee            SET dept_name='体检科'         WHERE dept_name='普通体检科';

UPDATE biz_schedule            SET dept_name='五官与皮肤系统' WHERE dept_name='五官及皮肤科';
UPDATE biz_schedule            SET dept_name='医技系统'       WHERE dept_name='医技科室';
UPDATE biz_schedule            SET dept_name='药学系统'       WHERE dept_name='药剂科';
UPDATE biz_schedule            SET dept_name='急诊系统'       WHERE dept_name='急危重症中心';
UPDATE biz_schedule            SET dept_name='精神心理系统'   WHERE dept_name='精神心理科';
UPDATE biz_schedule            SET dept_name='感染性疾病系统' WHERE dept_name='感染疾病科';
UPDATE biz_schedule            SET dept_name='健康管理系统'   WHERE dept_name='预防保健与健康管理中心';
UPDATE biz_schedule            SET dept_name='康复医学系统'   WHERE dept_name='康复医学中心';
UPDATE biz_schedule            SET dept_name='重症医学科'     WHERE dept_name='重症医学科(ICU)';
UPDATE biz_schedule            SET dept_name='特需体检中心'   WHERE dept_name='VIP体检中心';
UPDATE biz_schedule            SET dept_name='体检科'         WHERE dept_name='普通体检科';

UPDATE biz_duty_roster         SET dept_name='五官与皮肤系统' WHERE dept_name='五官及皮肤科';
UPDATE biz_duty_roster         SET dept_name='医技系统'       WHERE dept_name='医技科室';
UPDATE biz_duty_roster         SET dept_name='药学系统'       WHERE dept_name='药剂科';
UPDATE biz_duty_roster         SET dept_name='急诊系统'       WHERE dept_name='急危重症中心';
UPDATE biz_duty_roster         SET dept_name='精神心理系统'   WHERE dept_name='精神心理科';
UPDATE biz_duty_roster         SET dept_name='感染性疾病系统' WHERE dept_name='感染疾病科';
UPDATE biz_duty_roster         SET dept_name='健康管理系统'   WHERE dept_name='预防保健与健康管理中心';
UPDATE biz_duty_roster         SET dept_name='康复医学系统'   WHERE dept_name='康复医学中心';
UPDATE biz_duty_roster         SET dept_name='重症医学科'     WHERE dept_name='重症医学科(ICU)';
UPDATE biz_duty_roster         SET dept_name='特需体检中心'   WHERE dept_name='VIP体检中心';
UPDATE biz_duty_roster         SET dept_name='体检科'         WHERE dept_name='普通体检科';

UPDATE biz_nurse_schedule_filing SET dept_name='五官与皮肤系统' WHERE dept_name='五官及皮肤科';
UPDATE biz_nurse_schedule_filing SET dept_name='医技系统'       WHERE dept_name='医技科室';
UPDATE biz_nurse_schedule_filing SET dept_name='药学系统'       WHERE dept_name='药剂科';
UPDATE biz_nurse_schedule_filing SET dept_name='急诊系统'       WHERE dept_name='急危重症中心';
UPDATE biz_nurse_schedule_filing SET dept_name='精神心理系统'   WHERE dept_name='精神心理科';
UPDATE biz_nurse_schedule_filing SET dept_name='感染性疾病系统' WHERE dept_name='感染疾病科';
UPDATE biz_nurse_schedule_filing SET dept_name='健康管理系统'   WHERE dept_name='预防保健与健康管理中心';
UPDATE biz_nurse_schedule_filing SET dept_name='康复医学系统'   WHERE dept_name='康复医学中心';
UPDATE biz_nurse_schedule_filing SET dept_name='重症医学科'     WHERE dept_name='重症医学科(ICU)';
UPDATE biz_nurse_schedule_filing SET dept_name='特需体检中心'   WHERE dept_name='VIP体检中心';
UPDATE biz_nurse_schedule_filing SET dept_name='体检科'         WHERE dept_name='普通体检科';

UPDATE sys_equipment           SET dept_name='五官与皮肤系统' WHERE dept_name='五官及皮肤科';
UPDATE sys_equipment           SET dept_name='医技系统'       WHERE dept_name='医技科室';
UPDATE sys_equipment           SET dept_name='药学系统'       WHERE dept_name='药剂科';
UPDATE sys_equipment           SET dept_name='急诊系统'       WHERE dept_name='急危重症中心';
UPDATE sys_equipment           SET dept_name='精神心理系统'   WHERE dept_name='精神心理科';
UPDATE sys_equipment           SET dept_name='感染性疾病系统' WHERE dept_name='感染疾病科';
UPDATE sys_equipment           SET dept_name='健康管理系统'   WHERE dept_name='预防保健与健康管理中心';
UPDATE sys_equipment           SET dept_name='康复医学系统'   WHERE dept_name='康复医学中心';
UPDATE sys_equipment           SET dept_name='重症医学科'     WHERE dept_name='重症医学科(ICU)';
UPDATE sys_equipment           SET dept_name='特需体检中心'   WHERE dept_name='VIP体检中心';
UPDATE sys_equipment           SET dept_name='体检科'         WHERE dept_name='普通体检科';

UPDATE biz_exam_device         SET dept_name='重症医学科'     WHERE dept_name='重症医学科(ICU)';
UPDATE biz_exam_device         SET dept_name='医技系统'       WHERE dept_name='医技科室';

UPDATE biz_iot_device          SET dept_name='医技系统'       WHERE dept_name='医技科室';
UPDATE biz_iot_device          SET dept_name='药学系统'       WHERE dept_name='药剂科';
UPDATE biz_iot_device          SET dept_name='急诊系统'       WHERE dept_name='急危重症中心';
UPDATE biz_iot_device          SET dept_name='重症医学科'     WHERE dept_name='重症医学科(ICU)';
UPDATE biz_iot_device          SET dept_name='感染性疾病系统' WHERE dept_name='感染疾病科';
UPDATE biz_iot_device          SET dept_name='康复医学系统'   WHERE dept_name='康复医学中心';

UPDATE sys_med_group           SET dept_name='五官与皮肤系统' WHERE dept_name='五官及皮肤科';
UPDATE sys_med_group           SET dept_name='精神心理系统'   WHERE dept_name='精神心理科';
UPDATE sys_med_group           SET dept_name='感染性疾病系统' WHERE dept_name='感染疾病科';
UPDATE sys_med_group           SET dept_name='重症医学科'     WHERE dept_name='重症医学科(ICU)';

UPDATE biz_robot_station       SET dept_name='药学系统'       WHERE dept_name='药剂科';
UPDATE biz_robot_station       SET dept_name='重症医学科'     WHERE dept_name='重症医学科(ICU)';

UPDATE biz_equipment_maintain_plan SET dept_name='医技系统'    WHERE dept_name='医技科室';
UPDATE biz_equipment_maintain_plan SET dept_name='重症医学科'  WHERE dept_name='重症医学科(ICU)';
UPDATE biz_equipment_maintain_plan SET dept_name='急诊系统'    WHERE dept_name='急危重症中心';
UPDATE biz_equipment_maintain_plan SET dept_name='精神心理系统' WHERE dept_name='精神心理科';

UPDATE biz_pathway             SET dept_name='重症医学科'     WHERE dept_name='重症医学科(ICU)';
UPDATE biz_pathway             SET dept_name='急诊系统'       WHERE dept_name='急危重症中心';
UPDATE biz_pathway             SET dept_name='感染性疾病系统' WHERE dept_name='感染疾病科';

UPDATE biz_attending_relation  SET dept_name='重症医学科'     WHERE dept_name='重症医学科(ICU)';
UPDATE biz_charge_nurse_relation SET dept_name='重症医学科'   WHERE dept_name='重症医学科(ICU)';
UPDATE biz_queue               SET dept_name='五官与皮肤系统' WHERE dept_name='五官及皮肤科';
UPDATE biz_appoint_info        SET dept_name='五官与皮肤系统' WHERE dept_name='五官及皮肤科';

-- ③ 人岗落点纠错（命名规范第 1 条：片区不是诊疗主体，住院护士不能挂在片区上）
-- 唐嘉瑞（住院护士）原挂 精神心理系统（片区，无床位/无护理单元），落回 精神科（19580064，20 床 13 护士）
UPDATE sys_employee      SET dept_id=19580064, dept_name='精神科', update_by='sql593', update_time=NOW() WHERE id=8999000000000095017 AND dept_id=19580063;
UPDATE sys_employee_post SET dept_id=19580064 WHERE employee_id=8999000000000095017 AND dept_id=19580063;

-- ④ 科室编码归段（命名规范第 7 条）：医疗美容科属诊疗科目 14（医疗美容），不占五官段 10000505
-- 582 已把它挂到外科系统，编码没跟着改；外科段 10000211 为空位（201–210、231、232 已用）
UPDATE sys_department SET dept_code='10000211', update_by='sql593', update_time=NOW() WHERE id=19580091 AND dept_code='10000505';

-- ⑤ 列注释口径补齐：字典 his_dept_type 有 6-急诊科室（增 295 加的），宿主列注释一直缺这一档
ALTER TABLE sys_department
  MODIFY COLUMN dept_type varchar(20) NOT NULL DEFAULT '' COMMENT '科室类型（1-门诊科室 2-医技科室 3-药房 4-住院科室 5-其他 6-急诊科室），多个类型逗号分隔';

-- 回查（执行后手工核）
-- SELECT id, dept_name, display_name FROM sys_department WHERE node_type='1' ORDER BY sort_order;
-- SELECT dept_name, COUNT(*) FROM sys_employee WHERE dept_name IN ('五官及皮肤科','医技科室','药剂科','急危重症中心','精神心理科','感染疾病科','预防保健与健康管理中心','康复医学中心','重症医学科(ICU)','VIP体检中心','普通体检科') GROUP BY dept_name;
