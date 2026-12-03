-- =============================================================================
-- 458 回滚：体检套餐定价审核状态机
-- 说明：授权与菜单节点物理删；审核列默认保留（代码已依赖列名，删列会让服务起不来），
--       只有确认代码一并回退时才执行最后的 DROP COLUMN 段。
-- =============================================================================

-- 1) 摘授权（按 id 精确删，避免误伤同期他人占用的相邻 id）
DELETE FROM sys_role_menu
WHERE id IN (9210000000000012003, 9210000000000012004, 9210000000000012005, 9210000000000012006);

-- 兜底：按「角色 + 菜单」再删一遍（防 id 被别处改写）
DELETE FROM sys_role_menu WHERE role_id = 40 AND menu_id = 9210000000000012001;
DELETE FROM sys_role_menu WHERE role_id = 26
  AND menu_id IN (700, 2930, 9210000000000012002);

-- 2) 删菜单按钮节点
DELETE FROM sys_menu
WHERE id IN (9210000000000012001, 9210000000000012002)
   OR permission IN ('checkup:package:submit', 'checkup:package:approve');

-- 3) 状态回滚：全部回到「已生效」，与 458 之前的行为一致
UPDATE sys_checkup_package SET review_status = 2 WHERE del_flag = 0;

-- 4) 仅代码回退后执行：删审核列
-- SET @ddl = (SELECT IF(COUNT(*) > 0, 'ALTER TABLE sys_checkup_package DROP COLUMN `review_status`', 'DO 0')
--   FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='sys_checkup_package' AND COLUMN_NAME='review_status');
-- PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
-- （其余五列同样逐列判重删除：submit_by / submit_time / approve_by / approve_time / approve_opinion）

-- 5) 清缓存：Redis DEL his:perm:role:*
