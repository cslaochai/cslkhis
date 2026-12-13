-- 487-供应链管理一级菜单与采购类菜单归位
-- 背景：采购订单(505)/入库单(506)/供应商管理(507)/供应商退货(513) 当时挂在「组织与资源」(800) 下，
--       与科室管理、诊室管理、员工管理、签名证书并列；而「药品供应链」分组(29800) 自 2026-11-10 建好起
--       就没有任何子菜单（is_visible=0），等于目录壳空着、业务菜单留在别的域里。
-- 本次：把"采购这一层"单独提为一级目录「供应链管理」，药品侧四个菜单归位并改名，语义按实物形态对齐：
--       采购（下单）→ 入库（建批次动库存）→ 退货（退库并退供应商），供应商主数据同域。
-- 不动：路由 path、组件路径、权限码（pharmacy:purchase:* / pharmacy:inbound:* /
--       asset:supplier:* / pharmacy:supplierReturn:*）——角色已有的按钮权限不受影响。
-- 影响面：侧栏/面包屑/tab 标题；角色授权只增不减（§3 补授父节点，不补则子菜单整片不渲染，
--       原因见 SysMenuServiceImpl.buildMenuTree：树从 parentId=0 逐层拼，父节点不在授权集合里子节点直接丢）。

-- ---------------------------------------------------------------------------
-- §1 新建一级目录「供应链管理」（id 29815 在 298xx 段内空闲，menu_key=scm 全库未用）
-- ---------------------------------------------------------------------------
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                      permission, is_frame, is_cache, open_type, is_visible, status,
                      create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 29815, '供应链管理', 0, 85, 1, '/scm', NULL, 'scm', 'ShoppingCart',
       NULL, 0, 0, 1, 1, 1,
       'sql487', NOW(), 'sql487', NOW(), 0,
       '采购（药品/耗材/设备）与供应商主数据、入库、退货的统一入口', 0, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 29815 OR menu_key = 'scm');

-- ---------------------------------------------------------------------------
-- §2 四个采购类菜单迁入 29815，并改名把"药品"写明
--     采购订单/入库单 目前只做药品（biz_purchase_order.biz_type 已预留 2耗材/3设备 但代码未接），
--     名字不加"药品"就会重演"不知道这单入的是什么"。等耗材/设备采购上线，再把 505 改回「采购订单」。
-- ---------------------------------------------------------------------------
UPDATE sys_menu
SET parent_id = 29815, sort_order = 1, menu_name = '药品采购订单',
    remark    = '药品采购下单与审批；入库在「药品入库单」侧收货。biz_type 已预留耗材/设备',
    update_by = 'sql487', update_time = NOW()
WHERE id = 505;

UPDATE sys_menu
SET parent_id = 29815, sort_order = 2, menu_name = '药品入库单',
    remark    = '采购订单到货收货：审核后点「入库」才按药品+批号建批次并写库存流水',
    update_by = 'sql487', update_time = NOW()
WHERE id = 506;

UPDATE sys_menu
SET parent_id = 29815, sort_order = 3,
    remark    = '供应商主数据，经营范围（1药品 2器械设备 3耗材 4后勤物资）供各采购单按类型过滤',
    update_by = 'sql487', update_time = NOW()
WHERE id = 507;

UPDATE sys_menu
SET parent_id = 29815, sort_order = 4,
    remark    = '药品退给药商：先办退药（dispensing_status=2）才允许退费/退货',
    update_by = 'sql487', update_time = NOW()
WHERE id = 513;

-- ---------------------------------------------------------------------------
-- §3 给已授 505/506/507/513 的角色补授父目录 29815
--     sys_role_menu 按 menu_id 绑定，改 parent_id 不会自动补父节点；
--     缺父节点 = 侧栏整块消失（不是"少一个目录"，是四个菜单全看不见）。
-- ---------------------------------------------------------------------------
SET @base := (SELECT IFNULL(MAX(id), 0) FROM sys_role_menu);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by, create_by_id)
SELECT @base + ROW_NUMBER() OVER (ORDER BY t.role_id), t.role_id, 29815, 'sql487', 'sql487', 0
FROM (SELECT DISTINCT role_id FROM sys_role_menu WHERE menu_id IN (505, 506, 507, 513)) t
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = t.role_id AND x.menu_id = 29815);

-- ---------------------------------------------------------------------------
-- §4 回查：应命中 5 行；父目录授权行数应等于原先授过这四个菜单的角色数
-- ---------------------------------------------------------------------------
SELECT id, menu_name, parent_id, sort_order, path, permission
FROM sys_menu
WHERE id IN (29815, 505, 506, 507, 513)
ORDER BY sort_order;

SELECT role_id, menu_id FROM sys_role_menu WHERE menu_id = 29815 ORDER BY role_id;

-- ---------------------------------------------------------------------------
-- §5 菜单与权限缓存（TTL 10 分钟，也可等自然过期）
-- ---------------------------------------------------------------------------
-- redis-cli --scan --pattern 'his:perm:role:*' | xargs -r redis-cli del

-- ---------------------------------------------------------------------------
-- §6 可选：同批把「物资设备」域归位（与本单无关，不想动就整段不执行）
--     现状：901 物资耗材 / 902 设备管理 / 2921 耗材字典 / 设备共享调配 / 机器人站点 / 机器人调度
--     全挂在 800 组织与资源下，而一级目录 900「物资设备」自己 is_visible=0、只剩「消毒供应」一项。
-- ---------------------------------------------------------------------------
-- UPDATE sys_menu SET parent_id = 900, is_visible = 1, update_by = 'sql487', update_time = NOW() WHERE id = 900;
-- UPDATE sys_menu SET parent_id = 900, sort_order = 1, update_by = 'sql487', update_time = NOW() WHERE id = 2921;  -- 耗材字典
-- UPDATE sys_menu SET parent_id = 900, sort_order = 2, update_by = 'sql487', update_time = NOW() WHERE id = 901;   -- 物资耗材
-- UPDATE sys_menu SET parent_id = 900, sort_order = 3, update_by = 'sql487', update_time = NOW() WHERE id = 902;   -- 设备管理
-- UPDATE sys_menu SET parent_id = 900, sort_order = 4, update_by = 'sql487', update_time = NOW() WHERE id = 3800000000000000101;
-- UPDATE sys_menu SET parent_id = 900, sort_order = 5, update_by = 'sql487', update_time = NOW() WHERE id = 4320000000000000101;
-- UPDATE sys_menu SET parent_id = 900, sort_order = 6, update_by = 'sql487', update_time = NOW() WHERE id = 4210000000000000101;
-- -- 签名证书/验签属 CA 与合规，不属组织：挂回「系统管理」(1100)
-- UPDATE sys_menu SET parent_id = 1100, sort_order = 46, update_by = 'sql487', update_time = NOW() WHERE id = 29621;
-- UPDATE sys_menu SET parent_id = 1100, sort_order = 45, update_by = 'sql487', update_time = NOW() WHERE id = 29620;
-- -- 执行 §6 时同样要补父节点授权（900 / 1100）：
-- --   INSERT INTO sys_role_menu ... WHERE menu_id IN (901,902,2921,3800000000000000101,4210000000000000101,4320000000000000101,29620,29621)