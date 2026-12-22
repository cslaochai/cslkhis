-- ----------------------------
-- 637 死亡证明把「审核 / 签发 / 作废」按岗位拆开，死因监测上报收口到唯一页签
--
-- 起因（实测）：
--   2615「死亡证明-审核/签发/作废」一个按钮一个权限码 ipd:deathCertificate:edit，
--   且只授给医务科管理员（role 26）。后果是三件事全压在管章的人手里：
--     · 医务科自己审自己签，科主任（role 27）只有 list，看不到审核按钮；
--     · 医生（role 2）能填能打印，却没有任何人替他审；
--     · 证明台账页和上报台账页各挂一个「上报」，同一状态两处可改。
--   真实链路：经治医师填写 → 科主任/上级医师审核 → 医务科加盖死亡医学证明专用章＝签发
--   → 四联打印 → 家属持联办户口注销与殡葬 → 统计上报员做死因监测直报（疾控）。
--   管章归医务科没错，错在把「审核」也塞给了管章的人。
--
-- 口径：
--   · 2615 改名为「死亡证明-审核」，权限码改 ipd:deathCertificate:audit → 科主任 + 系统管理员；
--   · 新增签发（issue，含作废后重开）→ 医务科 + 系统管理员；
--   · 新增作废（void）→ 医务科 + 系统管理员；
--   · 撤掉医务科对 2615 的授权，避免自己审自己；
--   · 医生 2614 填写/2617 打印、统计上报员 2616 上报、318 页面本身均不动（632 已补 41 的目录与页面）。
--   · 上报只有「死因监测上报」页签一个入口（前端已撤证明台账里的上报按钮），
--     且上报只组装报文落库、不调对方接口——通道未接入是既有事实，报文直接摆给人照抄。
--
-- 幂等：改菜单带旧值条件；新增菜单与授权一律 INSERT IGNORE（主键固定）。
-- ----------------------------
UPDATE `sys_menu`
SET `menu_name`   = '死亡证明-审核',
    `menu_key`    = 'ipd.deathCertificate.audit',
    `permission`  = 'ipd:deathCertificate:audit',
    `update_by`   = 'admin',
    `update_time` = '2026-12-22 15:00:00'
WHERE `id` = 2615
  AND `permission` = 'ipd:deathCertificate:edit';

INSERT IGNORE INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`,
                               `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`,
                               `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`,
                               `create_by_id`, `update_by_id`)
VALUES (9210000000000076001, '死亡证明-签发/重开', 318, 5, 3, NULL, NULL, 'ipd.deathCertificate.issue', NULL,
        'ipd:deathCertificate:issue', 0, 0, 1, 1, 1, 'admin', '2026-12-22 15:00:00', 'admin', '2026-12-22 15:00:00', 0,
        '加盖死亡医学证明专用章＝签发；作废后重开同码', 1, 1),
       (9210000000000076002, '死亡证明-作废', 318, 6, 3, NULL, NULL, 'ipd.deathCertificate.void', NULL,
        'ipd:deathCertificate:void', 0, 0, 1, 1, 1, 'admin', '2026-12-22 15:00:00', 'admin', '2026-12-22 15:00:00', 0,
        '开具后发现填写错误须作废重开，原证留痕不删', 1, 1);

-- 医务科不再持有「审核」
DELETE FROM `sys_role_menu` WHERE `role_id` = 26 AND `menu_id` = 2615;

INSERT IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`,
                                    `create_by_id`, `update_by_id`)
VALUES (9223000000006370001, 27, 2615, 'admin', '2026-12-22 15:00:00', 'admin', '2026-12-22 15:00:00', 1, 1),
       (9223000000006370002, 26, 9210000000000076001, 'admin', '2026-12-22 15:00:00', 'admin', '2026-12-22 15:00:00', 1, 1),
       (9223000000006370003, 26, 9210000000000076002, 'admin', '2026-12-22 15:00:00', 'admin', '2026-12-22 15:00:00', 1, 1),
       (9223000000006370004, 1, 2615, 'admin', '2026-12-22 15:00:00', 'admin', '2026-12-22 15:00:00', 1, 1),
       (9223000000006370005, 1, 9210000000000076001, 'admin', '2026-12-22 15:00:00', 'admin', '2026-12-22 15:00:00', 1, 1),
       (9223000000006370006, 1, 9210000000000076002, 'admin', '2026-12-22 15:00:00', 'admin', '2026-12-22 15:00:00', 1, 1);
