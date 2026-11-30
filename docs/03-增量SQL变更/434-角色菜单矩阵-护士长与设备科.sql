-- 434 角色菜单矩阵收口（护士长 role 10 / 护士 role 3 / 护理部主任 role 29 / 科护士长 role 30 / 设备与供应室管理员 role 39）
--
-- 背景：role 10（护士长）被零散加了 38 个菜单，横跨入出院、住院病历、ICU 监护、患者中心、营养膳食、
-- 物联网设备监控、医用气体监测、机器人调度台——比普通护士（role 3，37 个）还乱，且方向相反：
-- 护士长少了门诊治疗站/输液站/出院带药/输血执行这类执行页，多了设备科/后勤/门诊建档的页面。
-- 处置口径：主战场属于别的岗位的菜单，从护士长矩阵里拿掉；设备域页面反过来补给 role 39。
--
-- 不动：入出院管理(301)、ICU 专科监护(314)。这两个是「科室专属」而非「岗位专属」，
-- 单靠角色切不动（ICU 护士长与内科护士长同属 role 10），要按科室/岗位类型另立角色，待定。
--
-- ⚠ BIGINT 陷阱：这些菜单 id 是 19 位（如 3570000000000000101），SQL 里的裸整数本身能精确解析，
-- 但传参经过 JS 的 number 就会坍缩成 3570000000000000000（实测 DELETE 0 行、INSERT 插进无人引用的野行）。
-- 本文件一律写成带引号的字符串，
-- 且插入行 id 用专属段 8920614340000000011~14，避免与现有 MAX(id) 9210000000000020313 相撞。
--
-- 幂等：按 (role_id, menu_id) 精确删除/插入，重复执行不报错。

SET NAMES utf8mb4;
START TRANSACTION;

-- 一、护士长（role 10）摘掉不属于她的页面
DELETE FROM `sys_role_menu` WHERE `role_id` = 10 AND `menu_id` IN (
  '3570000000000000101', -- 物联网设备监控（设备科）
  '3680000000000000101', -- 医用气体监测（设备科/后勤）
  '4210000000000000101', -- 机器人调度（护士侧用右下角叫车浮窗 iot:robotDispatch:apply）
  '29811',               -- 营养膳食（只授了目录没授子菜单 = 点开空页）
  '701',                 -- 患者管理（门诊/住院登记建档）
  '705',                 -- 健康档案（门诊建档/体检）
  '304'                  -- 住院病历（医生病历，护理文书在护士工作站）
);

-- 二、护士长补上她真正要看的：消毒供应目录 + 器械包追溯（只读台账，与护士站本科室工作区互补）
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT '8920614340000000011', 10, '8920614320000000001', 'sql434', NOW(), 'sql434', NOW(), 0, 0
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 10 AND `menu_id` = '8920614320000000001');

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT '8920614340000000012', 10, '903', 'sql434', NOW(), 'sql434', NOW(), 0, 0
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 10 AND `menu_id` = '903');

-- 三、护士（role 3）摘掉机器人调度台（浮窗已覆盖发起，调度留在设备科）
DELETE FROM `sys_role_menu` WHERE `role_id` = 3 AND `menu_id` = '4210000000000000101';

-- 四、护理部主任（role 29）/ 科护士长（role 30）同样摘掉设备域与调度台
DELETE FROM `sys_role_menu` WHERE `role_id` = 29 AND `menu_id` IN ('3570000000000000101', '4210000000000000101');
DELETE FROM `sys_role_menu` WHERE `role_id` = 30 AND `menu_id` = '4210000000000000101';

-- 五、设备科（role 39）补上被挂错人的设备监控与告警中心
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT '8920614340000000013', 39, '3570000000000000101', 'sql434', NOW(), 'sql434', NOW(), 0, 0
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 39 AND `menu_id` = '3570000000000000101');

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT '8920614340000000014', 39, '3860000000000000101', 'sql434', NOW(), 'sql434', NOW(), 0, 0
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 39 AND `menu_id` = '3860000000000000101');

COMMIT;

-- 执行后：清权限缓存 his:perm:role:3 / :10 / :29 / :30 / :39
