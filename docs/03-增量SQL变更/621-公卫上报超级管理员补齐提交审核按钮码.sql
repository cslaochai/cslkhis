-- 621 公卫上报：超级管理员补齐「提交 / 审核」两个按钮码
--
-- 背景：公卫上报页的 list 码（618）授给了超管（role 1）与公卫科（role 22），
--       但「提交」（2640）与「审核」（2641）只授给了公卫科。超管登录演示时
--       新建上报、审核、慢病发现批量生成都是 403，页面按钮又因 v-perm 不显示，
--       看起来像"功能没做"，实际是权限没授。
-- 本次新增的 /charge/publicHealth/batchSubmitCandidate 用 emr:publicHealth:add，同一个码一并补齐。
--
-- 幂等：按 (role_id, menu_id) 判断，重放不产生重复行。

SET NAMES utf8mb4;

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9000000000000006201, 1, 2640, 'admin', NOW(), 'admin', NOW(), 1, 1
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 1 AND menu_id = 2640);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9000000000000006202, 1, 2641, 'admin', NOW(), 'admin', NOW(), 1, 1
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 1 AND menu_id = 2641);
