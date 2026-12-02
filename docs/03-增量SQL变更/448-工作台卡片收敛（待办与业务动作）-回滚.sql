-- ============================================================================
-- 448 回滚：恢复工作台卡片注册表与角色勾选
--
-- 卡片状态可直接 UPDATE 回退；角色勾选（134 行）没有备份表，回滚靠重放铺底文件，
-- 因此本脚本只清掉 448 新增/改写的行，重放命令见末尾。
-- ============================================================================
SET NAMES utf8mb4;
START TRANSACTION;

-- 卡片注册表回退
UPDATE sys_workbench_widget SET widget_name = '我的待办', default_span = 24, sort_order = 10,
       remark = NULL
 WHERE widget_code = 'myTodo' AND del_flag = 0;

UPDATE sys_workbench_widget SET status = 1, remark = NULL
 WHERE widget_code IN ('myNotice', 'quickEntry', 'hospitalToday', 'deptVisitRank', 'weekVisitTrend')
   AND del_flag = 0;

UPDATE sys_workbench_widget SET widget_name = '我的今日诊疗', permission = 'opd:doctorWorkstation:list',
       default_span = 24, sort_order = 50, remark = NULL
 WHERE widget_code = 'myClinicalToday' AND del_flag = 0;

UPDATE sys_workbench_widget SET widget_name = '病区今日概况', permission = 'ipd:nurse:list',
       default_span = 24, sort_order = 60, remark = NULL
 WHERE widget_code = 'wardNursingToday' AND del_flag = 0;

-- 快捷动作卡：sys_workbench_widget 的唯一键 uk_workbench_widget_code 不含 del_flag，必须物理删
DELETE FROM sys_workbench_role WHERE widget_id = 1041;
DELETE FROM sys_workbench_widget WHERE widget_code = 'quickAction';

-- 角色勾选：先清 448 重插的部分
DELETE FROM sys_workbench_role
 WHERE role_id IN (SELECT id FROM sys_role
                    WHERE del_flag = 0
                      AND role_code IN ('10012','10013','10014','10015','10016','10017','10018','10019',
                                        '10020','10021','10022','10023','10024','10025','10026','10027',
                                        '10028','10029'));

COMMIT;

-- 重放铺底（134 行）：
--   source docs/02-铺底基础数据/22-互联网医院·随访·满意度·消息与工作台/sys_workbench_role.sql
-- 再清一次权限缓存：redis-cli -h 192.168.88.132 -a 123456 --scan --pattern 'his:perm:role:*' | xargs -r redis-cli DEL
