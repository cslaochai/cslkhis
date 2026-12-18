-- =====================================================================
-- 597 住院欠费管控阈值迁入「参数设置」（sys_config: charge.arrears.*）
-- ---------------------------------------------------------------------
-- 背景：欠费阈值原先只存在 biz_arrears_policy 单行（id=1），改阈值要进「收费 → 欠费管控」页；
--       而「欠费多少算欠、到多少停费」是全院判定口径（提醒 / 欠费榜 / 医嘱停费闸门三处共用），
--       应当和急诊、住院、医保等阈值一样在「系统管理 → 参数设置 → 收费 / 欠费」维护并留变更原因。
-- 改法：4 个键进 sys_config，代码侧统一由 com.his.charge.support.ArrearsPolicySettings 读取；
--       biz_arrears_policy 单行保留作历史留档，判定不再读它（remark 标注）。
-- 缺省值取自 biz_arrears_policy 现值：warn_line 1000.00 / stop_line 3000.00 / stop_enabled 0 / stop_classes "2,3,4"。
-- 幂等：4 行都按 config_key 判存在再插，重复执行不会撞 uk_config_key。
-- =====================================================================

-- 1) 欠费预警线（元）：欠费达到该值才发欠费提醒（站内信 + 告警）
INSERT INTO `sys_config` (`config_id`, `config_name`, `config_key`, `config_value`, `config_type`, `is_system`, `remark`,
                          `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8930000000000585001, '住院欠费预警线（元）', 'charge.arrears.warn_line', '1000.00', 1, 1,
       '欠费达到该值才发欠费提醒（站内信 + 告警）；未达线只在账务概览提示，不催缴',
       'sql597', '2026-12-18 11:00:00', 'sql597', '2026-12-18 11:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_config` WHERE `config_key` = 'charge.arrears.warn_line');

-- 2) 欠费停费线（元）：达线且开停费时拦截择期检查 / 检验 / 治疗类新开医嘱
INSERT INTO `sys_config` (`config_id`, `config_name`, `config_key`, `config_value`, `config_type`, `is_system`, `remark`,
                          `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8930000000000585002, '住院欠费停费线（元）', 'charge.arrears.stop_line', '3000.00', 1, 1,
       '欠费达到该值且开启停费管控时，拦截检查 / 检验 / 治疗类新开医嘱',
       'sql597', '2026-12-18 11:00:00', 'sql597', '2026-12-18 11:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_config` WHERE `config_key` = 'charge.arrears.stop_line');

-- 3) 停费管控开关（1-开启 0-关闭）：缺省关闭，先提醒后停费
INSERT INTO `sys_config` (`config_id`, `config_name`, `config_key`, `config_value`, `config_type`, `is_system`, `remark`,
                          `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8930000000000585003, '住院欠费停费管控', 'charge.arrears.stop_enabled', '0', 1, 1,
       '停费管控开关（1-开启 0-关闭）；关闭时欠费只提示不拦截',
       'sql597', '2026-12-18 11:00:00', 'sql597', '2026-12-18 11:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_config` WHERE `config_key` = 'charge.arrears.stop_enabled');

-- 4) 停费费用类别（逗号分隔码值，对应 ArrearsFeeClassEnum）：药品 / 手术 / 输血永不拦截
INSERT INTO `sys_config` (`config_id`, `config_name`, `config_key`, `config_value`, `config_type`, `is_system`, `remark`,
                          `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8930000000000585004, '住院欠费停费费用类别', 'charge.arrears.stop_classes', '2,3,4', 1, 1,
       '被拦截的费用类别码值（2-检查 3-检验 4-治疗）；药品 / 手术 / 输血永不拦截',
       'sql597', '2026-12-18 11:00:00', 'sql597', '2026-12-18 11:00:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_config` WHERE `config_key` = 'charge.arrears.stop_classes');

-- 5) 旧表标注留档：判定已不读这一行，避免后来人改这里以为生效
UPDATE `biz_arrears_policy`
SET `remark`     = '597 起阈值改由 sys_config 的 charge.arrears.* 维护（参数设置 → 收费 / 欠费），本行仅留档，判定不再读取',
    `update_by`  = 'sql597',
    `update_time` = '2026-12-18 11:00:00'
WHERE `id` = 1;

COMMIT;

-- =====================================================================
-- 回查（期望值见注释）
-- =====================================================================
-- SELECT config_key, config_name, config_value, is_system FROM sys_config
--  WHERE config_key LIKE 'charge.arrears.%' ORDER BY config_key;
-- 期望 4 行：stop_classes=2,3,4 / stop_enabled=0 / stop_line=3000.00 / warn_line=1000.00
--
-- SELECT id, warn_line, stop_line, stop_enabled, stop_classes, remark FROM biz_arrears_policy WHERE id = 1;
-- 期望：remark 已含「597 起阈值改由 sys_config」；四个阈值列保留原值不动（历史留档）
