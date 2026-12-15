-- =====================================================================
-- 519-手术间装备台账备注口径统一.sql
--
-- 背景（518 收尾）：518 补齐 OR07~OR20 共 154 行后，OR01~OR06 的 48 行备注还留着
--   “台账未按间建档（配置缺口）”，与实际相反——每间都已成行，无影灯/手术台/吊塔
--   还有实物编号（EQ0xx），缺的是设备编码/贴码，不是台账。
-- 真实医院口径：台账（在哪间、几台）与资产编码（贴码、可扫码盘）是两件事，
--   未贴码写“待贴码”，只有确实没有这条记录才叫“未建档”。
--
-- 本次统一为三档：
--   ① 医用氧气终端 → “区域报警覆盖：<覆盖本间的手术部支路点号>”（与 518 同口径）
--   ② 其余有 equipment_code 的行 → 保留原“N号手术间在册”
--   ③ 其余无 equipment_code 的行 → “设备在册，设备编码待贴码”
--
-- 幂等：全部按条件覆盖，可重复执行；不新增/删除行。
-- 执行后回查：SELECT remark, COUNT(*) FROM biz_operation_room_equipment GROUP BY remark;
--   期望不再出现“配置缺口”字样。
-- =====================================================================

-- ① 氧气终端：指向覆盖本间的手术部区域报警点（OR01-04→3F、OR05-10→4F、OR11-16→5F、
--    OR17-19→6F 日间、OR20→6F 感染独立支路）
UPDATE `biz_operation_room_equipment` e
  JOIN `sys_operation_room` r ON r.id = e.room_id
SET e.remark = CASE
    WHEN r.room_code IN ('OR01','OR02','OR03','OR04') THEN '区域报警覆盖：GAS-OR-3F'
    WHEN r.room_code IN ('OR05','OR06','OR07','OR08','OR09','OR10') THEN '区域报警覆盖：GAS-OR-4F'
    WHEN r.room_code IN ('OR11','OR12','OR13','OR14','OR15','OR16') THEN '区域报警覆盖：GAS-OR-5F'
    WHEN r.room_code IN ('OR17','OR18','OR19') THEN '区域报警覆盖：GAS-OR-6FD'
    WHEN r.room_code = 'OR20' THEN '区域报警覆盖：GAS-OR-6FI'
    ELSE e.remark END
WHERE e.item_name = '医用氧气终端'
  AND e.remark LIKE '%配置缺口%';

-- ② 无设备编码的行：设备在册、编码待贴码（不再写“未建档”，那是把贴码进度说成台账缺失）
UPDATE `biz_operation_room_equipment` e
SET e.remark = '设备在册，设备编码待贴码'
WHERE e.item_name <> '医用氧气终端'
  AND (e.equipment_code IS NULL OR e.equipment_code = '')
  AND (e.remark IS NULL OR e.remark LIKE '%配置缺口%' OR e.remark LIKE '%待补%');

-- 回查
SELECT 'oxygen' AS kind, remark, COUNT(*) AS n FROM `biz_operation_room_equipment`
 WHERE item_name = '医用氧气终端' GROUP BY remark;
SELECT 'others' AS kind, remark, COUNT(*) AS n FROM `biz_operation_room_equipment`
 WHERE item_name <> '医用氧气终端' GROUP BY remark;
SELECT COUNT(*) AS still_gap FROM `biz_operation_room_equipment` WHERE remark LIKE '%配置缺口%';
