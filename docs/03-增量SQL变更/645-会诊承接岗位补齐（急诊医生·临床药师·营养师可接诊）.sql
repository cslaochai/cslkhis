-- 645-会诊承接岗位补齐（急诊医生·临床药师·营养师能在统一待办里接诊）
--
-- 改前现状（644 号收口后暴露的缺口）：会诊收件人改成「会诊科室里持该类会诊权限的人」后，
--   ① 急诊医学科 139 人里持 ipd:consultation:list（menu 307）的只有 2 人 + 1 科主任；
--   ② 药学部各药房（住院药房/门诊中药房/门诊西药房/药库）无人持 307；
--   ③ 营养科 5 位营养师只持 ipd:nutrition:consult（427）+ ipd:nutrition:consultEdit（2665），
--      无人持 307，科主任岗也无人 —— 上级科室开「普通会诊（category=1）」请营养科评估时
--      （库内实有 9 条此类记录，理由都是"请营养科评估营养风险"），会诊单落不了地：没人收到消息。
--
-- 改后：
--   ① 新增隐藏按钮码 ipd:consultation:read（menu 645000000000000001，is_visible=0，不给侧栏长入口）；
--      会诊详情接口对本码放行，收到邀请的人能在统一待办里就地看单；
--   ② 授 急诊医生(role 8) / 临床药师(13) / 药剂师(5) / 营养师(21) 本码，让他们收得到发给本科室的会诊；
--   ③ 同授 ipd:consultation:edit（menu 2028，本就隐藏）——看得到还得接得了：接诊/完成走该码；
--      营养会诊（category=2）仍走 427/2665 自己的链路，不受影响。
--
-- 口径：会诊工作台页面（307）仍只给医师/科主任/管理员；这些岗位不新增可见菜单，
-- 只多两个隐藏按钮码，动作入口仍收敛在统一待办（详见 AGENTS.md §8.1）。

INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
                      is_frame, is_cache, open_type, is_visible, status, create_by, create_time, update_by, update_time,
                      del_flag, remark, create_by_id, update_by_id)
VALUES (645000000000000001, '会诊单查看', 307, 2, 3, '', '', 'ipd.consultation.read', '', 'ipd:consultation:read',
        0, 0, 1, 0, 1, 'sql645', NOW(), 'sql645', NOW(), 0, '统一待办里就地打开会诊单（急诊医生·临床药师·营养师）', 1, 1)
ON DUPLICATE KEY UPDATE menu_name   = VALUES(menu_name),
                        parent_id   = VALUES(parent_id),
                        permission  = VALUES(permission),
                        is_visible  = VALUES(is_visible),
                        status      = VALUES(status),
                        update_time = NOW();

-- 授权：管理员(1) 只读兜底；急诊医生(8)/临床药师(13)/药剂师(5)/营养师(21) 读 + 接诊
INSERT IGNORE INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
VALUES (6450000000000000101, 1, 645000000000000001, 'sql645', NOW(), 'sql645', NOW(), 1, 1),
       (6450000000000000102, 8, 645000000000000001, 'sql645', NOW(), 'sql645', NOW(), 1, 1),
       (6450000000000000103, 13, 645000000000000001, 'sql645', NOW(), 'sql645', NOW(), 1, 1),
       (6450000000000000104, 5, 645000000000000001, 'sql645', NOW(), 'sql645', NOW(), 1, 1),
       (6450000000000000105, 21, 645000000000000001, 'sql645', NOW(), 'sql645', NOW(), 1, 1);

INSERT IGNORE INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
VALUES (6450000000000000111, 8, 2028, 'sql645', NOW(), 'sql645', NOW(), 1, 1),
       (6450000000000000112, 13, 2028, 'sql645', NOW(), 'sql645', NOW(), 1, 1),
       (6450000000000000113, 5, 2028, 'sql645', NOW(), 'sql645', NOW(), 1, 1),
       (6450000000000000114, 21, 2028, 'sql645', NOW(), 'sql645', NOW(), 1, 1);

-- 执行后清权限缓存（his:perm:role:*，TTL 10 分钟自愈；要立即生效则 DEL 下面这几个 key）：
-- DEL his:perm:role:10016; DEL his:perm:role:10019; DEL his:perm:role:10024; DEL his:perm:role:10031;
--
-- 回查：
-- SELECT r.role_name, m.permission FROM sys_role r JOIN sys_role_menu rm ON rm.role_id = r.id
--   JOIN sys_menu m ON m.id = rm.menu_id
--  WHERE m.permission IN ('ipd:consultation:list','ipd:consultation:read','ipd:consultation:edit')
--  ORDER BY r.role_name, m.permission;
