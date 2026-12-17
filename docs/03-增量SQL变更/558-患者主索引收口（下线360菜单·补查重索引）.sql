-- 558-患者主索引收口（下线 360 视图菜单 / 补查重与翻页索引）
-- 背景：
--   1) 「患者 360 视图」(703) 与「患者主索引」(702) 并列挂在患者中心(700) 下，入口重复，
--      按使用方要求下线该菜单项。页面与路由 /cdr 保留 —— 工作台快捷动作「患者 360」仍跳这里，
--      只是侧边栏不再出现第二个入口。
--   2) 患者主索引的列表与查重都按 merge_status + del_flag 过滤，biz_patient 上只有
--      「单列」索引（id_card / phone / patient_name），过滤条件不在索引里 → 每条都要回表。
--      实测 27.8 万行：旧查重 SQL 7.4 秒、概览 1.1 秒。补四组复合索引后
--      查重 0.44 秒、列表 COUNT 0.08 秒、概览 0.88 秒。
--
-- 幂等：DML 可重复执行；ADD KEY 若索引已在会报 1061 Duplicate key name，
--       执行前先 SHOW INDEX FROM biz_patient 看 Key_name 是否已存在。
-- 执行后清权限缓存：redis-cli -h 192.168.88.132 -a 123456 --no-auth-warning DEL his:perm:role:10012 等各角色码。

START TRANSACTION;

-- 1) 清掉 703 的角色授权（授权表没有留档价值，物理删）
DELETE FROM sys_role_menu WHERE menu_id = 703;

-- 2) 菜单逻辑删：保留行便于回滚，前端按 del_flag/status 过滤后不再出现
UPDATE sys_menu SET del_flag = 1, status = 0 WHERE id = 703 AND del_flag = 0;

COMMIT;

-- 3) 复合索引（DDL 隐式提交，单独跑）
--    列表：WHERE merge_status/del_flag + ORDER BY id DESC
ALTER TABLE biz_patient ADD KEY idx_merge_status (merge_status, del_flag, id);
--    查重①：身份证重复组
ALTER TABLE biz_patient ADD KEY idx_merge_idcard (merge_status, del_flag, id_card);
--    查重②：手机号重复组
ALTER TABLE biz_patient ADD KEY idx_merge_phone (merge_status, del_flag, phone);
--    查重③：姓名+性别+生日重复组
ALTER TABLE biz_patient ADD KEY idx_merge_ngb (merge_status, del_flag, patient_name, gender, birth_date);

-- 回查 1：703 已下线
-- SELECT id, menu_name, status, del_flag FROM sys_menu WHERE id = 703;
-- 回查 2：无残留授权
-- SELECT COUNT(*) FROM sys_role_menu WHERE menu_id = 703;
-- 回查 3：四个索引都在
-- SELECT DISTINCT Key_name FROM information_schema.STATISTICS
--  WHERE TABLE_SCHEMA='hn_biz_his' AND TABLE_NAME='biz_patient' AND Key_name LIKE 'idx_merge%';
