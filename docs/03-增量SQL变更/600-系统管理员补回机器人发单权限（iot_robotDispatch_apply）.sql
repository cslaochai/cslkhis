-- 600 系统管理员补回机器人发单权限（iot:robotDispatch:apply）
-- 背景：557 号把管理员的业务写按钮整体收回（只留只读 + 系统管理），机器人「添加配送」在管理员抽屉里直接消失。
--       用户口径：管理员点顶栏机器人图标也要能在抽屉里发单。
-- 影响：role 1 只多一个按钮码（4210000000000000102 调度-新建派单），列表可见范围（iot:robotDispatch:list）不变；
--       派车/取消仍归业务调度页，不补。
-- 执行后：管理员重新登录（权限随登录下发）即出现「添加配送」。

INSERT INTO sys_role_menu
    (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 2134000000000000102, 1, 4210000000000000102, '系统管理员', NOW(), '系统管理员', NOW(), 1, 1
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM sys_role_menu WHERE role_id = 1 AND menu_id = 4210000000000000102
);
