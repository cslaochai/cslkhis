-- 700-门诊慢特病申请审批流
-- 医生/窗口提交申请（reg_status=0），医保审核通过后生成有效待遇（reg_status=1）；
-- 已生效待遇退出使用「终止」（reg_status=2），申请不合格使用「驳回」（reg_status=3）。

ALTER TABLE `biz_yb_chronic_reg`
    MODIFY COLUMN `register_emp_name` varchar(64) NULL COMMENT '备案经办人姓名（审核通过时回填）',
    MODIFY COLUMN `register_date` date NULL COMMENT '备案日期（审核通过时回填）',
    MODIFY COLUMN `valid_start` date NULL COMMENT '待遇生效日（审核通过时回填）',
    MODIFY COLUMN `valid_end_key` date NULL COMMENT '唯一键辅助列 = COALESCE(valid_end,9999-12-31)',
    MODIFY COLUMN `reg_status` tinyint NOT NULL DEFAULT '0' COMMENT '状态（0-待审核 1-有效 2-已终止 3-已驳回）',
    ADD COLUMN `source_type` tinyint NOT NULL DEFAULT '2' COMMENT '申请来源（1-医生申请 2-窗口受理）' AFTER `reg_no`,
    ADD COLUMN `applicant_emp_id` bigint NULL COMMENT '申请人ID' AFTER `source_type`,
    ADD COLUMN `applicant_name` varchar(64) NULL COMMENT '申请人姓名' AFTER `applicant_emp_id`,
    ADD COLUMN `apply_dept_id` bigint NULL COMMENT '申请科室ID' AFTER `applicant_name`,
    ADD COLUMN `apply_dept_name` varchar(100) NULL COMMENT '申请科室名称' AFTER `apply_dept_id`,
    ADD COLUMN `submit_time` datetime NULL COMMENT '申请提交时间' AFTER `apply_dept_name`,
    ADD KEY `idx_chronic_applicant` (`applicant_emp_id`, `reg_status`);

INSERT INTO `sys_dict_data`
(`id`, `dict_type`, `dict_label`, `dict_value`, `dict_sort`, `dict_class`, `list_class`, `is_default`, `status`,
 `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`, `dict_source`, `create_by_id`, `update_by_id`)
VALUES
(891630000000000194, 'his_yb_chronic_status', '待审核', '0', 0, NULL, 'warning', 0, 1,
 'sql700', now(), 'sql700', now(), 0, NULL, 1, 1, 1)
ON DUPLICATE KEY UPDATE `dict_label` = VALUES(`dict_label`),
                        `dict_sort` = VALUES(`dict_sort`),
                        `list_class` = VALUES(`list_class`),
                        `update_by` = 'sql700',
                        `update_time` = now();

UPDATE `sys_dict_data`
SET `dict_label` = '已终止', `update_by` = 'sql700', `update_time` = now()
WHERE `dict_type` = 'his_yb_chronic_status' AND `dict_value` = '2';

UPDATE `sys_menu`
SET `menu_name` = '慢特病申请-窗口受理',
    `menu_key` = 'finance.insuranceChronic.register',
    `permission` = 'finance:insuranceChronic:register',
    `is_visible` = 0,
    `update_by` = 'sql700',
    `update_time` = now()
WHERE `id` = 2628;

UPDATE `sys_menu`
SET `menu_name` = '慢特病申请-驳回/待遇终止',
    `is_visible` = 0,
    `update_by` = 'sql700',
    `update_time` = now()
WHERE `id` = 2629;

INSERT INTO `sys_menu`
(`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`, `icon`, `permission`,
 `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`, `create_by`, `create_time`, `update_by`,
 `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
VALUES
(9210000000000079301, '慢特病申请-审核通过', 1011, 3, 3, NULL, NULL,
 'finance.insuranceChronic.audit', NULL, 'finance:insuranceChronic:audit',
 0, 1, 1, 0, 1, 'sql700', now(), 'sql700', now(), 0, NULL, 1, 1),
(9210000000000079302, '慢特病病种目录-维护', 2923, 1, 3, NULL, NULL,
 'finance.chronicCatalog.edit', NULL, 'finance:chronicCatalog:edit',
 0, 1, 1, 0, 1, 'sql700', now(), 'sql700', now(), 0, NULL, 1, 1)
ON DUPLICATE KEY UPDATE `menu_name` = VALUES(`menu_name`),
                        `parent_id` = VALUES(`parent_id`),
                        `permission` = VALUES(`permission`),
                        `is_visible` = VALUES(`is_visible`),
                        `status` = VALUES(`status`),
                        `del_flag` = 0,
                        `update_by` = 'sql700',
                        `update_time` = now();

INSERT INTO `sys_role_menu`
(`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
VALUES
(9210000000000079311, 16, 9210000000000079301, 'sql700', now(), 'sql700', now(), 1, 1),
(9210000000000079312, 16, 9210000000000079302, 'sql700', now(), 'sql700', now(), 1, 1)
ON DUPLICATE KEY UPDATE `update_by` = 'sql700', `update_time` = now();
