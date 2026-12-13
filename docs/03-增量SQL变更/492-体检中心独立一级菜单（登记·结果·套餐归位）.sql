-- 492-体检中心独立一级菜单（体检登记/体检结果/体检套餐归位）
-- 背景：体检登记(905)、体检套餐(2930) 一直挂在「患者中心」(700) 下，与患者管理/患者主索引并列；
--       而 2026-05-08 建的「健康管理（体检）」目录(1400) 自身 is_visible=0、一个子菜单都没有，等于空壳。
-- 本次：1400 更名「体检中心」并显示；905/2930 迁入；新增「体检结果」(29900) 只读报告页
--       （/checkup-result，查已出报告 record_status=4 的体检单与明细，支持打印）。
-- 不动：路由 path、组件路径、权限码（checkup:record:* / checkup:package:* 原样保留）——角色已有按钮权限不受影响。
-- 影响面：侧栏/面包屑/tab 标题；角色授权只增不减（§4 给已授体检菜单的角色补授父目录与结果页，
--       缺 1400 则子菜单整片不渲染，原因见 SysMenuServiceImpl.buildMenuTree：树从 parentId=0 逐层拼）。

-- ---------------------------------------------------------------------------
-- §1 1400 由空壳目录改为可见的「体检中心」一级目录（排到供应链管理之后）
-- ---------------------------------------------------------------------------
UPDATE sys_menu
SET menu_name = '体检中心', sort_order = 90, is_visible = 1,
    remark    = '体检业务统一入口：登记 → 结果录入 → 总检出报告；套餐与结果查询同域',
    update_by = 'sql492', update_time = NOW()
WHERE id = 1400;

-- ---------------------------------------------------------------------------
-- §2 体检登记 / 体检套餐 迁入 1400（患者中心下不再保留体检入口）
-- ---------------------------------------------------------------------------
UPDATE sys_menu
SET parent_id = 1400, sort_order = 1, update_by = 'sql492', update_time = NOW(),
    remark = '体检登记与结果录入：1已登记→2检查中→3已完成→4已出报告'
WHERE id = 905;

UPDATE sys_menu
SET parent_id = 1400, sort_order = 3, update_by = 'sql492', update_time = NOW(),
    remark = '体检套餐主数据：定价审批生效后才可用于登记'
WHERE id = 2930;

-- ---------------------------------------------------------------------------
-- §3 新增「体检结果」只读菜单 29900（299xx 段空闲，permission=checkup:result:list）
-- ---------------------------------------------------------------------------
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                      permission, is_frame, is_cache, open_type, is_visible, status,
                      create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 29900, '体检结果', 1400, 2, 2, '/checkup-result', 'checkup/CheckupResultView', 'checkup.report', 'DocumentChecked',
       'checkup:result:list', 0, 0, 1, 1, 1,
       'sql492', NOW(), 'sql492', NOW(), 0,
       '已出报告的体检结果查询与打印（只读，写入在体检登记侧）', 0, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 29900 OR menu_key = 'checkup.report');

-- ---------------------------------------------------------------------------
-- §4 给已授 905/2930 的角色补授父目录 1400 与新菜单 29900
--     sys_role_menu 按 menu_id 绑定，改 parent_id 不会自动补父节点。
-- ---------------------------------------------------------------------------
SET @base := (SELECT IFNULL(MAX(id), 0) FROM sys_role_menu);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by, create_by_id)
SELECT @base + ROW_NUMBER() OVER (ORDER BY t.role_id, m.menu_id), t.role_id, m.menu_id, 'sql492', 'sql492', 0
FROM (SELECT DISTINCT role_id FROM sys_role_menu WHERE menu_id IN (905, 2930)) t
         CROSS JOIN (SELECT 1400 AS menu_id UNION ALL SELECT 29900) m
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = t.role_id AND x.menu_id = m.menu_id);

-- ---------------------------------------------------------------------------
-- §5 回查：1400 下应有 3 个子菜单；五个角色应同时持有 1400 与 29900
-- ---------------------------------------------------------------------------
SELECT id, menu_name, parent_id, sort_order, path, permission, is_visible
FROM sys_menu
WHERE id IN (1400, 905, 29900, 2930)
ORDER BY parent_id, sort_order;

SELECT role_id, menu_id FROM sys_role_menu WHERE menu_id IN (1400, 29900) ORDER BY role_id, menu_id;

-- ---------------------------------------------------------------------------
-- §6 菜单与权限缓存（TTL 10 分钟，也可等自然过期）
-- ---------------------------------------------------------------------------
-- redis-cli --scan --pattern 'his:perm:role:*' | xargs -r redis-cli del