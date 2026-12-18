-- 583-护理调配员权限收口（撤排班菜单·档案写与岗位调配分权）
-- 背景：34 护理调配员（role_code 10044）当前授了 803 员工管理 + 2118 员工管理-新增、2945 排班值守中心目录
--       及其下 2938 排班总览 / 331 护理排班（含 2650~2652）/ 2935 员工排班（含 29351~29353、29603）。
--       两个越岗点：
--   1) 岗位调配（EmployeePostEdit）复用 org:employee:add，等于「能调配 = 能新增员工」，
--      调配员因此在员工管理页看到「新增员工」「编辑」「签名笔迹」三个档案写入口；
--   2) 排班总览/护理排班/员工排班是排班员(28)/护士长(10)/护理部(29)/科护士长(30) 的编制与审核视角，
--      调配员只按需把人调到岗，不排班、不审班。
-- 口径：
--   ① 岗位调配独立成按钮码 org:employee:post（8934000000000000001，挂 803，is_visible=0 不上侧栏）；
--      前端 EmployeeView「岗位调配」入口、EmployeePostEdit 保存、后端 EmployeeController#postsUpsert 同步换码；
--   ② 34 保留：门户 100/101、组织与资源 800、员工管理 803 + 岗位调配码、统一待办 29654、工作流待办处理 29642；
--   ③ 34 收回：2118（连带档案编辑/签名笔迹入口）、2945 目录与 2938/331/2935 三页及 2650/2651/2652/29351/29352/29353/29603 按钮；
--   ④ 35 医务调配员只补新码 org:employee:post（门诊排班 804/急诊排班 29611 与 2118 本次不动，等单独拍板）。
-- 影响：sys_menu +1 行；sys_role_menu +2 行（34/35 各一）、-12 行（role 34）；sys_role 34 备注同步。
-- 执行后清权限缓存：his:perm:role:*（TTL 10 分钟），调配员账号重登。
-- 注意：sys_menu 三道键判重（id / menu_key / permission），dev 库多会话共用，跑完按文末回查。

SET NAMES utf8mb4;

START TRANSACTION;

-- ① 新按钮码：员工管理-岗位调配
INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`,
                        `menu_key`, `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`,
                        `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`,
                        `create_by_id`, `update_by_id`)
SELECT 8934000000000000001, '员工管理-岗位调配', 803, 2, 3, NULL, NULL,
       'org.employee:post', NULL, 'org:employee:post', 0, 1, 1, 0, 1,
       'sql583', NOW(), 'sql583', NOW(), 0, '岗位调配（角色×科室）保存：只改岗位归属与生效日期，不含档案新增/编辑/删除',
       1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1
                  FROM sys_menu x
                  WHERE x.id = 8934000000000000001
                     OR x.menu_key = 'org.employee:post'
                     OR x.permission = 'org:employee:post');

-- ② 原持 org:employee:add 的调配员角色（34/35）补授新码
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`,
                             `create_by_id`, `update_by_id`)
SELECT 8934000000000010000 + h.role_id, h.role_id, 8934000000000000001,
       'sql583', NOW(), 'sql583', NOW(), 1, 1
FROM (SELECT DISTINCT rm.role_id FROM sys_role_menu rm WHERE rm.menu_id = 2118) h
WHERE NOT EXISTS (SELECT 1
                  FROM sys_role_menu x
                  WHERE x.role_id = h.role_id
                    AND x.menu_id = 8934000000000000001);

-- ③ 护理调配员(34)：收回档案写入口 + 整个排班值守中心
DELETE
FROM sys_role_menu
WHERE role_id = 34
  AND menu_id IN (
    2118,                     -- 员工管理-新增（档案新增/编辑/签名笔迹共用此码）
    2945,                     -- 排班值守中心（目录，34 下已无保留子页）
    2938,                     -- 排班总览
    331, 2650, 2651, 2652,    -- 护理排班 + 排班维护/人力标准/删除排班行
    2935, 29351, 29352, 29353, -- 员工排班 + 岗位出勤新增/修改/删除（含换班、进入调班）
    29603                     -- 员工排班-审核发布
  );

-- ④ 角色备注同步
UPDATE sys_role
SET remark = '护理人力调配岗：按需把在册护士调配到岗（岗位归属与生效日期维护，org:employee:post）；不新增/编辑员工档案、不做排班与排班审核、不看排班总览，不改变科室编制。',
    update_by = 'sql583',
    update_time = NOW()
WHERE id = 34;

COMMIT;

-- 回查
-- SELECT r.id, r.role_name, m.id, m.menu_name, m.permission
-- FROM sys_role_menu rm JOIN sys_role r ON r.id = rm.role_id JOIN sys_menu m ON m.id = rm.menu_id
-- WHERE r.id IN (34, 35) ORDER BY r.id, m.id;
-- 期望：
--   role 34 = 100 / 101 / 800 / 803 / 8934000000000000001 / 29654 / 29642，共 7 行；
--             不含 2118 / 2945 / 2938 / 331 / 2650~2652 / 2935 / 29351~29353 / 29603；
--   role 35 比原 18 行多 8934000000000000001（其余不动）。
-- SELECT id, menu_key, permission, is_visible FROM sys_menu WHERE id = 8934000000000000001;
-- 期望：org.employee:post / org:employee:post / 0。
