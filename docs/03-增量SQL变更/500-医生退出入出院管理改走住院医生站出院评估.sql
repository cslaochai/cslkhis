-- 500 医生退出「入出院管理」，出院评估改走「住院医生站」
-- 正规分工：住院处/病区护士站办入出院手续；医生在住院医生站签出院评估、写出院记录、开诊断证明。
-- 只删页面 301，保留 2016 修改按钮：出院证明/出院办理写接口仍按 ipd:inpatient:edit 收口，
-- 删 2016 会让医生开诊断证明直接 403。

DELETE rm
FROM `sys_role_menu` rm
         JOIN `sys_menu` m ON m.id = rm.menu_id
WHERE rm.role_id = 2
  AND m.id = 301;

-- 回查：医生应保留 302（住院医生站）与 2016（ipd:inpatient:edit），不再有 301。
-- SELECT m.id, m.menu_name, m.permission
-- FROM sys_role_menu rm
--          JOIN sys_menu m ON m.id = rm.menu_id
-- WHERE rm.role_id = 2
--   AND m.id IN (301, 302, 2016, 2017, 2018)
-- ORDER BY m.id;