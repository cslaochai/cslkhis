-- 692 费用有效来源项目幂等唯一键
--
-- 背景：cssimlab 按「住院日 + 项目」补床日/护理/诊查费时，HIS 原先只有
--   先 SELECT、后 INSERT 的应用层判重。并发补账、多实例或请求重试时，两个事务
--   可能同时查不到旧行并分别插入，2026-12 开发库曾产生 4167 行重复待结算费用。
--
-- 口径：唯一键只约束「仍可作为有效正数费用参与判重」的行：
--   del_flag=0、amount>0、fee_status<>4、source_id/item_code 非空。
--   红冲负行 amount<0、全额红冲原行 fee_status=4、手工无来源行 source_id 为空，
--   生成列均为 NULL；MySQL 唯一索引允许多个 NULL，不影响红冲、重记和手工记账。
--   键中带 encounter_type/encounter_id，避免外部 sourceId 按住院日取模后跨就诊碰撞。
--
-- 执行前必须确认同一有效来源项目无重复：
--   SELECT encounter_type, encounter_id, source_type, source_id, item_code, COUNT(*)
--   FROM biz_fee_record
--   WHERE del_flag=0 AND amount>0 AND fee_status<>4
--     AND source_id IS NOT NULL AND item_code IS NOT NULL AND item_code<>''
--   GROUP BY encounter_type, encounter_id, source_type, source_id, item_code
--   HAVING COUNT(*) > 1;
--
-- book_id 为空的重复待结算行可直接物理清理；已进入账单的行必须先走账单/红冲流程，
-- 不能直接删除。

ALTER TABLE biz_fee_record
    ADD COLUMN fee_idem_key VARCHAR(160) GENERATED ALWAYS AS (
        CASE
            WHEN del_flag = 0
             AND amount > 0
             AND fee_status <> 4
             AND source_id IS NOT NULL
             AND item_code IS NOT NULL
             AND item_code <> ''
            THEN CONCAT_WS('#', encounter_type, encounter_id, source_type, source_id, item_code)
        END
    ) VIRTUAL COMMENT '有效来源项目幂等键（红冲/无来源行为NULL）',
    ALGORITHM = INSTANT;

ALTER TABLE biz_fee_record
    ADD UNIQUE KEY uk_fee_active_source_item (fee_idem_key),
    ALGORITHM = INPLACE, LOCK = NONE;

ANALYZE TABLE biz_fee_record;
