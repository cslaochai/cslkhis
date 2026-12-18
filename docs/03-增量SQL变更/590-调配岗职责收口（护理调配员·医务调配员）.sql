-- 590 调配岗职责收口（护理调配员 / 医务调配员）
-- 背景：两个调配岗原按「跨科室排班」口径授权，实际排班在科室、审核在科主任/护理部/门诊办；
--       且两角色都挂着「员工管理-新增」（可建任何员工档案），越界到人事建档。
-- 口径：只改职责文字与角色授权，不动人数、不动 role_code、后端按 role_code 判权故零代码改动。
-- 保留清单见脚本 workspace/_seed_590_dispatch_scope.mjs（可重复执行收敛）。

-- 1) 护理调配员(34/10044)：留 门户/工作台/组织与资源/员工管理/护理排班(只读)/员工排班(只读)/排班总览/排班值守中心/工作流-待办/统一待办
UPDATE sys_role SET remark='护理人力调配岗：负责护士岗位归属与生效日期维护、机动护士库调拨、跨科支援审批；可查看全院护理排班与岗位出勤用于调人，但不排班、不审核（排班归病区护士长，审核归科主任/护理部），不改科室编制。', update_by='sql590', update_time=NOW() WHERE id=34 AND role_code='10044';

-- 2) 医务调配员(35/10045)：留 门户/工作台/组织与资源/员工管理/急诊排班(只读)/排班总览/排班值守中心/工作流-待办/统一待办
UPDATE sys_role SET remark='医务人力调配岗：负责医师岗位归属与生效日期维护、急诊值班备案；可查看急诊排班与排班总览，但不排门诊班（归门诊办）、不排急诊班（归急诊科）、不审核，不改科室编制。', update_by='sql590', update_time=NOW() WHERE id=35 AND role_code='10045';

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time)
  SELECT 9223000000000556012, 34, 331, 'sql590', NOW(), 'sql590', NOW() FROM DUAL
  WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id=34 AND menu_id=331);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time)
  SELECT 9223000000000556013, 34, 2935, 'sql590', NOW(), 'sql590', NOW() FROM DUAL
  WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id=34 AND menu_id=2935);
