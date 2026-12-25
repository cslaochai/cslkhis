-- 686-消毒供应业务线收进「消毒供应」分组 + 传染病待报自查补急诊医师
-- 背景：三行「消毒供应-XXX」菜单平铺在「医技医辅」目录下，护士端那一行原名「我的器械包」，
--       挂到医技医辅后语义不清（像把护士的包随手塞给医技科室）。
--   做法：在医技医辅下建「消毒供应」分组目录，把科室侧（申领回收）、供应室侧（作业）、模板三页收进去，
--        菜单名去掉重复前缀，点进「消毒供应」看到的就是这条业务链的三个角色视角。
--   传染病待报自查（opd:outpatientLog:mine）按《传染病信息报告管理规范》首诊负责制：首诊医师报卡、
--        公卫科审核，属医师自查入口，补授急诊医师（原 10012/10013/10032/10037/10059 保留）。
-- 幂等：目录固定 id + INSERT IGNORE；UPDATE 重复执行结果一致。

INSERT IGNORE INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, icon, is_frame, is_cache,
                             is_visible, status, del_flag, create_by, update_by)
VALUES (8930000000000000700, '消毒供应', 400, 9, 1, 'Box', 0, 0, 1, 1, 0, 'seed-686', 'seed-686');

UPDATE sys_menu SET parent_id = 8930000000000000700, sort_order = 1, menu_name = '科室申领回收', update_by = 'seed-686'
WHERE id = 8930000000000000693;
UPDATE sys_menu SET parent_id = 8930000000000000700, sort_order = 2, menu_name = '供应室作业', update_by = 'seed-686'
WHERE id = 903;
UPDATE sys_menu SET parent_id = 8930000000000000700, sort_order = 3, menu_name = '器械包模板', update_by = 'seed-686'
WHERE id = 2932;

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9223122300000000403, r.id, 2950, 'seed-686', 'seed-686'
FROM sys_role r
WHERE r.role_code = '10019'
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.id AND rm.menu_id = 2950);

-- 分组目录本身也要授权：菜单树按 role_menu 组建，父节点不在集合里，子页面会整片消失
-- （实测漏这条时 10049 侧栏「医技医辅」只剩医废交接）。凡是持有该组任一子页的角色，都补上父目录。
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9223122300000000510 + ROW_NUMBER() OVER (ORDER BY r.id), r.id, 8930000000000000700, 'seed-686', 'seed-686'
FROM sys_role r
WHERE EXISTS (SELECT 1 FROM sys_role_menu rm
              WHERE rm.role_id = r.id
                AND rm.menu_id IN (8930000000000000693, 903, 2932))
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm2
                  WHERE rm2.role_id = r.id AND rm2.menu_id = 8930000000000000700);
