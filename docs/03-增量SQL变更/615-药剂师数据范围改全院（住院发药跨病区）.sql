-- 615-药剂师数据范围改全院（住院发药跨病区）
-- 背景：药剂师(10016) remark 写明「负责门急诊与住院发药」，但 data_scope=3（本部门）只覆盖药剂科下属药房，
-- 给病区/ICU 住院患者发出院带药时被 DeptScopeServiceImpl 挡回「该数据所属科室不在当前岗位的数据范围内」，
-- 结果是带药单开得出来、发不出去（仿真里每例转出患者都卡在这一步）。
-- 口径：发药是药房对全院病区的调剂量动作，与收费员(10015, scope=1)同理，按全院数据范围收口。
-- 幂等：只改仍是 3 的行，重复执行不再动。
SET NAMES utf8mb4;
START TRANSACTION;

UPDATE `sys_role`
SET `data_scope` = 1,
    `remark`     = '药房调剂岗：负责门急诊与住院发药、摆药、静配、盘点与药品追溯；麻精药品按专册双人管理。住院发药覆盖全院病区，数据范围为全院。',
    `update_by`  = 'sql615',
    `update_time` = '2026-12-21 13:40:00'
WHERE `role_code` = '10016'
  AND `data_scope` = 3;

COMMIT;
