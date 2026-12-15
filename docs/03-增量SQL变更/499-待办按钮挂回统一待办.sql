-- 499-待办按钮挂回「统一待办」（工作流待办处理 / 消息处理）
-- 问题：29642（workflow:task:handle）与 2001（portal:messages:edit）两个按钮节点都挂在
--       102「消息中心」下，而 102 已 is_visible=0（/messages 已重定向到 /todos）。
--       /system/menu/userMenus 的 SQL 过滤 `m.is_visible = 1`，父节点被隐藏后这两个按钮
--       进不了菜单树 → 前端 hasPermission('workflow:task:handle') 恒为 false →
--       统一待办根本不拉流程任务（流程审批人看不到待办，单据永远批不掉）；
--       hasPermission('portal:messages:edit') 同样为 false → 消息待办的处理按钮也不出现。
-- 修法：两个按钮的父节点改挂 29654「统一待办」，并恢复 is_visible=1（按钮节点不渲染成菜单项，
--       前端侧栏按 menu_type=3 过滤）。
-- 影响：workflow:task:handle 已授 42 个角色、portal:messages:edit 已授 32 个角色，均按既有授权生效，
--       不新增任何角色授权。

UPDATE sys_menu SET parent_id = 29654, is_visible = 1 WHERE id IN (2001, 29642);

-- 回查
-- SELECT id, menu_name, parent_id, is_visible, permission FROM sys_menu WHERE id IN (2001, 29642);