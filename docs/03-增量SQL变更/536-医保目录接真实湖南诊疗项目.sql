-- 诊疗/检查项目切换为湖南省医疗服务价格项目目录（2024年版）真实国家项目代码
-- 数据源：湘医保发〔2024〕14号附件1，共 4465 项；本文件只落地院内实际使用的项目
-- 真实码形如 002103000000001（15位），替代此前编造的 011102020010000 系列

START TRANSACTION;

-- 1. 清理此前编造的诊疗类目录（type3）
DELETE FROM biz_yb_catalog WHERE catalog_type = 3;

-- 2. 写入真实国家项目（去重后 103 条）
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000001, 3, '001204000010000', '肌肉注射', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 120400001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000002, 3, '001204000020000', '静脉注射', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 120400002', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000003, 3, '001204000060000', '静脉输液', NULL, '组', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 120400006', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000004, 3, '001204000100000', '静脉穿刺置管术', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 120400010', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000005, 3, '001204000110000', '中心静脉穿刺置管术', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 120400011', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000006, 3, '001204000090000', '静脉切开置管术', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 120400009', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000007, 3, '001204000070000', '小儿头皮静脉输液', NULL, '组', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 120400007', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000008, 3, '001204000120000', '动脉穿刺置管术', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 120400012', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000009, 3, '001206000020000', '大换药', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 120600002', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000010, 3, '001206000030000', '中换药', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 120600003', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000011, 3, '001206000040000', '小换药', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 120600004', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000012, 3, '001205000010000', '大清创缝合', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 120500001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000013, 3, '001205000020000', '中清创缝合', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 120500002', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000014, 3, '001205000030000', '小清创缝合', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 120500003', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000015, 3, '003316020010000', '脓肿切开引流术', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 331602001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000016, 3, '001216000010000', '导尿', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 121600001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000017, 3, '001216000020000', '膀胱冲洗', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 121600002', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000018, 3, '001215000010000', '灌肠', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 121500001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000019, 3, '001209000010000', '胃肠减压', NULL, '日', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 120900001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000020, 3, '001208000010000', '鼻饲管置管', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 120800001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000021, 3, '001201000110000', '吸痰护理', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 120100011', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000022, 3, '001207000010000', '雾化吸入', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 120700001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000023, 3, '001203000010000', '氧气吸入', NULL, '小时', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 120300001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000024, 3, '003106030010000', '呼吸机辅助呼吸', NULL, '小时', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310603001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000025, 3, '003301000120000', '心肺复苏术', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 330100012', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000026, 3, '003107020170000', '心脏电除颤术', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310702017', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000027, 3, '003107020050000', '临时起搏器安置术', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310702005', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000028, 3, '003107020220000', '心包穿刺术', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310702022', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000029, 3, '003106040050000', '胸腔穿刺术', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310604005', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000030, 3, '003109050010000', '腹腔穿刺术', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310905001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000031, 3, '003101000160000', '腰椎穿刺术', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310100016', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000032, 3, '003108000010000', '骨髓穿刺术', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310800001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000033, 3, '003401000010000', '红外线治疗', NULL, '每个照射区', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 340100001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000034, 3, '003401000040000', '紫外线治疗', NULL, '每个照射区', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 340100004', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000035, 3, '003401000100000', '中频脉冲电治疗', NULL, '每部位', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 340100010', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000036, 3, '003401000090000', '低频脉冲治疗', NULL, '每部位', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 340100009', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000037, 3, '002203010010000', '彩色多普勒超声常规检查', NULL, '部位', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 220301001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000038, 3, '003402000200000', '运动疗法', NULL, '45分钟/次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 340200020', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000039, 3, '003402000310000', '作业疗法', NULL, '45分钟/次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 340200031', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000040, 3, '003402000340000', '言语训练', NULL, '30分钟/次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 340200034', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000041, 3, '003402000240000', '平衡功能训练', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 340200024', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000042, 3, '003401000240000', '气压治疗', NULL, '每部位', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 340100024', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000043, 3, '004100000060000', '中药熏洗治疗', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 410000006', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000044, 3, '004300000010000', '普通针刺', NULL, '5个穴位', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 430000001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000045, 3, '004300000020000', '温针', NULL, '5个穴位', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 430000002', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000046, 3, '004400000040000', '拔罐疗法', NULL, '3罐', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 440000004', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000047, 3, '004500000010000', '落枕推拿治疗', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 450000001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000048, 3, '004300000220000', '穴位注射', NULL, '二个穴位', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 430000022', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000049, 3, '004700000120000', '刮痧治疗', NULL, '每个部位', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 470000012', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000050, 3, '001201000140000', '一般专项护理', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 120100014', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000051, 3, '001201000120000', '造瘘护理', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 120100012', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000052, 3, '001201000130000', '动静脉置管护理', NULL, '日', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 120100013', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000053, 3, '002503020010000', '葡萄糖测定', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 250302001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000054, 3, '003102080010000', '胰岛素泵持续皮下注射胰岛素', NULL, '小时', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310208001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000055, 3, '001204000060100', '静脉输液（输血）', NULL, '袋', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 330100020', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000056, 3, '003110000060000', '血液透析', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 311000006', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000057, 3, '003110000100000', '血液灌流', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 311000010', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000058, 3, '003110000110000', '连续性血液净化', NULL, '小时', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 311000011', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000059, 3, '003106070010000', '高压氧舱治疗', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310607001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000060, 3, '003107010010000', '常规心电图检查', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310701001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000061, 3, '003402000380000', '认知知觉功能障碍训练', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 340200038', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000062, 3, '003104010020000', '纯音听阈测定', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310401002', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000063, 3, '003301000050000', '全身麻醉', NULL, '2小时', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 330100005', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000064, 3, '003301000030000', '椎管内麻醉', NULL, '2小时', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 330100003', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000065, 3, '003301000020000', '神经阻滞麻醉', NULL, '2小时', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 330100002', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000066, 3, '003301000010000', '局部浸润麻醉', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 330100001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000067, 3, '003301000150000', '麻醉中监测', NULL, '小时', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310701033', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000068, 3, '003301000130000', '气管插管术', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 330100013', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000069, 3, '003401000210000', '蜡疗', NULL, '每部位', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 340100021', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000070, 3, '003402000370000', '吞咽功能障碍训练', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 340200037', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000071, 3, '001109000010300', '普通病房床位费（三人间）', NULL, '日', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 110900002', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000072, 3, '001201000030000', 'Ⅰ级护理', NULL, '日', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 120100003', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000073, 3, '001102000050000', '住院诊查费', NULL, '日', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 110200007', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000074, 3, '003107010080000', '遥测心电监护', NULL, '小时', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310701008', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000075, 3, '002101020150000', '数字化摄影（DR）', NULL, '曝光次数', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 210102015', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000076, 3, '002103000000001', 'X线计算机体层（CT）扫描（使用螺旋扫描酌情加收）', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 210300001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000077, 3, '002102000010000', '磁共振平扫', NULL, '每部位', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 210200001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000078, 3, '002203010020000', '浅表器官彩色多普勒超声检查', NULL, '每个部位', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 220301002', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000079, 3, '002206000040000', '心脏彩色多普勒超声', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 220600004', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000080, 3, '003107010030000', '动态心电图', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310701003', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000081, 3, '003107010100000', '心电图踏车负荷试验', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310701010', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000082, 3, '003109020050000', '纤维胃十二指肠镜检查', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310902005', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000083, 3, '003109030050000', '纤维结肠镜检查', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310903005', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000084, 3, '003106050020000', '纤维支气管镜检查', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310605002', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000085, 3, '002103000020000', 'X线计算机体层（CT）增强扫描', NULL, '每个部位', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 210300002', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000086, 3, '002102000020000', '磁共振增强扫描', NULL, '每部位', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 210200002', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000087, 3, '002203020030000', '颈部血管彩色多普勒超声', NULL, '二根血管', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 220302003', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000088, 3, '003104030090000', '纤维喉镜检查', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310403009', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000089, 3, '003110000340000', '膀胱镜尿道镜检查', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 311000034', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000090, 3, '002101020130000', '乳腺钼靶摄片8×10吋', NULL, '片数', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 210102013', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000091, 3, '003109030030000', '经十二指肠镜胆道结石取出术', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310903003', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000092, 3, '003101000010000', '脑电图', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310100001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000093, 3, '003112010040000', '阴道镜检查', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 311201004', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000094, 3, '002203020060000', '四肢血管彩色多普勒超声', NULL, '二根血管', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 220302006', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000095, 3, '003109030140000', '胶囊内镜检查', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310902010', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000096, 3, '002101010020000', '食管钡餐透视', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 210101002', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000097, 3, '002101030170000', '钡灌肠大肠造影', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 210103017', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000098, 3, '002101030310000', '子宫输卵管碘油造影', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 210103031', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000099, 3, '002203020010000', '颅内段血管彩色多普勒超声', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 220302001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000100, 3, '002302000550000', '骨密度测定', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 230200055', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000101, 3, '003106020010000', '床边简易肺功能测定', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310602001', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000102, 3, '003103000530000', '眼底照相', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310300053', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;
INSERT INTO biz_yb_catalog (id, catalog_type, yb_code, yb_name, spec, unit, dosage_form, insurance_level, pay_ratio, effective_date, status, remark, create_by, create_time, del_flag)
VALUES (7321030000000000103, 3, '433107010520000', 'pp-1000动脉硬化及血管病检测', NULL, '次', NULL, 1, 100.00, '2024-05-01', 1, '湖南省医疗服务价格项目目录（2024年版）·地方码 310701029', 'admin', NOW(), 0)
ON DUPLICATE KEY UPDATE yb_name = VALUES(yb_name), unit = VALUES(unit), remark = VALUES(remark), del_flag = 0;

-- 3. 院内项目 → 真实国家项目代码（如已有对照则更新，否则插入）
UPDATE biz_yb_mapping SET yb_code = '001204000010000', item_name = '肌肉注射', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR001';
UPDATE biz_yb_mapping SET yb_code = '001204000010000', item_name = '皮下注射', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR002';
UPDATE biz_yb_mapping SET yb_code = '001204000020000', item_name = '静脉注射', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR003';
UPDATE biz_yb_mapping SET yb_code = '001204000060000', item_name = '静脉输液(每组)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR004';
UPDATE biz_yb_mapping SET yb_code = '001204000100000', item_name = '静脉留置针穿刺置管', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR005';
UPDATE biz_yb_mapping SET yb_code = '001204000100000', item_name = 'PICC置管术', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR006';
UPDATE biz_yb_mapping SET yb_code = '001204000110000', item_name = '中心静脉置管术(CVC)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR007';
UPDATE biz_yb_mapping SET yb_code = '001204000090000', item_name = '静脉切开术', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR008';
UPDATE biz_yb_mapping SET yb_code = '001204000070000', item_name = '头皮静脉穿刺', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR009';
UPDATE biz_yb_mapping SET yb_code = '001204000010000', item_name = '静脉采血', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR010';
UPDATE biz_yb_mapping SET yb_code = '001204000120000', item_name = '动脉采血', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR011';
UPDATE biz_yb_mapping SET yb_code = '001206000020000', item_name = '换药(大)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR012';
UPDATE biz_yb_mapping SET yb_code = '001206000030000', item_name = '换药(中)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR013';
UPDATE biz_yb_mapping SET yb_code = '001206000040000', item_name = '换药(小)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR014';
UPDATE biz_yb_mapping SET yb_code = '001205000010000', item_name = '清创缝合(大)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR017';
UPDATE biz_yb_mapping SET yb_code = '001205000020000', item_name = '清创缝合(中)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR018';
UPDATE biz_yb_mapping SET yb_code = '001205000030000', item_name = '清创缝合(小)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR019';
UPDATE biz_yb_mapping SET yb_code = '003316020010000', item_name = '脓肿切开引流术', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR020';
UPDATE biz_yb_mapping SET yb_code = '001216000010000', item_name = '导尿术', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR021';
UPDATE biz_yb_mapping SET yb_code = '001216000010000', item_name = '留置导尿', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR022';
UPDATE biz_yb_mapping SET yb_code = '001216000020000', item_name = '膀胱冲洗', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR023';
UPDATE biz_yb_mapping SET yb_code = '001215000010000', item_name = '灌肠', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR024';
UPDATE biz_yb_mapping SET yb_code = '001209000010000', item_name = '胃肠减压', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR025';
UPDATE biz_yb_mapping SET yb_code = '001208000010000', item_name = '鼻饲', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR026';
UPDATE biz_yb_mapping SET yb_code = '001201000110000', item_name = '吸痰', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR027';
UPDATE biz_yb_mapping SET yb_code = '001207000010000', item_name = '雾化吸入', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR028';
UPDATE biz_yb_mapping SET yb_code = '001203000010000', item_name = '氧气吸入(小时)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR029';
UPDATE biz_yb_mapping SET yb_code = '003106030010000', item_name = '无创机械通气(小时)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR030';
UPDATE biz_yb_mapping SET yb_code = '003106030010000', item_name = '有创机械通气(小时)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR031';
UPDATE biz_yb_mapping SET yb_code = '003301000120000', item_name = '心肺复苏', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR032';
UPDATE biz_yb_mapping SET yb_code = '003107020170000', item_name = '电除颤', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR033';
UPDATE biz_yb_mapping SET yb_code = '003107020050000', item_name = '临时起搏器安置', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR034';
UPDATE biz_yb_mapping SET yb_code = '003107020220000', item_name = '心包穿刺术', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR035';
UPDATE biz_yb_mapping SET yb_code = '003106040050000', item_name = '胸腔穿刺术', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR036';
UPDATE biz_yb_mapping SET yb_code = '003109050010000', item_name = '腹腔穿刺术', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR037';
UPDATE biz_yb_mapping SET yb_code = '003101000160000', item_name = '腰椎穿刺术', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR038';
UPDATE biz_yb_mapping SET yb_code = '003108000010000', item_name = '骨髓穿刺术', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR039';
UPDATE biz_yb_mapping SET yb_code = '003401000010000', item_name = '红外线治疗', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR041';
UPDATE biz_yb_mapping SET yb_code = '003401000040000', item_name = '紫外线治疗', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR042';
UPDATE biz_yb_mapping SET yb_code = '003401000100000', item_name = '中频脉冲电治疗', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR043';
UPDATE biz_yb_mapping SET yb_code = '003401000090000', item_name = '低频脉冲电治疗', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR044';
UPDATE biz_yb_mapping SET yb_code = '002203010010000', item_name = '超声波治疗', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR045';
UPDATE biz_yb_mapping SET yb_code = '003402000200000', item_name = '运动疗法(次)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR047';
UPDATE biz_yb_mapping SET yb_code = '003402000310000', item_name = '作业疗法(次)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR048';
UPDATE biz_yb_mapping SET yb_code = '003402000340000', item_name = '言语训练(次)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR049';
UPDATE biz_yb_mapping SET yb_code = '003402000240000', item_name = '平衡功能训练(次)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR051';
UPDATE biz_yb_mapping SET yb_code = '003401000240000', item_name = '气压治疗(次)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR052';
UPDATE biz_yb_mapping SET yb_code = '004100000060000', item_name = '中药熏洗', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR053';
UPDATE biz_yb_mapping SET yb_code = '004300000010000', item_name = '针灸(次)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR054';
UPDATE biz_yb_mapping SET yb_code = '004300000020000', item_name = '艾灸(次)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR055';
UPDATE biz_yb_mapping SET yb_code = '004400000040000', item_name = '拔罐(次)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR056';
UPDATE biz_yb_mapping SET yb_code = '004500000010000', item_name = '推拿(次)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR057';
UPDATE biz_yb_mapping SET yb_code = '004300000220000', item_name = '穴位注射(次)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR058';
UPDATE biz_yb_mapping SET yb_code = '004700000120000', item_name = '刮痧(次)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR059';
UPDATE biz_yb_mapping SET yb_code = '001206000040000', item_name = '糖尿病足换药', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR061';
UPDATE biz_yb_mapping SET yb_code = '001201000140000', item_name = '压疮护理(次)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR062';
UPDATE biz_yb_mapping SET yb_code = '001201000120000', item_name = '造口护理(次)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR063';
UPDATE biz_yb_mapping SET yb_code = '001201000130000', item_name = 'PICC维护(次)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR064';
UPDATE biz_yb_mapping SET yb_code = '001201000130000', item_name = '输液港维护(次)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR065';
UPDATE biz_yb_mapping SET yb_code = '002503020010000', item_name = '血糖监测(指尖)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR066';
UPDATE biz_yb_mapping SET yb_code = '002503020010000', item_name = '动态血糖监测(72h)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR067';
UPDATE biz_yb_mapping SET yb_code = '003102080010000', item_name = '胰岛素泵(日)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR068';
UPDATE biz_yb_mapping SET yb_code = '001204000060100', item_name = '输血护理(次)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR070';
UPDATE biz_yb_mapping SET yb_code = '001204000060100', item_name = '成分输血(红细胞2U)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR071';
UPDATE biz_yb_mapping SET yb_code = '001204000060100', item_name = '成分输血(血浆200ml)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR072';
UPDATE biz_yb_mapping SET yb_code = '001204000060100', item_name = '成分输血(血小板1治疗量)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR073';
UPDATE biz_yb_mapping SET yb_code = '003110000060000', item_name = '血液透析(次)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR075';
UPDATE biz_yb_mapping SET yb_code = '003110000100000', item_name = '血液灌流(次)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR076';
UPDATE biz_yb_mapping SET yb_code = '003110000110000', item_name = '连续性血液净化(CRRT日)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR077';
UPDATE biz_yb_mapping SET yb_code = '003106070010000', item_name = '高压氧治疗(次)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR079';
UPDATE biz_yb_mapping SET yb_code = '003107010010000', item_name = '床旁心电图', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR080';
UPDATE biz_yb_mapping SET yb_code = '003402000380000', item_name = '认知功能筛查(MMSE)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR118';
UPDATE biz_yb_mapping SET yb_code = '003104010020000', item_name = '听力检查(纯音测听)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR120';
UPDATE biz_yb_mapping SET yb_code = '003301000050000', item_name = '全身麻醉', del_flag = 0
 WHERE item_type = 2 AND item_code = 'AN001';
UPDATE biz_yb_mapping SET yb_code = '003301000030000', item_name = '椎管内麻醉', del_flag = 0
 WHERE item_type = 2 AND item_code = 'AN002';
UPDATE biz_yb_mapping SET yb_code = '003301000020000', item_name = '神经阻滞麻醉', del_flag = 0
 WHERE item_type = 2 AND item_code = 'AN003';
UPDATE biz_yb_mapping SET yb_code = '003301000010000', item_name = '局部麻醉', del_flag = 0
 WHERE item_type = 2 AND item_code = 'AN004';
UPDATE biz_yb_mapping SET yb_code = '003301000150000', item_name = '麻醉监护', del_flag = 0
 WHERE item_type = 2 AND item_code = 'AN006';
UPDATE biz_yb_mapping SET yb_code = '003301000130000', item_name = '气管插管术', del_flag = 0
 WHERE item_type = 2 AND item_code = 'AN007';
UPDATE biz_yb_mapping SET yb_code = '003301000150000', item_name = '麻醉后监测治疗（PACU）', del_flag = 0
 WHERE item_type = 2 AND item_code = 'AN008';
UPDATE biz_yb_mapping SET yb_code = '004300000010000', item_name = '普通针刺', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR101';
UPDATE biz_yb_mapping SET yb_code = '004300000020000', item_name = '艾灸治疗', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR102';
UPDATE biz_yb_mapping SET yb_code = '004400000040000', item_name = '拔罐治疗', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR103';
UPDATE biz_yb_mapping SET yb_code = '004500000010000', item_name = '推拿治疗(颈肩)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR104';
UPDATE biz_yb_mapping SET yb_code = '004500000010000', item_name = '推拿治疗(腰背)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR105';
UPDATE biz_yb_mapping SET yb_code = '003401000100000', item_name = '中频脉冲电治疗', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR106';
UPDATE biz_yb_mapping SET yb_code = '003401000010000', item_name = '红外线治疗', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR107';
UPDATE biz_yb_mapping SET yb_code = '003401000210000', item_name = '蜡疗', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR108';
UPDATE biz_yb_mapping SET yb_code = '003402000200000', item_name = '运动疗法(大关节)', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR111';
UPDATE biz_yb_mapping SET yb_code = '003402000310000', item_name = '作业疗法', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR112';
UPDATE biz_yb_mapping SET yb_code = '003402000340000', item_name = '言语训练', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR113';
UPDATE biz_yb_mapping SET yb_code = '003402000370000', item_name = '吞咽功能障碍训练', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR114';
UPDATE biz_yb_mapping SET yb_code = '003402000240000', item_name = '平衡功能训练', del_flag = 0
 WHERE item_type = 2 AND item_code = 'TR115';
UPDATE biz_yb_mapping SET yb_code = '001109000010300', item_name = '床位费（三人间）', del_flag = 0
 WHERE item_type = 2 AND item_code = 'BED-3';
UPDATE biz_yb_mapping SET yb_code = '001201000030000', item_name = '一级护理', del_flag = 0
 WHERE item_type = 2 AND item_code = 'NUR-L1';
UPDATE biz_yb_mapping SET yb_code = '001102000050000', item_name = '住院诊查费', del_flag = 0
 WHERE item_type = 2 AND item_code = 'IPD-ZC';
UPDATE biz_yb_mapping SET yb_code = '003107010080000', item_name = '心电监护', del_flag = 0
 WHERE item_type = 2 AND item_code = 'MON-ECG';
UPDATE biz_yb_mapping SET yb_code = '001204000060000', item_name = '静脉输液', del_flag = 0
 WHERE item_type = 2 AND item_code = 'IV-GTT';
UPDATE biz_yb_mapping SET yb_code = '002101020150000', item_name = '胸部正位片', del_flag = 0
 WHERE item_type = 5 AND item_code = 'XR001';
UPDATE biz_yb_mapping SET yb_code = '002101020150000', item_name = '颈椎正侧位片', del_flag = 0
 WHERE item_type = 5 AND item_code = 'XR002';
UPDATE biz_yb_mapping SET yb_code = '002101020150000', item_name = '腰椎正侧位片', del_flag = 0
 WHERE item_type = 5 AND item_code = 'XR003';
UPDATE biz_yb_mapping SET yb_code = '002101020150000', item_name = '腹部平片', del_flag = 0
 WHERE item_type = 5 AND item_code = 'XR004';
UPDATE biz_yb_mapping SET yb_code = '002101020150000', item_name = '四肢关节正位片', del_flag = 0
 WHERE item_type = 5 AND item_code = 'XR005';
UPDATE biz_yb_mapping SET yb_code = '002103000000001', item_name = '头颅CT平扫', del_flag = 0
 WHERE item_type = 5 AND item_code = 'CT001';
UPDATE biz_yb_mapping SET yb_code = '002103000000001', item_name = '胸部CT平扫', del_flag = 0
 WHERE item_type = 5 AND item_code = 'CT002';
UPDATE biz_yb_mapping SET yb_code = '002103000000001', item_name = '腹部CT平扫', del_flag = 0
 WHERE item_type = 5 AND item_code = 'CT003';
UPDATE biz_yb_mapping SET yb_code = '002103000000001', item_name = '颈椎CT平扫', del_flag = 0
 WHERE item_type = 5 AND item_code = 'CT004';
UPDATE biz_yb_mapping SET yb_code = '002103000000001', item_name = '盆腔CT平扫', del_flag = 0
 WHERE item_type = 5 AND item_code = 'CT005';
UPDATE biz_yb_mapping SET yb_code = '002102000010000', item_name = '头颅MRI平扫', del_flag = 0
 WHERE item_type = 5 AND item_code = 'MR001';
UPDATE biz_yb_mapping SET yb_code = '002102000010000', item_name = '颈椎MRI平扫', del_flag = 0
 WHERE item_type = 5 AND item_code = 'MR002';
UPDATE biz_yb_mapping SET yb_code = '002102000010000', item_name = '腰椎MRI平扫', del_flag = 0
 WHERE item_type = 5 AND item_code = 'MR003';
UPDATE biz_yb_mapping SET yb_code = '002102000010000', item_name = '膝关节MRI平扫', del_flag = 0
 WHERE item_type = 5 AND item_code = 'MR004';
UPDATE biz_yb_mapping SET yb_code = '002102000010000', item_name = '腹部MRI平扫', del_flag = 0
 WHERE item_type = 5 AND item_code = 'MR005';
UPDATE biz_yb_mapping SET yb_code = '002203010010000', item_name = '肝胆胰脾彩超', del_flag = 0
 WHERE item_type = 5 AND item_code = 'US001';
UPDATE biz_yb_mapping SET yb_code = '002203010010000', item_name = '泌尿系彩超', del_flag = 0
 WHERE item_type = 5 AND item_code = 'US002';
UPDATE biz_yb_mapping SET yb_code = '002203010010000', item_name = '子宫附件彩超', del_flag = 0
 WHERE item_type = 5 AND item_code = 'US003';
UPDATE biz_yb_mapping SET yb_code = '002203010020000', item_name = '甲状腺彩超', del_flag = 0
 WHERE item_type = 5 AND item_code = 'US004';
UPDATE biz_yb_mapping SET yb_code = '002206000040000', item_name = '心脏彩超', del_flag = 0
 WHERE item_type = 5 AND item_code = 'US005';
UPDATE biz_yb_mapping SET yb_code = '003107010010000', item_name = '常规心电图', del_flag = 0
 WHERE item_type = 5 AND item_code = 'ECG001';
UPDATE biz_yb_mapping SET yb_code = '003107010030000', item_name = '24小时动态心电图', del_flag = 0
 WHERE item_type = 5 AND item_code = 'ECG002';
UPDATE biz_yb_mapping SET yb_code = '003107010100000', item_name = '运动平板心电图', del_flag = 0
 WHERE item_type = 5 AND item_code = 'ECG003';
UPDATE biz_yb_mapping SET yb_code = '003109020050000', item_name = '胃镜', del_flag = 0
 WHERE item_type = 5 AND item_code = 'EN001';
UPDATE biz_yb_mapping SET yb_code = '003109030050000', item_name = '肠镜', del_flag = 0
 WHERE item_type = 5 AND item_code = 'EN002';
UPDATE biz_yb_mapping SET yb_code = '003106050020000', item_name = '支气管镜', del_flag = 0
 WHERE item_type = 5 AND item_code = 'EN003';
UPDATE biz_yb_mapping SET yb_code = '002101020150000', item_name = '骨盆正位片', del_flag = 0
 WHERE item_type = 5 AND item_code = 'XR006';
UPDATE biz_yb_mapping SET yb_code = '002103000020000', item_name = '胸部CT增强', del_flag = 0
 WHERE item_type = 5 AND item_code = 'CT006';
UPDATE biz_yb_mapping SET yb_code = '002103000020000', item_name = '腹部CT增强', del_flag = 0
 WHERE item_type = 5 AND item_code = 'CT007';
UPDATE biz_yb_mapping SET yb_code = '002102000020000', item_name = '头颅MRI增强', del_flag = 0
 WHERE item_type = 5 AND item_code = 'MR006';
UPDATE biz_yb_mapping SET yb_code = '002203020030000', item_name = '颈动脉彩超', del_flag = 0
 WHERE item_type = 5 AND item_code = 'US006';
UPDATE biz_yb_mapping SET yb_code = '002203010020000', item_name = '乳腺彩超', del_flag = 0
 WHERE item_type = 5 AND item_code = 'US007';
UPDATE biz_yb_mapping SET yb_code = '002203010020000', item_name = '前列腺彩超', del_flag = 0
 WHERE item_type = 5 AND item_code = 'US008';
UPDATE biz_yb_mapping SET yb_code = '003107010010000', item_name = '食管心电图', del_flag = 0
 WHERE item_type = 5 AND item_code = 'ECG004';
UPDATE biz_yb_mapping SET yb_code = '003104030090000', item_name = '喉镜', del_flag = 0
 WHERE item_type = 5 AND item_code = 'EN004';
UPDATE biz_yb_mapping SET yb_code = '003110000340000', item_name = '膀胱镜', del_flag = 0
 WHERE item_type = 5 AND item_code = 'EN005';
UPDATE biz_yb_mapping SET yb_code = '002101020130000', item_name = '乳腺钼靶', del_flag = 0
 WHERE item_type = 5 AND item_code = 'XR008';
UPDATE biz_yb_mapping SET yb_code = '002103000020000', item_name = '头颅CTA', del_flag = 0
 WHERE item_type = 5 AND item_code = 'CT008';
UPDATE biz_yb_mapping SET yb_code = '002102000020000', item_name = '膝关节MRI增强', del_flag = 0
 WHERE item_type = 5 AND item_code = 'MR007';
UPDATE biz_yb_mapping SET yb_code = '002203010010000', item_name = '阴式彩超', del_flag = 0
 WHERE item_type = 5 AND item_code = 'US009';
UPDATE biz_yb_mapping SET yb_code = '003107010010000', item_name = '胎儿心电图', del_flag = 0
 WHERE item_type = 5 AND item_code = 'ECG005';
UPDATE biz_yb_mapping SET yb_code = '003109030030000', item_name = '十二指肠镜(ERCP)', del_flag = 0
 WHERE item_type = 5 AND item_code = 'EN006';
UPDATE biz_yb_mapping SET yb_code = '002101020150000', item_name = '全脊柱正侧位片', del_flag = 0
 WHERE item_type = 5 AND item_code = 'XR009';
UPDATE biz_yb_mapping SET yb_code = '002103000020000', item_name = '冠脉CTA', del_flag = 0
 WHERE item_type = 5 AND item_code = 'CT009';
UPDATE biz_yb_mapping SET yb_code = '002102000010000', item_name = '前列腺MRI', del_flag = 0
 WHERE item_type = 5 AND item_code = 'MR008';
UPDATE biz_yb_mapping SET yb_code = '002203010010000', item_name = '下肢静脉彩超', del_flag = 0
 WHERE item_type = 5 AND item_code = 'US010';
UPDATE biz_yb_mapping SET yb_code = '003101000010000', item_name = '脑电图', del_flag = 0
 WHERE item_type = 5 AND item_code = 'ECG006';
UPDATE biz_yb_mapping SET yb_code = '003112010040000', item_name = '阴道镜', del_flag = 0
 WHERE item_type = 5 AND item_code = 'EN007';
UPDATE biz_yb_mapping SET yb_code = '002101020150000', item_name = '膝关节正侧位片', del_flag = 0
 WHERE item_type = 5 AND item_code = 'XR010';
UPDATE biz_yb_mapping SET yb_code = '002103000000001', item_name = '胸椎CT', del_flag = 0
 WHERE item_type = 5 AND item_code = 'CT010';
UPDATE biz_yb_mapping SET yb_code = '002103000000001', item_name = '四肢关节CT', del_flag = 0
 WHERE item_type = 5 AND item_code = 'CT011';
UPDATE biz_yb_mapping SET yb_code = '002103000000001', item_name = '颌面部CT', del_flag = 0
 WHERE item_type = 5 AND item_code = 'CT012';
UPDATE biz_yb_mapping SET yb_code = '002103000000001', item_name = '鼻窦CT', del_flag = 0
 WHERE item_type = 5 AND item_code = 'CT013';
UPDATE biz_yb_mapping SET yb_code = '002103000000001', item_name = '喉部CT', del_flag = 0
 WHERE item_type = 5 AND item_code = 'CT014';
UPDATE biz_yb_mapping SET yb_code = '002103000020000', item_name = '肺动脉CTA', del_flag = 0
 WHERE item_type = 5 AND item_code = 'CT015';
UPDATE biz_yb_mapping SET yb_code = '002103000020000', item_name = '头颈部CTA', del_flag = 0
 WHERE item_type = 5 AND item_code = 'CT016';
UPDATE biz_yb_mapping SET yb_code = '002103000020000', item_name = '冠脉CTA', del_flag = 0
 WHERE item_type = 5 AND item_code = 'CT017';
UPDATE biz_yb_mapping SET yb_code = '002103000020000', item_name = '腹部CTA', del_flag = 0
 WHERE item_type = 5 AND item_code = 'CT018';
UPDATE biz_yb_mapping SET yb_code = '002103000000001', item_name = '全身骨扫描前定位CT', del_flag = 0
 WHERE item_type = 5 AND item_code = 'CT019';
UPDATE biz_yb_mapping SET yb_code = '002103000020000', item_name = '颅脑CT灌注成像', del_flag = 0
 WHERE item_type = 5 AND item_code = 'CT020';
UPDATE biz_yb_mapping SET yb_code = '002102000010000', item_name = '腹部MRI平扫', del_flag = 0
 WHERE item_type = 5 AND item_code = 'MR009';
UPDATE biz_yb_mapping SET yb_code = '002102000020000', item_name = '腹部MRI增强', del_flag = 0
 WHERE item_type = 5 AND item_code = 'MR010';
UPDATE biz_yb_mapping SET yb_code = '002102000010000', item_name = '盆腔MRI', del_flag = 0
 WHERE item_type = 5 AND item_code = 'MR011';
UPDATE biz_yb_mapping SET yb_code = '002102000010000', item_name = '乳腺MRI', del_flag = 0
 WHERE item_type = 5 AND item_code = 'MR012';
UPDATE biz_yb_mapping SET yb_code = '002102000010000', item_name = '心脏MRI', del_flag = 0
 WHERE item_type = 5 AND item_code = 'MR013';
UPDATE biz_yb_mapping SET yb_code = '002102000010000', item_name = 'MRCP(磁共振胰胆管成像)', del_flag = 0
 WHERE item_type = 5 AND item_code = 'MR014';
UPDATE biz_yb_mapping SET yb_code = '002102000010000', item_name = 'MRU(磁共振尿路成像)', del_flag = 0
 WHERE item_type = 5 AND item_code = 'MR015';
UPDATE biz_yb_mapping SET yb_code = '002102000010000', item_name = '头颅MRA', del_flag = 0
 WHERE item_type = 5 AND item_code = 'MR016';
UPDATE biz_yb_mapping SET yb_code = '002102000010000', item_name = '颈部MRA', del_flag = 0
 WHERE item_type = 5 AND item_code = 'MR017';
UPDATE biz_yb_mapping SET yb_code = '002102000010000', item_name = '脊柱全段MRI', del_flag = 0
 WHERE item_type = 5 AND item_code = 'MR018';
UPDATE biz_yb_mapping SET yb_code = '002102000010000', item_name = '鼻咽部MRI', del_flag = 0
 WHERE item_type = 5 AND item_code = 'MR019';
UPDATE biz_yb_mapping SET yb_code = '002102000010000', item_name = '骶髂关节MRI', del_flag = 0
 WHERE item_type = 5 AND item_code = 'MR020';
UPDATE biz_yb_mapping SET yb_code = '002101020150000', item_name = '胸部DR正侧位', del_flag = 0
 WHERE item_type = 5 AND item_code = 'DR001';
UPDATE biz_yb_mapping SET yb_code = '002101020150000', item_name = '腹部立位DR', del_flag = 0
 WHERE item_type = 5 AND item_code = 'DR002';
UPDATE biz_yb_mapping SET yb_code = '002101020150000', item_name = '骨盆DR', del_flag = 0
 WHERE item_type = 5 AND item_code = 'DR003';
UPDATE biz_yb_mapping SET yb_code = '002101020150000', item_name = '四肢DR(每部位)', del_flag = 0
 WHERE item_type = 5 AND item_code = 'DR004';
UPDATE biz_yb_mapping SET yb_code = '002101020150000', item_name = '脊柱全长DR', del_flag = 0
 WHERE item_type = 5 AND item_code = 'DR005';
UPDATE biz_yb_mapping SET yb_code = '002101020150000', item_name = '鼻骨DR', del_flag = 0
 WHERE item_type = 5 AND item_code = 'DR006';
UPDATE biz_yb_mapping SET yb_code = '002203020060000', item_name = '四肢血管彩超(单肢)', del_flag = 0
 WHERE item_type = 5 AND item_code = 'US011';
UPDATE biz_yb_mapping SET yb_code = '002203010010000', item_name = '腹腔大血管彩超', del_flag = 0
 WHERE item_type = 5 AND item_code = 'US012';
UPDATE biz_yb_mapping SET yb_code = '002203010020000', item_name = '浅表包块彩超', del_flag = 0
 WHERE item_type = 5 AND item_code = 'US013';
UPDATE biz_yb_mapping SET yb_code = '002203010020000', item_name = '睾丸附睾彩超', del_flag = 0
 WHERE item_type = 5 AND item_code = 'US014';
UPDATE biz_yb_mapping SET yb_code = '003109020050000', item_name = '胃镜检查', del_flag = 0
 WHERE item_type = 5 AND item_code = 'END001';
UPDATE biz_yb_mapping SET yb_code = '003109020050000', item_name = '无痛胃镜检查', del_flag = 0
 WHERE item_type = 5 AND item_code = 'END002';
UPDATE biz_yb_mapping SET yb_code = '003109030050000', item_name = '肠镜检查', del_flag = 0
 WHERE item_type = 5 AND item_code = 'END003';
UPDATE biz_yb_mapping SET yb_code = '003109030050000', item_name = '无痛肠镜检查', del_flag = 0
 WHERE item_type = 5 AND item_code = 'END004';
UPDATE biz_yb_mapping SET yb_code = '003109020050000', item_name = '胃镜下息肉切除术', del_flag = 0
 WHERE item_type = 5 AND item_code = 'END005';
UPDATE biz_yb_mapping SET yb_code = '003109030050000', item_name = '肠镜下息肉切除术', del_flag = 0
 WHERE item_type = 5 AND item_code = 'END006';
UPDATE biz_yb_mapping SET yb_code = '003106050020000', item_name = '支气管镜检查', del_flag = 0
 WHERE item_type = 5 AND item_code = 'END007';
UPDATE biz_yb_mapping SET yb_code = '003104030090000', item_name = '喉镜检查', del_flag = 0
 WHERE item_type = 5 AND item_code = 'END008';
UPDATE biz_yb_mapping SET yb_code = '003110000340000', item_name = '膀胱镜检查', del_flag = 0
 WHERE item_type = 5 AND item_code = 'END009';
UPDATE biz_yb_mapping SET yb_code = '003109030140000', item_name = '胶囊内镜', del_flag = 0
 WHERE item_type = 5 AND item_code = 'END010';
UPDATE biz_yb_mapping SET yb_code = '002101020130000', item_name = '钼靶乳腺X线摄影', del_flag = 0
 WHERE item_type = 5 AND item_code = 'OT001';
UPDATE biz_yb_mapping SET yb_code = '002101010020000', item_name = '消化道钡餐造影', del_flag = 0
 WHERE item_type = 5 AND item_code = 'OT002';
UPDATE biz_yb_mapping SET yb_code = '002101030170000', item_name = '钡灌肠造影', del_flag = 0
 WHERE item_type = 5 AND item_code = 'OT003';
UPDATE biz_yb_mapping SET yb_code = '002101030310000', item_name = '子宫输卵管造影', del_flag = 0
 WHERE item_type = 5 AND item_code = 'OT005';
UPDATE biz_yb_mapping SET yb_code = '002203020010000', item_name = 'TCD经颅多普勒', del_flag = 0
 WHERE item_type = 5 AND item_code = 'OT006';
UPDATE biz_yb_mapping SET yb_code = '002302000550000', item_name = '骨密度检测', del_flag = 0
 WHERE item_type = 5 AND item_code = 'OT007';
UPDATE biz_yb_mapping SET yb_code = '003106020010000', item_name = '肺功能检查', del_flag = 0
 WHERE item_type = 5 AND item_code = 'OT008';
UPDATE biz_yb_mapping SET yb_code = '003101000010000', item_name = '脑电图', del_flag = 0
 WHERE item_type = 5 AND item_code = 'OT009';
UPDATE biz_yb_mapping SET yb_code = '003103000530000', item_name = '眼底照相', del_flag = 0
 WHERE item_type = 5 AND item_code = 'OT011';
UPDATE biz_yb_mapping SET yb_code = '002203010010000', item_name = '下肢动脉彩超', del_flag = 0
 WHERE item_type = 5 AND item_code = 'US902';
UPDATE biz_yb_mapping SET yb_code = '433107010520000', item_name = '动脉硬化检测', del_flag = 0
 WHERE item_type = 5 AND item_code = 'OT013';
UPDATE biz_yb_mapping SET yb_code = '002203010010000', item_name = '腹部彩超(肝胆胰脾双肾)', del_flag = 0
 WHERE item_type = 5 AND item_code = 'US903';

-- 4. 未命中真实目录的院内项目：解除对照，避免挂着编造编码
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'TR015';
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'TR016';
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'TR040';
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'TR046';
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'TR050';
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'TR060';
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'TR069';
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'TR074';
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'TR078';
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'TR901';
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'TR902';
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'TR903';
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'TR904';
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'TR905';
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'TR906';
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'TR116';
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'TR117';
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'TR119';
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'AN005';
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'OP_L1';
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'OP_L2';
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'OP_L3';
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'OP_L4';
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'TR109';
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'TR110';
DELETE FROM biz_yb_mapping WHERE item_type = 2 AND item_code = 'CONS-IV';
DELETE FROM biz_yb_mapping WHERE item_type = 5 AND item_code = 'XR007';
DELETE FROM biz_yb_mapping WHERE item_type = 5 AND item_code = 'US015';
DELETE FROM biz_yb_mapping WHERE item_type = 5 AND item_code = 'US016';
DELETE FROM biz_yb_mapping WHERE item_type = 5 AND item_code = 'OT004';
DELETE FROM biz_yb_mapping WHERE item_type = 5 AND item_code = 'OT010';
DELETE FROM biz_yb_mapping WHERE item_type = 5 AND item_code = 'OT012';

COMMIT;

-- 自检
SELECT '目录type3' AS seg, COUNT(*) AS n FROM biz_yb_catalog WHERE catalog_type = 3 AND del_flag = 0
UNION ALL SELECT '对照type2', COUNT(*) FROM biz_yb_mapping WHERE item_type = 2 AND del_flag = 0
UNION ALL SELECT '对照type5', COUNT(*) FROM biz_yb_mapping WHERE item_type = 5 AND del_flag = 0;