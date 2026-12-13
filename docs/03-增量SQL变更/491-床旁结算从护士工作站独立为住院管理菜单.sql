-- 491 床旁结算从护士工作站页签独立为住院管理菜单
-- 背景：29608 原是护士工作站(303)下的按钮(menu_type=3)，前端只靠 NurseView 的 el-radio-button
--       把 BedsideSettlementWorkspace 当第 5 个页签展示。床旁结算本质是"出院结算"，
--       与医嘱执行/护理文书不同班工作流，埋在护士站页签里要点两层才找得到。
-- 本次：29608 就地改成页面菜单(menu_type=2)，父节点 303→300（住院管理），
--       路由 /bedside-settlement → inpatient/BedsideSettlementView（壳页，业务仍在 /charge/bedside）。
-- 不动：permission 仍是 nur:bedside:settle（后端 Controller 类级 @PreAuthorize 同一码），
--       sys_role_menu 已授该行的角色(3 护士 / 10 护士长)无需重新授权，改动后即可在侧栏看到新菜单。

-- ---------------------------------------------------------------------------
-- §1 29608：按钮 → 独立页面，挂到住院管理 300
-- ---------------------------------------------------------------------------
UPDATE sys_menu
SET parent_id   = 300,
    menu_name   = '床旁结算',
    menu_type   = 2,
    path        = '/bedside-settlement',
    component   = 'inpatient/BedsideSettlementView',
    menu_key    = 'ipd.bedsideSettle',
    icon        = 'Wallet',
    sort_order  = 14,
    is_visible  = 1,
    status      = 1,
    remark      = '病区护士按床号对本病区在院患者办出院结算与聚合码收款；原为护士工作站内部页签，现独立为住院管理菜单（页面权限沿用 nur:bedside:settle，后端 /charge/bedside 同一码）',
    update_by   = 'sql491',
    update_time = NOW()
WHERE id = 29608;

-- ---------------------------------------------------------------------------
-- §2 补父节点授权：树从 parentId=0 逐层拼，父节点不在授权集合里整块不渲染
--    （已授 29608 的角色若没有 300，改完是"菜单消失"而不是"菜单搬家"）
-- ---------------------------------------------------------------------------
SET @base := (SELECT IFNULL(MAX(id), 0) FROM sys_role_menu);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_time)
SELECT @base + ROW_NUMBER() OVER (ORDER BY t.role_id), t.role_id, 300, NOW()
  FROM (SELECT DISTINCT role_id FROM sys_role_menu WHERE menu_id = 29608) t
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = t.role_id AND x.menu_id = 300);

-- ---------------------------------------------------------------------------
-- §3 回查：应为 1 行 page（parent 300 / menu_type 2 / visible 1）；
--    授权侧应能看到 29608 的角色都同时持有 300
-- ---------------------------------------------------------------------------
SELECT id, menu_name, parent_id, menu_type, path, component, permission, is_visible
FROM sys_menu
WHERE id = 29608;

SELECT DISTINCT rm.role_id,
                MAX(rm.menu_id = 300) AS has_parent_300,
                MAX(rm.menu_id = 29608) AS has_bedside
FROM sys_role_menu rm
WHERE rm.role_id IN (SELECT role_id FROM sys_role_menu WHERE menu_id = 29608)
GROUP BY rm.role_id;

-- ---------------------------------------------------------------------------
-- §4 菜单/权限缓存（TTL 10 分钟，也可等自然过期）
-- ---------------------------------------------------------------------------
-- redis-cli --scan --pattern 'his:perm:role:*' | xargs -r redis-cli del