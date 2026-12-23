-- ============================================================
-- 614 抗菌药物处方权：状态收成「有效 / 取消」两档
-- ------------------------------------------------------------
-- 依据《抗菌药物临床应用管理办法》第二十六条：医师违规的处置手段只有「取消处方权」，
-- 法规里没有「暂停」这一档；限制特殊使用级的情形用「取消原授权 + 重新授予低级别」表达。
-- 因此枚举删 PAUSED(2)，字典停用 2 档，列注释同步。码值 3 沿用历史数据，不复用 2。
--
-- 代码侧同步（已改，随本次提交）：
--   his-core-common/enums/AntibioticAuthStatusEnum     删 PAUSED(2)
--   his-ms-pharmacy/AntibioticServiceImpl#authUpsert   状态合法性校验 + 取消必填原因
--   front/src/lib/antibiotic.js                        ANTIBIOTIC_AUTH_STATUS / _STATUS_TAG 去 2
--   front/src/views/pharmacy/AntibioticAuthEdit.vue    状态 radio 两档、取消原因必填
--   front/src/views/pharmacy/AntibioticAuthView.vue    职称列走 sys_hospital_title 字典翻译
-- ============================================================

-- §1 字典停用「暂停」档（软删，del_flag=1；库里该档位历史行数 = 0）
UPDATE `sys_dict_data`
SET `del_flag` = 1, `update_by` = 'admin', `update_time` = NOW()
WHERE `dict_type` = 'his_antibiotic_auth_status' AND `dict_value` = '2' AND `del_flag` = 0;

-- 「取消」排序提到 2（原来排第 3，中间空一格会让人以为还有一档）
UPDATE `sys_dict_data`
SET `dict_sort` = 2, `update_by` = 'admin', `update_time` = NOW()
WHERE `dict_type` = 'his_antibiotic_auth_status' AND `dict_value` = '3';

-- §2 列注释对齐（只改注释，不动数据）
ALTER TABLE `biz_antibiotic_auth`
    MODIFY COLUMN `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（1-有效 3-取消；2 为已废弃档位，勿再用）';
ALTER TABLE `biz_antibiotic_auth`
    MODIFY COLUMN `revoke_reason` varchar(500) COMMENT '取消原因';

-- §3 授权部门名统一：本院真名是「医务部」，历史行写的是「医务科」
UPDATE `biz_antibiotic_auth`
SET `authorize_org` = '医务部', `update_by` = 'admin', `update_time` = NOW()
WHERE `authorize_org` = '医务科';

-- §4 回查：状态分布应只剩 1 与 3
SELECT `status`, COUNT(*) AS cnt FROM `biz_antibiotic_auth` GROUP BY `status`;
SELECT `dict_value` AS v, `dict_label` AS l, `dict_sort` AS s, `del_flag` AS del
FROM `sys_dict_data` WHERE `dict_type` = 'his_antibiotic_auth_status' ORDER BY `dict_sort`;
