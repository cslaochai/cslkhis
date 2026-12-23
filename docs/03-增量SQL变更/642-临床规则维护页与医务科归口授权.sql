-- 642-临床规则维护页（术式性别/适应证/年龄等开单侧规则的可视化维护）
--
-- 改前现状：biz_qc_rule / biz_qc_rule_term 有 12 条规则、96 条词条，但全仓没有任何维护界面
--   （sys_menu 搜「规则」0 条、后端只有 entity/mapper/QcRuleCatalog 读侧、无 Controller）。
--   规则只能靠改库或发增量 SQL 维护 —— 医务科改一条「乳腺术式只限女性」得找开发。
--
-- 改后：
--   ① 菜单 29665「临床规则维护」挂 29700「医疗质量与病案」下，路由 /qc-rule，权限码 ipd:qcRule:list；
--   ② 按钮码 ipd:qcRule:edit（新增/编辑/启停/词表增删改），隐藏按钮（is_visible=0），不给侧栏长第二个入口；
--   ③ 归口：医务科管理员（26）可编辑，病案质控员（15）只读巡检，系统管理员（1）全量；
--   ④ 后端 QcRuleController 每个写方法单独 @PreAuthorize('ipd:qcRule:edit')，只读角色即便拿到 URL 也写不进去。
--
-- 为什么不给质控科：术式准入属医疗技术管理（哪台刀能开在哪个病人身上），归口医务科；
-- 病案质控员管的是病历文书与编码质量，对规则只做巡检复核，不动规则本身。

INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
                      is_frame, is_cache, open_type, is_visible, status, create_by, create_time, update_by, update_time,
                      del_flag, remark, create_by_id, update_by_id)
VALUES (29665, '临床规则维护', 29700, 66, 2, '/qc-rule', 'quality/QcRuleView', 'qc.rule', 'SetUp', 'ipd:qcRule:list',
        0, 0, 1, 1, 1, 'sql642', NOW(), 'sql642', NOW(), 0, '术式性别/适应证/年龄等开单侧规则维护（医务科）', 1, 1)
ON DUPLICATE KEY UPDATE menu_name   = VALUES(menu_name),
                        parent_id   = VALUES(parent_id),
                        sort_order  = VALUES(sort_order),
                        path        = VALUES(path),
                        component   = VALUES(component),
                        permission  = VALUES(permission),
                        is_visible  = VALUES(is_visible),
                        status      = VALUES(status),
                        update_time = NOW();

-- 编辑按钮（隐藏）：页面上「新增规则 / 编辑 / 启停 / 词表增删改」都挂这个码，后端逐方法 @PreAuthorize
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
                      is_frame, is_cache, open_type, is_visible, status, create_by, create_time, update_by, update_time,
                      del_flag, remark, create_by_id, update_by_id)
VALUES (296651, '临床规则编辑', 29665, 1, 3, '', '', 'qc.rule.edit', '', 'ipd:qcRule:edit',
        0, 0, 1, 0, 1, 'sql642', NOW(), 'sql642', NOW(), 0, '规则与词条的新增/修改/启停/删除', 1, 1)
ON DUPLICATE KEY UPDATE menu_name   = VALUES(menu_name),
                        parent_id   = VALUES(parent_id),
                        permission  = VALUES(permission),
                        is_visible  = VALUES(is_visible),
                        status      = VALUES(status),
                        update_time = NOW();

-- 授权：系统管理员（全量）/ 医务科管理员（可编辑）/ 病案质控员（只读，不授 296651）
INSERT IGNORE INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
VALUES (2966500000000000001, 1, 29665, 'sql642', NOW(), 'sql642', NOW(), 1, 1),
       (2966500000000000002, 1, 296651, 'sql642', NOW(), 'sql642', NOW(), 1, 1),
       (2966500000000000003, 26, 29665, 'sql642', NOW(), 'sql642', NOW(), 1, 1),
       (2966500000000000004, 26, 296651, 'sql642', NOW(), 'sql642', NOW(), 1, 1),
       (2966500000000000005, 15, 29665, 'sql642', NOW(), 'sql642', NOW(), 1, 1);