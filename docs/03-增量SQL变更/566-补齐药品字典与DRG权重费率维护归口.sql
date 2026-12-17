-- 566-补齐主数据字典归口缺口（药品字典 / DRG 权重费率）+ 审计统计员职责重写
-- 背景（565 审计遗留的三处差距）：
--   1) 系统没有「药品字典」维护入口：后端 /system/drug 已具备 CRUD，但前端无页面、sys_menu 无菜单，
--      药品主数据只能靠铺底脚本改。按真实医院归口：药品目录由药库管理员(37)维护，药剂师(5)/临床药师(13)只读。
--      → 新增「药品字典」页 5660000000000000001（/drug-dict，pharmacy/DrugDictView，pharmacy:drugDict:list）
--        + 按钮 002 新增/修改（pharmacy:drugDict:add）、003 删除（pharmacy:drugDict:delete），挂 500 药品与药事 sort 0；
--        授 37 全量、5/13 只读、1 只读（557 只留只读）。
--   2) DRG 权重与费率没有维护页面：weight/pay_standard 只能靠 446 脚本回填，drg.rate 只能在 sys_config 手改。
--      按真实医院归口：权重与费率由医保局下发，院内医保科（医保结算员 16）落地维护；审计统计员(17)不授。
--      → 新增「DRG 权重与费率」页 5660000000000000011（/drg-weight，drg/DrgWeightView，report:drgWeight:list）
--        + 按钮 012 维护权重/费率（report:drgWeight:edit），挂 4106 医保管理 sort 11；
--        授 16 全量（后端另有医保经办岗闸）、1 只读。
--   3) 审计统计员(17) sys_role.remark 与实际授权不一致（写了 DRG/DIP 分组模拟，但 907 从未授权，且该岗不应有模拟/结算）。
--      → 重写 remark 为实际职责：绩效与成本核算、支付渠道对账、运营问数；不承担 DRG/DIP 分组模拟与医保结算。
-- 幂等：sys_menu 按 id / permission 双键判重；sys_role_menu 按 (role_id, menu_id) 判重；remark 直接 UPDATE。
-- 影响：sys_menu +5 行；sys_role_menu +8 行；sys_role UPDATE 1 行。
-- 执行后清权限缓存：his:perm:role:* + his:user:identity:*（TTL 10 分钟兜底）。

START TRANSACTION;

-- ========== 1) 新菜单：药品字典（500 药品与药事下） ==========
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
                      is_frame, is_cache, open_type, is_visible, status, create_by, create_time, update_by, update_time,
                      del_flag, remark, create_by_id, update_by_id)
SELECT 5660000000000000001, '药品字典', 500, 0, 2, '/drug-dict', 'pharmacy/DrugDictView', 'pharmacy.drugDict', 'Notebook', 'pharmacy:drugDict:list',
       0, 0, 1, 1, 1, 'sql566', NOW(), 'sql566', NOW(), 0, '药品主数据（sys_drug）：药库管理员(37)维护，药剂师(5)/临床药师(13)/系统管理员(1)只读', 1, 1
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 5660000000000000001 OR permission = 'pharmacy:drugDict:list');

INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
                      is_frame, is_cache, open_type, is_visible, status, create_by, create_time, update_by, update_time,
                      del_flag, remark, create_by_id, update_by_id)
SELECT 5660000000000000002, '药品字典-新增/修改', 5660000000000000001, 1, 3, NULL, NULL, 'pharmacy.drugDict:add', NULL, 'pharmacy:drugDict:add',
       0, 1, 1, 0, 1, 'sql566', NOW(), 'sql566', NOW(), 0, NULL, 1, 1
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 5660000000000000002 OR permission = 'pharmacy:drugDict:add');

INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
                      is_frame, is_cache, open_type, is_visible, status, create_by, create_time, update_by, update_time,
                      del_flag, remark, create_by_id, update_by_id)
SELECT 5660000000000000003, '药品字典-删除', 5660000000000000001, 2, 3, NULL, NULL, 'pharmacy.drugDict:delete', NULL, 'pharmacy:drugDict:delete',
       0, 1, 1, 0, 1, 'sql566', NOW(), 'sql566', NOW(), 0, NULL, 1, 1
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 5660000000000000003 OR permission = 'pharmacy:drugDict:delete');

-- ========== 2) 新菜单：DRG 权重与费率（4106 医保管理下） ==========
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
                      is_frame, is_cache, open_type, is_visible, status, create_by, create_time, update_by, update_time,
                      del_flag, remark, create_by_id, update_by_id)
SELECT 5660000000000000011, 'DRG 权重与费率', 4106, 11, 2, '/drg-weight', 'drg/DrgWeightView', 'report.drgWeight', 'Coin', 'report:drgWeight:list',
       0, 0, 1, 1, 1, 'sql566', NOW(), 'sql566', NOW(), 0, 'DRG 权重（biz_drg_group.weight）与费率（sys_config drg.rate）维护：医保结算员(16)维护，系统管理员(1)只读', 1, 1
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 5660000000000000011 OR permission = 'report:drgWeight:list');

INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
                      is_frame, is_cache, open_type, is_visible, status, create_by, create_time, update_by, update_time,
                      del_flag, remark, create_by_id, update_by_id)
SELECT 5660000000000000012, 'DRG权重费率-维护', 5660000000000000011, 1, 3, NULL, NULL, 'report.drgWeight:edit', NULL, 'report:drgWeight:edit',
       0, 1, 1, 0, 1, 'sql566', NOW(), 'sql566', NOW(), 0, '维护权重/费率；后端另挂医保经办岗闸（MedpayRoles.SETTLE_ROLE_EXPR）', 1, 1
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 5660000000000000012 OR permission = 'report:drgWeight:edit');

-- ========== 3) 角色授权：药品字典 ==========
-- 药库管理员(37) 全量：页面 + 新增/修改 + 删除
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 5660000000000000201, 37, 5660000000000000001, 'sql566', NOW(), 'sql566', NOW(), 0, 0 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 37 AND menu_id = 5660000000000000001);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 5660000000000000202, 37, 5660000000000000002, 'sql566', NOW(), 'sql566', NOW(), 0, 0 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 37 AND menu_id = 5660000000000000002);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 5660000000000000203, 37, 5660000000000000003, 'sql566', NOW(), 'sql566', NOW(), 0, 0 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 37 AND menu_id = 5660000000000000003);
-- 药剂师(5) / 临床药师(13) / 系统管理员(1) 只读
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 5660000000000000211, 5, 5660000000000000001, 'sql566', NOW(), 'sql566', NOW(), 0, 0 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 5 AND menu_id = 5660000000000000001);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 5660000000000000212, 13, 5660000000000000001, 'sql566', NOW(), 'sql566', NOW(), 0, 0 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 13 AND menu_id = 5660000000000000001);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 5660000000000000213, 1, 5660000000000000001, 'sql566', NOW(), 'sql566', NOW(), 0, 0 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 1 AND menu_id = 5660000000000000001);

-- ========== 4) 角色授权：DRG 权重与费率 ==========
-- 医保结算员(16) 全量：页面 + 维护
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 5660000000000000221, 16, 5660000000000000011, 'sql566', NOW(), 'sql566', NOW(), 0, 0 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 16 AND menu_id = 5660000000000000011);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 5660000000000000222, 16, 5660000000000000012, 'sql566', NOW(), 'sql566', NOW(), 0, 0 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 16 AND menu_id = 5660000000000000012);
-- 系统管理员(1) 只读
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 5660000000000000223, 1, 5660000000000000011, 'sql566', NOW(), 'sql566', NOW(), 0, 0 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 1 AND menu_id = 5660000000000000011);

-- ========== 5) 审计统计员(17) 职责重写（与实际授权对齐，去掉 DRG/DIP 分组模拟） ==========
UPDATE sys_role
   SET remark = '运营监督岗：负责绩效与成本核算、支付渠道对账（账单拉取/勾对/长短款处理）与运营问数；不承担 DRG/DIP 分组模拟与医保结算，不维护主数据字典。',
       update_by = 'sql566', update_time = NOW()
 WHERE id = 17;

COMMIT;

-- 回查 1：新菜单 5 行
-- SELECT id, menu_name, parent_id, menu_type, permission FROM sys_menu WHERE id IN
--  (5660000000000000001,5660000000000000002,5660000000000000003,5660000000000000011,5660000000000000012);
-- 回查 2：授权 8 行（37×3、5/13/1 只读×3、16×2、1×1）
-- SELECT rm.role_id, r.role_name, rm.menu_id, m.menu_name, m.permission FROM sys_role_menu rm
--   JOIN sys_role r ON r.id = rm.role_id JOIN sys_menu m ON m.id = rm.menu_id
--  WHERE rm.menu_id IN (5660000000000000001,5660000000000000002,5660000000000000003,5660000000000000011,5660000000000000012)
--  ORDER BY rm.role_id, rm.menu_id;
-- 回查 3：17 的 remark
-- SELECT id, role_name, remark FROM sys_role WHERE id = 17;