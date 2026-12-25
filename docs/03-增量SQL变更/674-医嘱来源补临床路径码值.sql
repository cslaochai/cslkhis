-- 674 医嘱来源补「4-临床路径」，与列注释/字典/枚举口径对齐
-- 背景：住院医生站「按路径开立」把路径日计划回填成医嘱后，医嘱来源要能事后统计"路径开立的医嘱"。
-- 口径：1-医生 2-模板 3-组套 4-临床路径（与 BizInpatientOrder.source、InpatientOrderUpsertDTO 的 @AllowedValues 一致）。
-- 幂等：字典行按 dict_type+dict_value 判重；列注释重复执行结果不变。
-- 执行后清理 his:perm:dict:*（字典缓存），字典页刷新即见。

SET NAMES utf8mb4;

START TRANSACTION;

ALTER TABLE biz_inpatient_order
    MODIFY COLUMN `source` tinyint NOT NULL DEFAULT '1' COMMENT '医嘱来源（1-医生 2-模板 3-组套 4-临床路径）';

INSERT INTO sys_dict_data (id, dict_type, dict_label, dict_value, dict_sort, css_class, list_class,
                           is_default, status, create_by, create_time, update_by, update_time,
                           del_flag, remark, is_system, css_style, list_style)
SELECT 891000000000000336, 'his_inpatient_order_source', '临床路径', '4', 4, NULL, NULL,
       0, 1, 'admin', '2026-12-25 00:00:00', 'admin', '2026-12-25 00:00:00',
       0, NULL, 1, 1, 1
WHERE NOT EXISTS (SELECT 1
                  FROM sys_dict_data
                  WHERE dict_type = 'his_inpatient_order_source'
                    AND dict_value = '4')
  AND NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE id = 891000000000000336);

COMMIT;
