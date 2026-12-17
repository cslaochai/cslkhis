-- 558-患者主索引收口（下线 360 视图菜单 / 补 merge_status 索引）
-- 背景：
--   1) 「患者 360 视图」(703) 与「患者主索引」(702) 并列挂在患者中心(700) 下，入口重复，
--      按使用方要求下线该菜单项。页面与路由 /cdr 保留 —— 工作台快捷动作「患者 360」仍跳这里，
--      只是侧边栏不再出现第二个入口。
--   2) 患者主索引的列表与查重都按 merge_status + del_flag 过滤，biz_patient 上没有这条索引，
--      27.8 万行每次全表扫、ORDER BY id DESC 也用不上覆盖，翻页与首屏明显卡。
--
-- 幂等：DML 可重复执行；ALTER 若索引已存在会报 1061 Duplicate key name，先查
--       SHOW INDEX FROM biz_patient WHERE Key_name = 'idx_merge_status' 再决定跑不跑。
-- 执行后必须清权限缓存：redis-cli -h 192.168.88.132 -a 123456 DEL his:perm:role:10012（及各角色码）

START TRANSACTION;

-- 1) 清掉 703 的角色授权（物理删：授权表没有留档价值）
DELETE FROM sys_role_menu WHERE menu_id = 703;

-- 2) 菜单逻辑删：保留行以便回滚，前端按 del_flag/status 过滤后不再出现
UPDATE sys_menu SET del_flag = 1, status = 0 WHERE id = 703 AND del_flag = 0;

COMMIT;

-- 3) 列表/查重过滤 + 翻页排序的联合索引（DDL 隐式提交，单独跑）
ALTER TABLE biz_patient ADD KEY idx_merge_status (merge_status, del_flag, id);

-- 回查 1：703 已下线
-- SELECT id, menu_name, status, del_flag FROM sys_menu WHERE id = 703;
-- 回查 2：无残留授权
-- SELECT COUNT(*) FROM sys_role_menu WHERE menu_id = 703;
-- 回查 3：索引在
-- SHOW INDEX FROM biz_patient WHERE Key_name = 'idx_merge_status';
