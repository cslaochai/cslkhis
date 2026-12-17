-- =====================================================================
-- 532 员工类型字典纠错 + 员工档案错位数据修正 + 身份证号口径
-- 背景：页面上「员工类型」下拉显示的是医士/医师/药士/药师/护士/护师 —— 这是职称词，
-- 不是员工类型。sys_employee.emp_type 的真实口径是 1-医生 2-护士 3-收费员 4-药剂师
-- 5-管理员 6-其他（见 01-系统基础 DDL 列注释、EmployeeUpsertDTO、his_emp_type_note 字典）。
-- 文案错位两档的直接后果：档案标 2（护士）的人在页面上显示「医师」，标 1（医生）的显示「医士」，
-- 于是看到「员工类型=医师、职称=主管护师」这种对不上的组合。
-- 本脚本只改文案，不动任何码值：码值是全库员工的分型事实，改码值等于把所有人重新分科。
-- =====================================================================

-- 1) 员工类型文案归位（1-医生 2-护士 3-收费员 4-药剂师 5-管理员 6-其他）
UPDATE sys_dict_data
SET dict_label = CASE dict_value
                     WHEN '1' THEN '医生'
                     WHEN '2' THEN '护士'
                     WHEN '3' THEN '收费员'
                     WHEN '4' THEN '药剂师'
                     WHEN '5' THEN '管理员'
                     WHEN '6' THEN '其他'
    END,
    update_time = NOW(),
    update_by = 'admin'
WHERE dict_type = 'emp_type'
  AND del_flag = 0
  AND dict_label <> CASE dict_value
                        WHEN '1' THEN '医生'
                        WHEN '2' THEN '护士'
                        WHEN '3' THEN '收费员'
                        WHEN '4' THEN '药剂师'
                        WHEN '5' THEN '管理员'
                        WHEN '6' THEN '其他'
    END;

-- 2) 职称系列与员工类型错位（医/护/药三类必须同系列，行政类不限）
-- 2.1 超级管理员：档案标「医生」，职称却是副主任药师（302）—— 系统管理员账号按管理员归位
UPDATE sys_employee
SET emp_type = 5,
    update_time = NOW()
WHERE id = 1
  AND del_flag = 0
  AND emp_type = 1
  AND title = '302';

-- 2.2 护理部排班审核（E618001）：档案标「护士」，职称是主管技师（204）→ 主管护师（203）
UPDATE sys_employee
SET title = '203',
    update_time = NOW()
WHERE emp_code = 'E618001'
  AND del_flag = 0
  AND emp_type = 2
  AND title = '204';

-- 3) 护士被写成「临床医师（31）」岗（急诊科 7 人，由仿真系统造人脚本未带职位导致）
UPDATE sys_employee
SET position = '15',
    update_time = NOW()
WHERE del_flag = 0
  AND emp_type = 2
  AND position = '31';

-- 4) 职位存的是自由文本（不在 hospital_position 字典里，页面翻译成空白）——就近归到「行政干事（24）」
UPDATE sys_employee
SET position = '24',
    update_time = NOW()
WHERE del_flag = 0
  AND position IN ('排班员', '门诊办专员', '护理部排班审核', '护理人力调配');

-- 5) 身份证号是员工档案的身份锚点：接口与表单已改为必填（新增必填、编辑不许清空），
--    列这里只补口径说明，不落 NOT NULL —— 存量空值由一次性补录脚本处理完再谈约束，
--    否则任何一台环境跑这个脚本都会因历史行被卡住。
ALTER TABLE sys_employee
    MODIFY COLUMN id_card varchar(18) NULL COMMENT '身份证号（必填，18 位；新增必填、编辑不许清空）';

-- 6) 回查（应全部为 0）
-- SELECT COUNT(*) AS dict_still_wrong FROM sys_dict_data
--  WHERE dict_type = 'emp_type' AND del_flag = 0
--    AND dict_label <> CASE dict_value WHEN '1' THEN '医生' WHEN '2' THEN '护士' WHEN '3' THEN '收费员'
--        WHEN '4' THEN '药剂师' WHEN '5' THEN '管理员' WHEN '6' THEN '其他' END;
-- SELECT COUNT(*) AS nurse_with_doctor_position FROM sys_employee
--  WHERE del_flag = 0 AND emp_type = 2 AND position = '31';
-- SELECT COUNT(*) AS title_series_conflict FROM sys_employee
--  WHERE del_flag = 0 AND title IS NOT NULL AND title <> '' AND (
--        (emp_type = 1 AND CAST(title AS UNSIGNED) IN (103,104,105,106,202,203,302,303,402,403))
--     OR (emp_type = 2 AND CAST(title AS UNSIGNED) IN (101,102,103,104,201,202,301,302,401,402,204,304,404))
--     OR (emp_type = 4 AND CAST(title AS UNSIGNED) IN (101,102,105,106,201,203,301,303,401,403)));
