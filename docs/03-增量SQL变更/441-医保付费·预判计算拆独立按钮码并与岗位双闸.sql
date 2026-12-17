-- =====================================================================
-- 441 医保付费：把「预判计算」从页面查看权里拆出来，并与岗位双闸
--
-- 背景：medpay:settle:list（9075）只该管「看得见这张表」。原先批量结算/行内结算
--       共用这个码，超管有 9075 就能点，等于把医保经办岗的作业动作给了运维岗。
--
-- 做法：新增按钮码 medpay:settle:calc（9077），只授给 16-医保结算员。
--       后端再叠一道岗位闸（MedpayRoles.SETTLE_ROLE_EXPR），
--       即使有人把 9077 勾给超管，接口仍 403 —— 与 report:drg:sim 同口径。
--
-- ⚠ id 段：9077 已核为空闲（库内 sys_menu 小于 10000 的最大 id 是 9076）。
--   三道键判重（id / menu_key / permission），任一命中即跳过，避免多会话并发静默覆盖。
-- =====================================================================

INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                     permission, is_frame, is_cache, open_type, is_visible, status,
                     create_by, create_time, update_by, update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 9077, '医保付费预判计算', 907, 6, 3, '', '', 'medpay.settle.calc', '',
       'medpay:settle:calc', 0, 0, 1, 1, 1,
       'sql441', NOW(), 'sql441', NOW(), 0,
       '结算/批量结算/特例单议写操作的按钮码；仅授医保结算员，超管不授', 1, 1
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 9077)
   AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_key = 'medpay.settle.calc')
   AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE permission = 'medpay:settle:calc');

-- 授权：16-医保结算员（凡被授该页面的角色按需再勾，本行只保底）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9210000000000009100, 16, 9077, 'sql441', NOW(), 'sql441', NOW(), 1, 1
  FROM DUAL
 WHERE EXISTS (SELECT 1 FROM sys_menu WHERE id = 9077)
   AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 16 AND menu_id = 9077);

-- 回查（跑完必须核对：按钮码没落库 = 医保结算员永远看不到计算按钮）
-- SELECT id, menu_name, permission FROM sys_menu WHERE id IN (9077);
-- SELECT role_id, menu_id FROM sys_role_menu WHERE menu_id = 9077;
-- 清权限缓存（TTL 10 分钟，不清要等）
-- redis-cli --scan --pattern 'his:perm:role:*' | xargs -r redis-cli del