-- ----------------------------
-- 门诊输液站从「护士手录入座」改为「接医生已缴费处方签到」
-- 输液单记录来源处方与组合组、签到时刻，以及静脉输液费的计费结果
-- ----------------------------
ALTER TABLE `biz_outp_infusion`
    ADD COLUMN `prescription_id` bigint NULL COMMENT '来源处方ID',
    ADD COLUMN `prescription_no` varchar(64) NULL COMMENT '来源处方号',
    ADD COLUMN `combo_group` int NULL COMMENT '处方组合组号（一组=一瓶）',
    ADD COLUMN `regist_id` bigint NULL COMMENT '挂号ID（本次就诊）',
    ADD COLUMN `drug_detail` varchar(1000) NULL COMMENT '药品明细快照（药名/规格/单次剂量/数量）',
    ADD COLUMN `dept_name` varchar(100) NULL COMMENT '开单科室名称',
    ADD COLUMN `dept_id` bigint NULL COMMENT '开单科室ID（收入归属科室）',
    ADD COLUMN `doctor_name` varchar(50) NULL COMMENT '开单医师姓名',
    ADD COLUMN `sign_time` datetime NULL COMMENT '签到时间',
    ADD COLUMN `charge_status` tinyint NOT NULL DEFAULT '0' COMMENT '输液费计费状态（0-未计费 1-已计费 2-计费失败 3-无需计费）',
    ADD COLUMN `fee_record_id` bigint NULL COMMENT '记账行ID',
    ADD COLUMN `charge_amount` decimal(10,2) NULL COMMENT '输液费金额',
    ADD COLUMN `charge_fail_reason` varchar(500) NULL COMMENT '计费失败原因';

ALTER TABLE `biz_outp_infusion`
    ADD KEY `idx_outp_infusion_rx` (`prescription_id`, `combo_group`);

-- 组合组号：医生开方未填时按 0 归组，签到侧同口径
ALTER TABLE `biz_prescription_detail`
    MODIFY COLUMN `combo_group` int NULL COMMENT '组合组号（同一瓶内混配的药同组；空=整单默认一组）';