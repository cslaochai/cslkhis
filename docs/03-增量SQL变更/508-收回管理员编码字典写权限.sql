-- ----------------------------
-- 508 收回系统管理员与信息科管理员的编码字典写权限（只留查看）
--
-- 背景：506/507 让 role 1、33 拿到了 1141 新增/修改、1142 删除。这两类都是内部账号，日常不该改标准编码：
--       ICD-10 与 ICD-9-CM-3 是国家级标准，改错一条会连带病案首页、DRG 分组与医保上传，错的人自己看不出来。
--       维护责任归病案室编码员 14（唯一可写），其余角色一律只读。
-- 影响：role 1、33 仍保留 1140 查看；后端 @PreAuthorize 与前端 v-perm 同时失效这两个按钮。
--
-- 幂等：按 role_id + menu_id 物理删（sys_role_menu 无 del_flag，软删会留残行），重复跑无副作用。
-- 跑完回查：
--   SELECT role_id, menu_id FROM sys_role_menu WHERE menu_id IN (1140,1141,1142) ORDER BY role_id, menu_id;
-- 授权变更后清权限缓存（his:perm:role:*）。
-- ----------------------------
SET NAMES utf8mb4;

DELETE FROM `sys_role_menu`
WHERE `role_id` IN (1, 33)
  AND `menu_id` IN (1141, 1142);
