-- 485-急诊分诊工作台更名
-- 背景：菜单 205 原叫「急诊护士工作站」，但页面实际承担的是预检分诊（登记/分级/复评/候诊队列/留观床位/交班），
--       护士站本体（医嘱执行、护理记录、抢救/输液）尚未建设。名实不符会让使用者按「护士站」预期找护理功能，
--       也会与「急诊医生工作站」的边界说不清。这里只改名称与说明，路由、组件、权限码一律不动。
-- 影响面：菜单标题（侧栏/面包屑/tab 标题）。权限码 opd:emergency:* 不变，角色授权无需重配。

UPDATE sys_menu
SET menu_name = '急诊分诊工作台',
    remark    = '急诊预检分诊台：分诊登记、三区四级队列、复评、留观床位与交班；接诊与病历医嘱在急诊医生工作站',
    update_by = 'admin',
    update_time = NOW()
WHERE id = 205
  AND menu_name = '急诊护士工作站';

-- 执行后回查：应命中 1 行（若为 0 行说明库里的名称已被改过，按 id 查实际值再决定是否覆盖）
SELECT id, menu_name, path, permission FROM sys_menu WHERE id = 205;

-- 菜单名变更不会自动失效权限/菜单缓存，执行后清一次（TTL 10 分钟，也可等自然过期）
-- redis-cli --scan --pattern 'his:perm:role:*' | xargs -r redis-cli del