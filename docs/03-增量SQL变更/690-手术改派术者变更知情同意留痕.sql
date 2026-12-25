-- ============================================================
-- 690 手术人员改派：术者变更「已重新取得患者书面同意」留痕（纸质签署，系统只登记状态）
-- 依据：《病历书写基本规范》手术记录须含手术者及助手姓名；
--       术者变更须重新取得患者或家属书面同意（纸质件随病历归档）。
-- 说明：患者签字走纸质，系统只登记「是否已重新签署」，不做电子签、不以未签拦截其他业务。
-- ============================================================

ALTER TABLE biz_operation_team_change
    ADD COLUMN consent_reconfirmed TINYINT NULL COMMENT '患者知情同意重新确认（0-未涉及（非术者变更） 1-已重新签署纸质同意书）' AFTER reason;

-- 回填历史行：非主刀变更一律 0；主刀变更按当时是否术前核对完成无法追溯，留 NULL 表示未登记
UPDATE biz_operation_team_change
SET consent_reconfirmed = 0
WHERE role_type <> 1
  AND consent_reconfirmed IS NULL;
