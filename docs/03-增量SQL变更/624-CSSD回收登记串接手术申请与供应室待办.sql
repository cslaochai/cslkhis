-- 624-CSSD 回收登记串接手术申请与供应室待办
--
-- 背景：
--   器械包回收原是孤儿流程：手术清点单（biz_operation_count）只数件数、不带包条码，
--   护士「申请回收」手工填包名且不挂任何来源单据，供应室「器械回收登记」又能独立建包，
--   两端谁也不知道对方在说什么。本脚本给器械包补来源单据与申请批次，让「哪台手术的包、
--   谁交的、谁收的」落在同一行上；回收确认按申请批次核销，批次收齐后闭环供应室待办。
--
-- 口径：
--   · source_type 码值：0-无来源单据（临床常规回收，护士手填包名）、1-手术申请（护士站按台次
--     发起回收申请）、2-供应室直收（备用包周转/临时加包/外来器械/首次建档）；与
--     com.his.common.enums.CssdSourceTypeEnum 逐字一致。
--   · apply_group_no 为纯数字（yyyyMMdd + 6 位流水），同一批次多只包共用；待办 bizId 直接用它，
--     不走字符串转数字的解析兜底。
--   · apply_qty 记同批申请包数，供应室逐只回收确认，未确认的包停在 0-待回收 = 如实表达「还差一只没收到」。
--   · diff_note 记回收交接差异（缺件/破损/临时加包），回收确认时可填，写进追溯节点备注。
--
-- 回滚：
--   ALTER TABLE biz_cssd_pack DROP COLUMN source_type, DROP COLUMN source_id, DROP COLUMN source_no,
--     DROP COLUMN source_desc, DROP COLUMN apply_group_no, DROP COLUMN apply_qty, DROP COLUMN diff_note;
--   DROP INDEX idx_bcp_apply_group ON biz_cssd_pack; DROP INDEX idx_bcp_source ON biz_cssd_pack;
--
-- 存量行 source_type 默认 0（供应室直收），与改造前的行为一致，不洗数据。

START TRANSACTION;

ALTER TABLE `biz_cssd_pack`
  ADD COLUMN `source_type` tinyint NOT NULL DEFAULT '0' COMMENT '来源单据类型（0-无来源单据 1-手术申请 2-供应室直收）' AFTER `status`,
  ADD COLUMN `source_id` bigint COMMENT '来源单据ID（手术申请单ID）' AFTER `source_type`,
  ADD COLUMN `source_no` varchar(32) COMMENT '来源单据号（快照）' AFTER `source_id`,
  ADD COLUMN `source_desc` varchar(200) COMMENT '来源摘要（患者/手术名称快照）' AFTER `source_no`,
  ADD COLUMN `apply_group_no` varchar(20) COMMENT '回收申请批次号（同次申请多只包共用）' AFTER `source_desc`,
  ADD COLUMN `apply_qty` int COMMENT '同批申请包数' AFTER `apply_group_no`,
  ADD COLUMN `diff_note` varchar(500) COMMENT '回收交接差异说明' AFTER `apply_qty`,
  ADD KEY `idx_bcp_apply_group` (`apply_group_no`),
  ADD KEY `idx_bcp_source` (`source_type`, `source_id`);

COMMIT;

-- 回查 1：列与注释（期望 7 列，source_type 在 status 之后）
-- SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT, COLUMN_COMMENT
-- FROM information_schema.COLUMNS
-- WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'biz_cssd_pack'
--   AND COLUMN_NAME IN ('source_type','source_id','source_no','source_desc','apply_group_no','apply_qty','diff_note')
-- ORDER BY ORDINAL_POSITION;

-- 回查 2：索引（期望 2 条）
-- SHOW INDEX FROM biz_cssd_pack WHERE Key_name IN ('idx_bcp_apply_group','idx_bcp_source');
