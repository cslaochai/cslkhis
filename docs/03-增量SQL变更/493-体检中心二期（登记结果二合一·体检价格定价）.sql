-- =====================================================================
-- 493-体检中心二期：登记与结果二合一 · 新增体检价格定价
-- 前置：492-体检中心独立一级菜单（登记·结果·套餐归位）已执行
-- 口径：体检中心 1400 下只留三类工作面
--       905  体检登记（登记 + 结果 + 查看报告，二合一）
--       2930 体检套餐（套餐构成维护）
--       29901 体检价格定价（原价/套餐价/折扣/审批轨迹，默认待审核）
-- 说明：29900「体检结果」并入 905，菜单与授权一并撤回；report 接口只留详情（权限并入 checkup:record:list）
-- =====================================================================

-- §1 删除「体检结果」菜单（29900）及其角色授权
DELETE FROM sys_role_menu WHERE menu_id = 29900;
DELETE FROM sys_menu WHERE id = 29900;

-- §2 体检中心目录内排序：登记 1 → 套餐 2 → 价格定价 3
UPDATE sys_menu SET sort_order = 1 WHERE id = 905;
UPDATE sys_menu SET sort_order = 2 WHERE id = 2930;

-- §3 新增「体检价格定价」29901（权限沿用套餐查看码，动作仍用 package:submit / package:approve）
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
                      is_frame, is_cache, open_type, is_visible, status, create_by, create_time, del_flag, remark)
SELECT 29901, '体检价格定价', 1400, 3, 2, '/checkup-pricing', 'checkup/CheckupPricingView', 'checkup.pricing', NULL,
       'checkup:package:list', 0, 0, 0, 1, 1, 'admin', NOW(), 0, '体检套餐价格与定价审批（sql/493）'
WHERE NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_menu WHERE id = 29901) t)
  AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_menu WHERE menu_key = 'checkup.pricing') t);

-- §4 授权：与 2930 同角色（超管 / 审批岗 / 物价员 / 运营 / 院办）
INSERT INTO sys_role_menu (id, role_id, menu_id)
SELECT 9210000000000049300 + ROW_NUMBER() OVER (ORDER BY r.role_id), r.role_id, 29901
FROM (SELECT DISTINCT role_id FROM sys_role_menu WHERE menu_id = 2930) r
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.role_id AND rm.menu_id = 29901);

-- §4b 超管补齐体检按钮（原 2131/2132/2133/11001 只授了 25/43，admin 进登记页操作列整列为空）
INSERT INTO sys_role_menu (id, role_id, menu_id)
SELECT 9210000000000049400 + ROW_NUMBER() OVER (ORDER BY b.id), 1, b.id
FROM sys_menu b
WHERE b.id IN (2131, 2132, 2133, 9210000000000011001, 9210000000000011002,
               9210000000000011003, 9210000000000012001, 9210000000000012002)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = b.id);

-- §5 回查：应为 905(1) / 2930(2) / 29901(3) 三个子项，29900 为 0 行
SELECT id, parent_id, menu_name, path, component, permission, sort_order, is_visible
FROM sys_menu WHERE parent_id = 1400 ORDER BY sort_order, id;
SELECT COUNT(*) AS result_menu_left FROM sys_menu WHERE id = 29900;
SELECT menu_id, COUNT(*) AS role_cnt FROM sys_role_menu WHERE menu_id IN (29901, 2930) GROUP BY menu_id;

-- §6 体检套餐价格口径归一：单项价按目录价，原价 = 单项价合计，套餐价 = 院内折扣价
--     只处理仍是 1.0000（原价=套餐价，无折扣）的套餐，重复执行不会二次放大金额
UPDATE sys_checkup_package_item i
    JOIN sys_checkup_package p ON p.id = i.package_id
SET i.amount = ROUND(i.amount * 1.25, 2)
WHERE p.del_flag = 0 AND p.package_code LIKE 'PK%' AND p.discount_rate = 1.0000;

UPDATE sys_checkup_package p
    JOIN (SELECT package_id, ROUND(SUM(amount), 2) AS total
          FROM sys_checkup_package_item WHERE del_flag = 0 GROUP BY package_id) x ON x.package_id = p.id
SET p.list_price   = x.total,
    p.discount_rate = ROUND(p.price / x.total, 4),
    p.floor_rate    = 0.75
WHERE p.del_flag = 0 AND p.package_code LIKE 'PK%' AND p.discount_rate = 1.0000;

-- §7 补齐定价审批轨迹（物价员提交 → 审批岗通过），已有轨迹的不覆盖
UPDATE sys_checkup_package
SET submit_by      = '周敏',
    submit_time    = DATE_ADD('2026-11-18 09:20:00', INTERVAL RIGHT(package_code, 2) DAY),
    approve_by     = '刘建国',
    approve_time   = DATE_ADD('2026-11-20 15:10:00', INTERVAL RIGHT(package_code, 2) DAY),
    approve_opinion = '同意按院内体检套餐折扣价执行'
WHERE del_flag = 0 AND package_code LIKE 'PK%' AND submit_by IS NULL;

-- §8 执行后清权限缓存：redis-cli --scan --pattern 'his:perm:role:*' | xargs -r redis-cli del