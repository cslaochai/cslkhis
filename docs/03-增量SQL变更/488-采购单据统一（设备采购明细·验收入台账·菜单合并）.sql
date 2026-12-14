-- 488-采购单据统一：设备采购明细 + 设备验收写台账
-- 背景：biz_purchase_order / biz_drug_inbound 表头早就带 biz_type（1药品 2耗材 3设备），
--       但实体没映射、明细只有 drug_id，设备（输液泵、物流机器人）买不进来。
-- 本次：
--   1) 新增设备采购明细表（批号/效期那套不适用，设备按台数 + 序列号管理）
--   2) sys_equipment 补序列号与"来源采购单/明细"两列 —— 台账能反查是哪张单验收进来的
--   3) 菜单 505 名字从「药品采购订单」改回「采购订单」：一个入口，按类型切换
-- 口径：一单只装一种类型。药品订单只有药品明细，设备订单只有设备明细，
--       与真实医院「药库找配送商、设备科找设备商」一致；混装会让入库分派和审批口径都变复杂。
-- 设备不走入库单：验收即建台账（设备不进库存表，进资产台账）。

-- ---------------------------------------------------------------------------
-- §1 设备采购明细
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `biz_purchase_order_detail_equipment` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `order_id` bigint NOT NULL COMMENT '采购订单ID',
  `equipment_name` varchar(200) NOT NULL COMMENT '设备名称',
  `brand` varchar(100) DEFAULT NULL COMMENT '品牌',
  `model` varchar(100) DEFAULT NULL COMMENT '型号',
  `category` tinyint NOT NULL COMMENT '设备类别（码值同 sys_equipment.category）',
  `quantity` int NOT NULL DEFAULT '1' COMMENT '采购数量（台）',
  `unit_price` decimal(14,2) NOT NULL COMMENT '采购单价(元)',
  `amount` decimal(14,2) NOT NULL COMMENT '金额=数量×单价（服务端重算）',
  `received_qty` int NOT NULL DEFAULT '0' COMMENT '已验收台数',
  `dept_id` bigint DEFAULT NULL COMMENT '拟用科室ID',
  `dept_name` varchar(100) DEFAULT NULL COMMENT '拟用科室名称',
  `warranty_months` int DEFAULT NULL COMMENT '保修月数',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` varchar(64) NOT NULL COMMENT '创建人',
  `create_time` datetime NOT NULL DEFAULT (now()) COMMENT '创建时间',
  `update_by` varchar(64) NOT NULL COMMENT '更新人',
  `update_time` datetime NOT NULL DEFAULT (now()) COMMENT '更新时间',
  `del_flag` tinyint NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
  `create_by_id` bigint NOT NULL COMMENT '创建人ID',
  `update_by_id` bigint NOT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  KEY `idx_order` (`order_id`),
  UNIQUE KEY `uk_order_equipment` (`order_id`, `equipment_name`, `model`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='设备采购订单明细';

-- 唯一键不含 del_flag：改单时明细整体替换必须物理删（逻辑删会撞 uk_order_equipment）

-- ---------------------------------------------------------------------------
-- §2 sys_equipment 补三列（幂等：按 information_schema 判断后再 ALTER）
-- ---------------------------------------------------------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_equipment' AND COLUMN_NAME = 'serial_no');
SET @s := IF(@c = 0,
  'ALTER TABLE `sys_equipment`
     ADD COLUMN `serial_no` varchar(64) DEFAULT NULL COMMENT ''设备序列号（一机一号）'' AFTER `model`,
     ADD COLUMN `purchase_order_id` bigint DEFAULT NULL COMMENT ''来源采购订单ID（采购验收生成时写入）'' AFTER `purchase_price`,
     ADD COLUMN `purchase_detail_id` bigint DEFAULT NULL COMMENT ''来源采购明细ID'' AFTER `purchase_order_id`,
     ADD KEY `idx_purchase_order` (`purchase_order_id`)',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ---------------------------------------------------------------------------
-- §3 菜单：一个入口 + 类型切换
-- ---------------------------------------------------------------------------
UPDATE sys_menu
SET menu_name = '采购订单',
    remark    = '药品/设备采购下单与审批（一单只装一种类型）；设备在订单详情验收建台账',
    update_by = 'sql488', update_time = NOW()
WHERE id = 505;

-- 设备科也要能开采购单：505 原来只授给系统管理员(1)与药库管理员(37)，
-- 设备与供应室管理员(39) 只有「设备管理」，看不到采购订单菜单就等于「设备买不了」。
-- 页面按权限分页签：39 只有 asset:equipment:list，进页面只看得到「设备采购」页签。
-- 不授父节点 29815 会让整棵子树不渲染（buildMenuTree 从 parentId=0 逐层拼）。
-- sys_role_menu.id 无默认值，按 MAX(id) + ROW_NUMBER 续号（与 487 同口径）。
SET @base := (SELECT IFNULL(MAX(id), 0) FROM sys_role_menu);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by, create_by_id)
SELECT @base + ROW_NUMBER() OVER (ORDER BY m.menu_id), 39, m.menu_id, 'sql488', 'sql488', 0
FROM (SELECT 29815 AS menu_id UNION ALL SELECT 505) m
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 39 AND x.menu_id = m.menu_id);

-- ---------------------------------------------------------------------------
-- §4 回查
-- ---------------------------------------------------------------------------
SELECT id, menu_name, parent_id, permission FROM sys_menu WHERE id = 505;
SHOW COLUMNS FROM `sys_equipment` LIKE '%purchase%';
SHOW COLUMNS FROM `biz_purchase_order_detail_equipment`;

-- ---------------------------------------------------------------------------
-- §5 缓存（新菜单名跟着权限缓存走，TTL 10 分钟）
-- ---------------------------------------------------------------------------
-- redis-cli --scan --pattern 'his:perm:role:*' | xargs -r redis-cli del