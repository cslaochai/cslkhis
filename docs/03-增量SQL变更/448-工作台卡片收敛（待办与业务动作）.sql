-- ============================================================================
-- 448 工作台卡片收敛：38 张注册表 → 4 张（待办 / 我的诊疗 / 我的病区 / 快捷业务动作）
--
-- 依据 docs/00-开发文档/108-监控大屏与门户工作台收敛-实现计划.md
--
-- 1. 下线的卡：全院统计（今日全院概况 / 科室就诊量排行 / 七日到诊趋势）→ 迁 BI 驾驶舱；
--    最新消息 → 并入统一待办（sql/333-334 已把消息中心并入待办，mode=notice 的那张是重复入口）；
--    常用入口 → 它就是菜单树平铺，工作台不该再复制一份导航。
-- 2. 上线的卡：myClinicalToday / wardNursingToday 摘掉 report:stats:list 权限（原先只有 17/18 能看，
--    而这两张本来就是"按当前登录人算自己的数"，医生/护士看不到等于白配）；quickAction 纯前端卡，permission 置 NULL。
-- 3. 角色勾选整体重建：sys_workbench_role 的唯一键 uk_workbench_role_widget 不含 del_flag，
--    这里按 AGENTS.md 的口径物理删后重插（软删会占住唯一键，后续 upsert 必 Duplicate entry）。
-- 4. 1011–1040 三十张占位卡（status=0，从未上线）保持原样：配置页 selectAllWidgetsForRole 已按 status=1 过滤，
--    留着只占注册表空间，删了回滚就得整段重放，两害相权不动。
--
-- 跑完必须：
--   SELECT widget_code, widget_name, status, default_span, permission FROM sys_workbench_widget WHERE status = 1;
--   SELECT r.role_code, COUNT(*) FROM sys_workbench_role x JOIN sys_role r ON r.id = x.role_id
--    WHERE x.del_flag = 0 GROUP BY r.role_code ORDER BY r.role_code;
--   redis 清 his:perm:role:*（TTL 10 分钟，权限缓存里可能还压着旧卡片的 permission 判定）
-- ============================================================================
SET NAMES utf8mb4;
START TRANSACTION;

-- ---------- 1. 卡片注册表 ----------
UPDATE sys_workbench_widget
   SET widget_name = '我的待办',
       default_span = 12,
       sort_order = 10
 WHERE widget_code = 'myTodo' AND del_flag = 0;

UPDATE sys_workbench_widget
   SET status = 0,
       remark = '已下线（448）：消息已并入统一待办，工作台不再单开一张只读通知卡'
 WHERE widget_code = 'myNotice' AND del_flag = 0;

UPDATE sys_workbench_widget
   SET status = 0,
       remark = '已下线（448）：常用入口就是菜单树平铺，工作台改由 quickAction 提供业务动作'
 WHERE widget_code = 'quickEntry' AND del_flag = 0;

UPDATE sys_workbench_widget
   SET status = 0,
       remark = '已下线（448）：全院统计归 BI 驾驶舱，工作台只放与本人相关的数'
 WHERE widget_code IN ('hospitalToday', 'deptVisitRank', 'weekVisitTrend') AND del_flag = 0;

UPDATE sys_workbench_widget
   SET widget_name = '我的诊疗',
       permission = NULL,
       default_span = 12,
       sort_order = 20,
       status = 1,
       remark = '医生侧：自己的排班/候诊/住院患者/待校对与待会诊，数字可点进对应工作站'
 WHERE widget_code = 'myClinicalToday' AND del_flag = 0;

UPDATE sys_workbench_widget
   SET widget_name = '我的病区',
       permission = NULL,
       default_span = 12,
       sort_order = 30,
       status = 1,
       remark = '护士侧：本病区在院/占用床位/今日入出院/待执行医嘱，数字可点进床位图与护士站'
 WHERE widget_code = 'wardNursingToday' AND del_flag = 0;

-- 快捷业务动作：没有后端取数（动作清单在前端 lib/workbench-widgets.js 的 QUICK_ACTIONS，按权限过滤），
-- 因此 api_key 留空、permission 置 NULL；area=entry 让漏配角色走 selectFallbackWidgets 时也能拿到。
INSERT INTO sys_workbench_widget
    (id, widget_code, widget_name, area, api_key, permission, default_span, sort_order, status, remark,
     create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 1041, 'quickAction', '快捷业务动作', 'entry', '', NULL, 24, 40, 1,
       '挂号/接诊/分诊/办理入院/护理记录/收费六个动作，按当前岗位权限出前三个',
       'admin', NOW(), 'admin', NOW(), 0, 1, 1
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_workbench_widget WHERE widget_code = 'quickAction');

-- ---------- 2. 角色勾选重建（物理删后重插，避开不含 del_flag 的唯一键） ----------
DELETE FROM sys_workbench_role
 WHERE role_id IN (SELECT id FROM sys_role
                    WHERE del_flag = 0
                      AND role_code IN ('10012','10013','10014','10015','10016','10017','10018','10019',
                                        '10020','10021','10022','10023','10024','10025','10026','10027',
                                        '10028','10029'));

-- 待办：19 个已配角色人手一张（它是工作台的主语）
INSERT INTO sys_workbench_role
    (id, role_id, widget_id, sort_order, visible, landing_scope, remark,
     create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 448000000 + ROW_NUMBER() OVER (ORDER BY r.id), r.id, 1001, 10, 1,
       CASE WHEN r.role_code = '10012' THEN 1 ELSE 0 END, '448 收敛：我的待办',
       'admin', NOW(), 'admin', NOW(), 0, 1, 1
  FROM sys_role r
 WHERE r.del_flag = 0
   AND r.role_code IN ('10012','10013','10014','10015','10016','10017','10018','10019',
                       '10020','10021','10022','10023','10024','10025','10026','10027','10028','10029');

-- 我的诊疗：管理员 + 医生 + 急诊医生
INSERT INTO sys_workbench_role
    (id, role_id, widget_id, sort_order, visible, landing_scope, remark,
     create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 448000100 + ROW_NUMBER() OVER (ORDER BY r.id), r.id, 1007, 20, 1, 0, '448 收敛：我的诊疗',
       'admin', NOW(), 'admin', NOW(), 0, 1, 1
  FROM sys_role r
 WHERE r.del_flag = 0 AND r.role_code IN ('10012','10013','10019');

-- 我的病区：管理员 + 护士 + 门诊分诊护士 + 护士长
INSERT INTO sys_workbench_role
    (id, role_id, widget_id, sort_order, visible, landing_scope, remark,
     create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 448000200 + ROW_NUMBER() OVER (ORDER BY r.id), r.id, 1008, 30, 1, 0, '448 收敛：我的病区',
       'admin', NOW(), 'admin', NOW(), 0, 1, 1
  FROM sys_role r
 WHERE r.del_flag = 0 AND r.role_code IN ('10012','10014','10020','10021');

-- 快捷业务动作：19 个已配角色全给（动作本身按按钮权限过滤，没权限就落到待办/患者360）
INSERT INTO sys_workbench_role
    (id, role_id, widget_id, sort_order, visible, landing_scope, remark,
     create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT 448000300 + ROW_NUMBER() OVER (ORDER BY r.id), r.id, 1041, 40, 1, 0, '448 收敛：快捷业务动作',
       'admin', NOW(), 'admin', NOW(), 0, 1, 1
  FROM sys_role r
 WHERE r.del_flag = 0
   AND r.role_code IN ('10012','10013','10014','10015','10016','10017','10018','10019',
                       '10020','10021','10022','10023','10024','10025','10026','10027','10028','10029');

COMMIT;
