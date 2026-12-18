-- 578 院领导审批收口（撤销业务菜单，单据改在统一待办内查看）
--
-- 背景：角色 18「院领导」的侧栏长出了收费与结算、供应链管理、体检中心三个模块，患者中心还是空目录。
--       这些页面不是用来办的，只因为审批人要「先看单再批」——原先是跳到业务页看单，
--       而路由守卫（front/src/router/guard.js）拿「菜单树里有没有这条 path」判准入，
--       所以想让他看见单，就必须连页面带父目录一起授权，侧栏自然长出四个壳目录。
--
-- 本脚本：把审批看单从「业务菜单」搬到「统一待办」。
--   1) 新增隐藏按钮码 workflow:biz:read（挂统一待办 29654，is_visible=0 不上侧栏）；
--      四个流程单据详情接口认这一枚码（后端 hasAnyAuthority 已加）：
--        GET /charge/refund/getById                退费单
--        GET /system/price/floatDetail/{id}        调价单
--        GET /purchase/getDetailById               采购订单
--        GET /patient/checkup/package/getDetailById 体检套餐
--   2) 收回 role 18 的四类业务授权：收费与结算(4101)+退费申请(1005)+价格管理(1007)+浮动定价审批按钮，
--      供应链管理(29815)+采购订单(505)，体检中心(1400)+体检套餐(2930)+体检定价(29901)+定价审批按钮，
--      以及空目录患者中心(700)、悬空的「手术间利用率」按钮(8930000000000000117)。
--   3) 同步角色说明：院领导只留 工作台/统一待办/报表统计，审批动作全部在待办。
--
-- 审批动作不受影响：四条流程的终审节点都是 role:10029（sys_flow_node APPROVE_VP），
--   通过/驳回走 workflow:task:handle（29642 仍授给 role 18），业务回写由各域 FlowResultHandler 完成。
-- 影响：sys_role_menu 删 role 18 共 12 行、增 1 行（23 → 12）。
-- 执行后需清权限缓存：his:perm:role:*（role_code 10029，TTL 10 分钟）。
-- 幂等：菜单与授权均按 id / (role_id, menu_id) 判重，可重复执行。

SET NAMES utf8mb4;
START TRANSACTION;

-- 1. 隐藏按钮码：审批人看单（不上侧栏，不进路由守卫的页面名单）
INSERT INTO `sys_menu`
(`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`, `icon`, `permission`,
 `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`, `create_by`, `create_time`, `update_by`, `update_time`,
 `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 5780000000000000001, '待办单据只读查看', 29654, 3, 3, NULL, NULL, 'portal.todos:bizRead', NULL, 'workflow:biz:read',
       0, 0, 1, 0, 1, 'sql578', NOW(), 'sql578', NOW(),
       0, '审批人在统一待办里看流程单据（退费/调价/采购/体检套餐）的只读详情；无业务菜单的角色只授这一枚码', 0, 0
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu`
                   WHERE `id` = 5780000000000000001 OR `permission` = 'workflow:biz:read');

-- 2. 授给院领导（隐藏码：页面上没有按钮，只做接口鉴权）
INSERT INTO `sys_role_menu`
(`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 5780000000000000101, 18, 5780000000000000001, 'sql578', NOW(), 'sql578', NOW(), 0, 0
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 18 AND `menu_id` = 5780000000000000001);

-- 3. 收回业务菜单授权（页面 + 专属按钮 + 撑出来的壳目录 + 空目录）
DELETE FROM sys_role_menu
WHERE role_id = 18
  AND menu_id IN (
    -- 收费与结算：退费申请、价格管理 + 浮动定价审批按钮、父目录
    1005, 1007, 9210000000000002147, 4101,
    -- 供应链管理：采购订单 + 父目录
    505, 29815,
    -- 体检中心：体检套餐、体检价格定价 + 定价审批按钮、父目录
    2930, 29901, 9210000000000012002, 1400,
    -- 空目录（无任何子页，侧栏从不渲染）与悬空按钮（父页手术排期未授）
    700, 8930000000000000117
  );

-- 4. 角色说明与收口后的范围对齐
UPDATE sys_role
SET remark = '院级管理岗：只看全院运营、质量与绩效报表（含 BI 驾驶舱与 AI 运营问数）；采购、退费、调价、体检套餐定价的大额/高风险终审在「统一待办」处理，单据在待办弹框内只读查看。不持有任何业务模块菜单。',
    update_by = 'sql578',
    update_time = NOW()
WHERE id = 18;

COMMIT;

-- 回查（期望 role 18 剩 12 行：门户 100/101/102/29654/29642/2001、报表统计 1200/1201/906/2940/2941、新增隐藏码 578...001）
-- SELECT rm.menu_id, m.menu_name, m.menu_type, m.permission, m.is_visible
-- FROM sys_role_menu rm LEFT JOIN sys_menu m ON m.id = rm.menu_id
-- WHERE rm.role_id = 18 ORDER BY m.menu_type, m.parent_id, m.sort_order;
-- SELECT id, menu_name, permission, is_visible FROM sys_menu WHERE permission = 'workflow:biz:read';
