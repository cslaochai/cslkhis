-- 460 回滚：撤掉 open_type 列（该列仅本功能使用）
UPDATE sys_menu SET open_type = 1 WHERE parent_id = 3770000000000000101;
ALTER TABLE sys_menu DROP COLUMN open_type;
