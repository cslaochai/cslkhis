-- 547-病危重通知补齐上级审签并接入医生站患者上下文
-- 背景：病危重通知此前只有「告知医师本人签发 + 上级科主任复签」，表单只能在通知书页里自己选患者，医生站/住院病历
--       看不到入口；且未设上级审签，告知只有本人一层签名，不符合《病历书写基本规范》主治及以上医师审核签名的要求。
-- 改动：
--   1) biz_critical_notice 增上级审签六列：senior_doctor_id / senior_doctor_name / senior_review_time /
--      senior_sign_status / senior_sign_id / senior_signed_time。
--   2) 流程：草稿（医师岗填写）→ 告知医师本人电子签名签发 → 主治及以上上级医师电子签名审签（非本人）
--      → 家属手写签名签收 → 两联回执打印；未完成上级审签不得记录家属签收。
--   3) 已签发的历史单（notice_status=2）senior_sign_status 默认 0，按新口径待在医生站/通知书页补上级审签。
-- 影响：biz_critical_notice 增 6 列（均有默认值/可空，回滚只需 DROP 列）；不改状态字典、不改菜单按钮。

ALTER TABLE biz_critical_notice
  ADD COLUMN senior_doctor_id   bigint COMMENT '上级审签医师ID' AFTER signed_time,
  ADD COLUMN senior_doctor_name varchar(50) COMMENT '上级审签医师姓名' AFTER senior_doctor_id,
  ADD COLUMN senior_review_time datetime COMMENT '上级审签时间' AFTER senior_doctor_name,
  ADD COLUMN senior_sign_status tinyint NOT NULL DEFAULT '0' COMMENT '上级审签电子签名状态（0-未签名 1-已签名 2-签名已作废）' AFTER senior_review_time,
  ADD COLUMN senior_sign_id     bigint COMMENT '上级审签有效签名ID' AFTER senior_sign_status,
  ADD COLUMN senior_signed_time datetime COMMENT '上级审签签名时刻' AFTER senior_sign_id;

-- 回查
-- SELECT column_name, column_type, column_default, column_comment
--   FROM information_schema.COLUMNS
--  WHERE table_schema = 'hn_biz_his' AND table_name = 'biz_critical_notice'
--    AND column_name LIKE 'senior_%' ORDER BY ordinal_position;