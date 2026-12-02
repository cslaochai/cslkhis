-- 451 设备分类补消毒供应与后勤保障（EquipmentCategoryEnum 新增 9/10）
-- 背景：灭菌器/内镜洗消机、医用纯水、UPS/配电此前挂在 7-其他设备，维修保养口径分不开。
-- 字典是 EquipmentCategoryEnum 的镜像，码值文案逐字一致；改码值必须同步这里与 sys_equipment.category 列注释。

-- ① 字典行（id 显式给，sys_dict_data.id 非自增）
INSERT INTO sys_dict_data (id, dict_type, dict_label, dict_value, dict_sort, is_default, status, create_by, create_time, update_by, update_time, del_flag, dict_source, create_by_id, update_by_id)
SELECT 891000000000009011, 'his_equipment_category', '消毒供应设备', '9', 9, 0, 1, 'admin', NOW(), 'admin', NOW(), 0, 1, 1, 1
 WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='his_equipment_category' AND dict_value='9');

INSERT INTO sys_dict_data (id, dict_type, dict_label, dict_value, dict_sort, is_default, status, create_by, create_time, update_by, update_time, del_flag, dict_source, create_by_id, update_by_id)
SELECT 891000000000009012, 'his_equipment_category', '后勤保障设备', '10', 10, 0, 1, 'admin', NOW(), 'admin', NOW(), 0, 1, 1, 1
 WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='his_equipment_category' AND dict_value='10');

-- ② 台账归类（450 登记的 12 台）
UPDATE sys_equipment SET category = 9, update_by = 'admin', update_time = NOW()
 WHERE del_flag = 0 AND equipment_code IN ('EQ111','EQ112','EQ113','EQ114','EQ117','EQ118');

UPDATE sys_equipment SET category = 10, update_by = 'admin', update_time = NOW()
 WHERE del_flag = 0 AND equipment_code IN ('EQ122','EQ123','EQ124','EQ128','EQ129','EQ130');

-- 列注释（sys_equipment.category）口径：
-- 1-大型影像 2-检验分析 3-生命支持 4-手术室 5-监护急救 6-康复理疗 7-其他 8-物流 9-消毒供应 10-后勤保障
