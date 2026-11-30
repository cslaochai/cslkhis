-- 436 回滚：撤回管理员 DRG/DIP 批量模拟权限

DELETE FROM sys_role_menu WHERE role_id = 1 AND menu_id IN (9072, 9074);
