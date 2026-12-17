-- =====================================================================
-- 539-门诊处置单上游开单与收费前置
--
-- 背景：门诊治疗室原来是"治疗室自己开疗程、打卡那一刻才记账"，
--   系统里没有任何上游单据把患者指到治疗室，费用也是做完才收（后付费）。
--   真实医院是「接诊医生开处置单 → 收费窗口/自助机缴费 → 治疗室接单执行」，
--   即门诊处置必须收费前置。
--
-- 本文件只做结构与非代码资产的变更，代码侧配套改动：
--   1) biz_treatment_apply.pay_status 参与打卡闸门（未缴费不允许执行）
--   2) 开单即生成按次 L1 记账行（source_id = biz_treatment_record.record_id）
--   3) 收费成功 → SourceAdvanceServiceImpl 推 pay_status=1（已缴费）
--
-- 幂等：ADD COLUMN 通过 information_schema 判重，重跑不报 1060。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. 治疗申请：缴费状态 + 开单来源
-- ---------------------------------------------------------------------
SET @db := DATABASE();

SET @sql := (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `biz_treatment_apply` ADD COLUMN `pay_status` tinyint NOT NULL DEFAULT 1 COMMENT ''缴费状态（0-待缴费 1-已缴费）'' AFTER `apply_status`',
    'SELECT ''pay_status 已存在，跳过''')
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'biz_treatment_apply' AND COLUMN_NAME = 'pay_status');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql := (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `biz_treatment_apply` ADD COLUMN `source` tinyint NOT NULL DEFAULT 2 COMMENT ''开单来源（1-医生申请 2-治疗室代录）'' AFTER `pay_status`',
    'SELECT ''source 已存在，跳过''')
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'biz_treatment_apply' AND COLUMN_NAME = 'source');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 存量行是"后付费"口径，历史已记的账没走缴费推进，统一置已缴费，避免历史单集体卡在待缴费
UPDATE `biz_treatment_apply` SET `pay_status` = 1 WHERE `pay_status` = 0 AND `done_times` > 0;

-- ---------------------------------------------------------------------
-- 2. 按次流水：计费状态补 4-已红冲（取消未执行次数时冲掉未结算的账）
-- ---------------------------------------------------------------------
ALTER TABLE `biz_treatment_record`
  MODIFY COLUMN `charge_status` tinyint NOT NULL DEFAULT 0 COMMENT '计费状态（0-未计费 1-已计费 2-计费失败 3-无需计费 4-已红冲）';

-- ---------------------------------------------------------------------
-- 3. 医生开处置单：给「医生」角色授 门诊治疗室(206) 的查看 + 新增
--    只授 list/add：医生开单与撤回，执行（打卡/改期/补记）仍在护士手里。
--    id 段 53900000… 为本文件专属，防御按 (role_id, menu_id) 唯一键 + id 双判。
-- ---------------------------------------------------------------------
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 5390000000000000001, 2, 206, 'sql539', NOW(), 'sql539', NOW(), 0, 0
WHERE EXISTS (SELECT 1 FROM `sys_role` WHERE `id` = 2 AND `role_code` = '10013')
  AND EXISTS (SELECT 1 FROM `sys_menu` WHERE `id` = 206)
  AND NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 2 AND `menu_id` = 206)
  AND NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `id` = 5390000000000000001);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 5390000000000000002, 2, 2012, 'sql539', NOW(), 'sql539', NOW(), 0, 0
WHERE EXISTS (SELECT 1 FROM `sys_role` WHERE `id` = 2 AND `role_code` = '10013')
  AND EXISTS (SELECT 1 FROM `sys_menu` WHERE `id` = 2012)
  AND NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 2 AND `menu_id` = 2012)
  AND NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `id` = 5390000000000000002);

-- 跑完回查（应 2 行）：
-- SELECT role_id, menu_id FROM sys_role_menu WHERE id IN (5390000000000000001, 5390000000000000002);
-- 清权限缓存（TTL 10 分钟兜底）：
--   redis-cli --scan --pattern 'his:perm:role:*' | xargs -r redis-cli del