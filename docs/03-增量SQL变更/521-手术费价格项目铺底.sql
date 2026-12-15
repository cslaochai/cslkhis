-- =====================================================================
-- 521-手术费价格项目铺底（手术费进入价表 + 费用大类新增 9-手术费）
-- 日期：2026-12-15
--
-- 背景：本系统此前只有麻醉费（AN001~AN008 建在 sys_treatment_item 里），
--   手术本身的费用一分没有——手术这个业务动作全部收入 = 麻醉费，
--   于是 BI 驾驶舱「近 30 日收入 TOP 科室」里只剩麻醉那一块，真实外科科室被压在下面。
--
-- 处置：
--   ① sys_dict_data 增加收费大类 9-手术费（his_charge_item_type）；
--   ② sys_treatment_item 增加 4 条手术费项目 OP_L1~OP_L4，按手术级别计价，
--      作为「术式 ↔ 收费项目」对照建好之前的兜底路径（代码取价顺序：实际术式码 →
--      计划术式码 → OP_L{级别}）。
--
-- 价格说明：下面的 600 / 1500 / 2800 / 4200 是**演示铺底价**，不是任何官方价——
--   真实手术费按省级《医疗服务价格项目》收取（湖南由省医保局制定省级基准、地市浮动执行，
--   手术类还带加收项：儿童、80 岁以上、特殊部位、四级手术系数等）。
--   正式上线前必须按湘医保发手术类项目文件逐条替换，并保留 sys_price_change_history 调价留痕。
--
-- 幂等：两条 INSERT 都带 NOT EXISTS，重复执行不会产生重复行。
-- =====================================================================

SET NAMES utf8mb4;

-- ① 收费大类字典：9-手术费（PaymentItemTypeEnum.SURGERY）
INSERT INTO `sys_dict_data` (`id`, `dict_type`, `dict_label`, `dict_value`, `dict_sort`,
                             `status`, `create_by`, `create_time`, `update_by`, `update_time`,
                             `del_flag`, `remark`, `dict_source`)
SELECT 89000000000000909, 'his_charge_item_type', '手术费', '9', 9,
       1, 'sql521', NOW(), 'sql521', NOW(),
       0, '手术本身的技术劳务收费，不含麻醉（麻醉另记 7-治疗）', 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_data`
                  WHERE `dict_type` = 'his_charge_item_type' AND `dict_value` = '9' AND `del_flag` = 0);

-- ② 手术费价格项目：按手术级别分档
INSERT INTO `sys_treatment_item` (`id`, `item_code`, `item_name`, `item_type`, `station_kind`, `dept_id`,
                                  `price`, `duration`, `usage_method`, `status`,
                                  `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`)
SELECT * FROM (
  SELECT 89000000000000401 AS id, 'OP_L1' AS item_code, '一级手术费' AS item_name, 5 AS item_type, 9 AS station_kind,
         101 AS dept_id, 600.00 AS price, 0 AS duration,
         '按手术级别计价：一级手术（风险与难度低、操作简单）' AS usage_method, 1 AS status,
         'sql521' AS create_by, NOW() AS create_time, 'sql521' AS update_by, NOW() AS update_time,
         0 AS del_flag, '演示铺底价，正式按省级医疗服务价格项目文件执行' AS remark
  UNION ALL SELECT 89000000000000402, 'OP_L2', '二级手术费', 5, 9, 101, 1500.00, 0,
         '按手术级别计价：二级手术（有一定风险与难度）', 1,
         'sql521', NOW(), 'sql521', NOW(), 0, '演示铺底价，正式按省级医疗服务价格项目文件执行'
  UNION ALL SELECT 89000000000000403, 'OP_L3', '三级手术费', 5, 9, 101, 2800.00, 0,
         '按手术级别计价：三级手术（风险高、过程复杂、难度大）', 1,
         'sql521', NOW(), 'sql521', NOW(), 0, '演示铺底价，正式按省级医疗服务价格项目文件执行'
  UNION ALL SELECT 89000000000000404, 'OP_L4', '四级手术费', 5, 9, 101, 4200.00, 0,
         '按手术级别计价：四级手术（风险极高、过程复杂、难度极大）', 1,
         'sql521', NOW(), 'sql521', NOW(), 0, '演示铺底价，正式按省级医疗服务价格项目文件执行'
) t
WHERE NOT EXISTS (SELECT 1 FROM `sys_treatment_item` WHERE `item_code` = 'OP_L1' AND `del_flag` = 0);

-- 回查
SELECT item_code, item_name, price, status FROM `sys_treatment_item`
WHERE item_code LIKE 'OP_L%' AND del_flag = 0 ORDER BY item_code;

SELECT dict_label, dict_value FROM `sys_dict_data`
WHERE dict_type = 'his_charge_item_type' AND del_flag = 0 ORDER BY dict_sort;