-- ============================================================
-- 662 医保管理菜单按流程收口（5 个入口 · 多页签）
-- 口径：一条业务链上的页面合成「一个菜单 + 多个页签」，不再一页一菜单平铺。
--      原菜单行保留不删（承载 permission 与 sys_role_menu 授权，后端 @PreAuthorize、
--      前端 v-perm 全部不变），只把 is_visible 置 0；新入口用容器页按页签码控制可见性。
-- 影响：医保管理（4106）下可见菜单由 9 条收敛为 5 条。
-- ============================================================

-- 1. 医保结算清单 → 医保结算（页签：结算清单 / 出院前复核 / 对账差异）
UPDATE sys_menu
SET menu_name = '医保结算', component = 'insurance/InsuranceSettleView',
    permission = 'finance:insurance:list', sort_order = 1, is_visible = 1, update_time = NOW()
WHERE id = 1003;

-- 2. 慢特病医保备案 → 门诊慢特病（页签：患者备案 / 病种目录）
UPDATE sys_menu
SET menu_name = '门诊慢特病', component = 'insurance/InsuranceChronicTabView',
    sort_order = 2, is_visible = 1, update_time = NOW()
WHERE id = 1011;

-- 3. 医保扣款与飞检处理 → 医保扣款与飞检（页面本身已含 3 个页签，只收敛名称与排序）
UPDATE sys_menu
SET menu_name = '医保扣款与飞检', sort_order = 3, is_visible = 1, update_time = NOW()
WHERE id = 1010;

-- 4. 医保付费测算 → DRG/DIP（页签：DRG 入组模拟 / DIP 入组模拟 / 医保结算测算 / 权重与费率）
UPDATE sys_menu
SET menu_name = 'DRG/DIP', component = 'drg/DrgTabView',
    sort_order = 4, is_visible = 1, update_time = NOW()
WHERE id = 907;

-- 5. 医保政策配置 → 医保基础配置（页签：政策参数 / 目录对照）
UPDATE sys_menu
SET menu_name = '医保基础配置', component = 'insurance/InsuranceConfigView',
    sort_order = 5, is_visible = 1, update_time = NOW()
WHERE id = 1006;

-- 6. 已被页签吸收的菜单：隐藏不删（授权与权限码承载保留）
--    1009 医保目录对照 → 医保基础配置 · 目录对照页签
--    1012 医保合规审核台账 → 医保结算 · 出院前复核页签
--    2923 门诊慢特病病种目录 → 门诊慢特病 · 病种目录页签
--    9210000000000079100 医保对账差异台账 → 医保结算 · 对账差异页签
UPDATE sys_menu
SET is_visible = 0, update_time = NOW()
WHERE id IN (1009, 1012, 2923, 9210000000000079100);

-- 7. 历史重复入口（同一功能的老菜单，已被 DRG/DIP 容器页覆盖）：逻辑删除
--    909 医保付费结算 / 910 DIP 分组模拟
UPDATE sys_menu
SET del_flag = 1, update_time = NOW()
WHERE id IN (909, 910);

-- 8. DRG 权重与费率 → DRG/DIP · 权重与费率页签（隐藏入口，权限码承载保留）
UPDATE sys_menu
SET is_visible = 0, update_time = NOW()
WHERE id = 5660000000000000011;
