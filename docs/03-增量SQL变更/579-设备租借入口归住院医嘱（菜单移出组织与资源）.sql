-- 579 设备租借入口归住院医嘱（申请入口从菜单搬到医嘱执行链路）
--
-- 背景（原状）：
--   ①「设备共享调配」挂在 组织与资源(800) 下、is_visible=0：住院护士在 800 下被授权的菜单只有这一条，
--     点进来是一台设备调配台，但她在那里做不了任何事；设备科日常审批发放反而看不到入口（只在统一待办里点单据）。
--   ② 申请场景本身是「医生开医嘱 → 护士执行时发现要控速 → 申请床旁泵」，与组织资源无关，也不该有独立申请菜单。
--
-- 处置：
--   1) 菜单 3800000000000000101 更名「设备租借」，留在 800 下并改为正常可见 ——
--      定位收窄成设备科/护理管理的租借单据台：审批（统一待办）/ 发放 / 归还验收 / 流水留存。
--   2) 撤销住院护士(role_code=10014) 对该**菜单行**的授权：临床侧不再出现这条菜单，
--      申请入口改在住院护士执行站（执行队列 / 输液执行闭环 →「申请设备」）。
--   3) 按钮码不动：10014 保留 102(apply)、105(return) —— 没有菜单行也照样能发起申请/归还；
--      102~107 的其余授权（审批/发放/验收/目录维护）本来就是设备科与护理管理 roles。
--   4) catalog 接口改 isAuthenticated（共享池目录是参照数据，护士选设备要读），真正门槛在 create(apply)。
--
-- 幂等：UPDATE 按 id 收口；DELETE 带 role_id + menu_id，重复执行 0 行。

UPDATE sys_menu
   SET parent_id   = '800',
       menu_name   = '设备租借',
       sort_order  = 15,
       is_visible  = 1,
       remark      = '设备科租借单据台（发放/归还验收/流水）；申请在住院护士执行站按医嘱发起',
       update_time = NOW()
 WHERE id = '3800000000000000101'
   AND del_flag = 0;

DELETE FROM sys_role_menu
 WHERE menu_id = '3800000000000000101'
   AND role_id = 3;

-- 回查：期望 parent_id=800、is_visible=1；授权角色不含 10014，但 102/105 仍在 10014 名下
SELECT id, menu_name, parent_id, path, permission, is_visible FROM sys_menu WHERE id = '3800000000000000101';
SELECT r.role_code, rm.menu_id
  FROM sys_role_menu rm JOIN sys_role r ON r.id = rm.role_id
 WHERE rm.menu_id LIKE '380000000000000010%'
 ORDER BY rm.menu_id, r.role_code;
