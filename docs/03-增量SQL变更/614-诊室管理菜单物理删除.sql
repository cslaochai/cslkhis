-- 614 诊室管理菜单物理删除（改 613 的 is_visible=0）
-- 用户口径：侧栏不要再出现「诊室管理」，直接删掉这一行，不靠隐藏。
-- 连带两处必须一起动，否则删完门诊办连新增/删除诊室都做不了：
--   ① 按钮码 2116（org:clinicRoom:add）/ 2117（org:clinicRoom:delete）改挂到 801 科室管理。
--      前端权限集是「沿菜单树 walk 出 permission」（lib/permission.js），父菜单一删，按钮节点从树里脱落，
--      这两个码就消失 —— v-perm 不渲染按钮、后端 @PreAuthorize 直接 403。
--   ② sys_role_menu 里 802 的授权行（role 1/25）随菜单删除；801 的授权保留，门诊办从科室管理进。
-- 维护入口：科室管理 → 选中科室 → 「诊室」页签 → 维护诊室，带 deptId 落到 /system/clinicRoom。
-- 该路由 meta.standalone（守卫放行）必须留：守卫按菜单树判权，菜单行没了、没有 standalone 就会被弹回首页。

DELETE FROM sys_role_menu WHERE menu_id = 802;

UPDATE sys_menu
   SET parent_id  = 801,
       menu_name  = '科室管理-诊室新增',
       sort_order = 20
 WHERE id = 2116;

UPDATE sys_menu
   SET parent_id  = 801,
       menu_name  = '科室管理-诊室删除',
       sort_order = 21
 WHERE id = 2117;

DELETE FROM sys_menu WHERE id = 802;
