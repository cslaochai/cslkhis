-- 600 下线床旁结算（统一由出院结算窗口办理）
-- 背景：床旁结算把「出院结算 + 亮聚合码收款」做进病区护士站。实际业务里护士只负责给患者出示
--       每日费用清单（住院日清单，只读），真正的出院结算与收款统一在财务「收费与结算/住院结算」
--       与「收费结算窗口」办理；医保结算本就走国家医保平台，病区再套一层收款口子只是多一处能出错的入口。
-- 本次：
--   1) 菜单 29608 软删（is_visible/status=0、del_flag=1），其 permission nur:bedside:settle 随之失效；
--   2) 物理删 sys_role_menu 中该菜单的全部授权（role 1/10 —— 567 已先行收回住院护士 3 的这条）；
--   3) 后端 /charge/bedside/* 控制器与 service 整簇删除，前端 BedsideSettlementView / Workspace / api 删除。
-- 替代物（均已有，无需新建）：
--   - 每日收费项目：GET /charge/inpatient/account/dailyBill（住院日清单，权限含 ipd:inpatient:list）
--     前端入口 = 住院管理 → 在院患者 行内「日清单」按钮（只读，护士可用）
--   - 出院结算：GET/POST /charge/inpatient/account/settlement/*（住院结算 305，权限 ipd:settlement:*）
--   - 收款：收费结算窗口（/cashier，权限 finance:cashier:*）
-- 实施顺序：先执行本 SQL，再部署新的 his-web（旧 jar 里仍有 /charge/bedside，删表不改代码会出现
--           菜单没了但接口还在的中间态）。

-- ---------------------------------------------------------------------------
-- §1 授权：关联表不留死授权（物理删，不是软删）
-- ---------------------------------------------------------------------------
DELETE FROM sys_role_menu WHERE menu_id = 29608;

-- ---------------------------------------------------------------------------
-- §2 菜单：软删留档（与 558 下线「患者 360 视图」同口径）
--     ⚠ 软删后 uk_menu_key 仍占着 ipd.bedsideSettle，将来若要重建同标识菜单需先物理删这一行。
-- ---------------------------------------------------------------------------
UPDATE sys_menu
SET is_visible = 0,
    status     = 0,
    del_flag   = 1,
    update_by  = 'sql600',
    update_time = NOW(),
    remark     = '已下线：护士站不做结算，日清单在「在院患者」只读查看，结算统一走收费与结算/住院结算与收费结算窗口'
WHERE id = 29608;

-- ---------------------------------------------------------------------------
-- §3 回查：菜单应 1 行 del_flag=1（is_visible=0/status=0），授权应 0 行
-- ---------------------------------------------------------------------------
SELECT id, menu_name, menu_type, permission, is_visible, status, del_flag
FROM sys_menu
WHERE id = 29608;

SELECT COUNT(*) AS remain_grant FROM sys_role_menu WHERE menu_id = 29608;

-- ---------------------------------------------------------------------------
-- §4 菜单/权限缓存（TTL 10 分钟，也可等自然过期）
-- ---------------------------------------------------------------------------
-- redis-cli --scan --pattern 'his:perm:role:*' | xargs -r redis-cli del
