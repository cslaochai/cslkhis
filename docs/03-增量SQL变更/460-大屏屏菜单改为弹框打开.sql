-- 460 大屏屏菜单改为弹框打开（不跳路由）
-- sys_menu 新增 open_type：1-页签跳转 2-弹框打开；只对「监控大屏」下的屏置 2，其余菜单默认 1 不受影响。

ALTER TABLE sys_menu ADD COLUMN open_type tinyint NOT NULL DEFAULT 1 COMMENT '打开方式（1-页签 2-弹框）' AFTER is_cache;

UPDATE sys_menu SET open_type = 2, update_time = NOW(), update_by = 'admin', update_by_id = 1
WHERE parent_id = 3770000000000000101;

-- 执行后清 Redis his:perm:*。
