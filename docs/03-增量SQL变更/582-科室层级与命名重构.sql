-- 582 科室层级与命名重构（长沙麓康医院仿真库 hn_biz_his）
-- 依据：国家卫健委《医疗机构诊疗科目名录》、《三级医院评审标准（2025 年版）》科室设置条款
-- 内容：① 新增 subject_code / display_name / belong_dept_id 三列；② 命名纠正 4 处、类型纠正 3 处、层级调整 3 处；
--      ③ 新增片区「康复医学中心」与 4 个科室（疼痛科、感染性疾病科、血液净化中心、介入科）；
--      ④ 回填诊疗科目代码、门诊单元归属科室、挂号显示名。
-- 说明：心血管内科不拆科室——1 条科室 + 4 间诊室（sys_clinic_room）+ 3 个病区（sys_ward）为三甲标准建法，
--      挂号界面用 display_name 显示「心血管内科门诊」。
-- 执行：mysql -h192.168.88.132 -uxz_feng -p hn_biz_his < 582-科室层级与命名重构.sql

ALTER TABLE sys_department
  ADD COLUMN subject_code varchar(10) NULL COMMENT '诊疗科目代码（医疗机构诊疗科目名录一级/二级）' AFTER dept_type,
  ADD COLUMN display_name varchar(100) NULL COMMENT '挂号显示名（空表示同科室名；门诊科室显示为XX科门诊）' AFTER dept_name,
  ADD COLUMN belong_dept_id bigint NULL COMMENT '业务归属科室ID（门诊单元挂靠的住院科室，如发热门诊→感染性疾病科）' AFTER parent_id;

UPDATE sys_department SET dept_name='老年医学科', update_by='sql582', update_time=NOW() WHERE id=19580011;

UPDATE sys_department SET dept_name='耳鼻咽喉科', update_by='sql582', update_time=NOW() WHERE id=19580031;

UPDATE sys_department SET dept_name='安宁疗护科', dept_type='1,4', update_by='sql582', update_time=NOW() WHERE id=19580062;

UPDATE sys_department SET dept_name='精神科', dept_type='1,4', update_by='sql582', update_time=NOW() WHERE id=19580064;

UPDATE sys_department SET dept_type='1,4', update_by='sql582', update_time=NOW() WHERE id=19580061;

UPDATE sys_department SET node_type='2', dept_type='1,4', update_by='sql582', update_time=NOW() WHERE id=19580041;

UPDATE sys_department SET node_type='2', update_by='sql582', update_time=NOW() WHERE id=19580074;

UPDATE sys_department SET dept_name='预防保健与健康管理中心', update_by='sql582', update_time=NOW() WHERE id=19580071;

UPDATE sys_department SET parent_id=19580012, update_by='sql582', update_time=NOW() WHERE id=19580091;

UPDATE sys_department SET parent_id=19580097, dept_code='10001501', update_by='sql582', update_time=NOW() WHERE id=19580041;

INSERT INTO sys_department (id,dept_code,dept_name,dept_type,node_type,parent_id,sort_order,location,dept_desc,is_open,status,create_by,create_time,update_by,update_time,del_flag)
SELECT 19580097,'100015','康复医学中心','','1',1958001,15,'康复楼','康复医学科独立片区（原挂医技科室属类型错位）',1,1,'sql582',NOW(),'sql582',NOW(),0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_department WHERE id=19580097 OR dept_code='100015');

INSERT INTO sys_department (id,dept_code,dept_name,dept_type,node_type,parent_id,sort_order,location,dept_desc,is_open,status,create_by,create_time,update_by,update_time,del_flag)
SELECT 19580098,'10000231','疼痛科','1,4','2',19580012,12,'门诊楼4楼402','一级临床科目 27，原仿真库缺失',1,1,'sql582',NOW(),'sql582',NOW(),0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_department WHERE id=19580098 OR dept_code='10000231');

INSERT INTO sys_department (id,dept_code,dept_name,dept_type,node_type,parent_id,sort_order,location,dept_desc,is_open,status,create_by,create_time,update_by,update_time,del_flag)
SELECT 19580099,'10001204','感染性疾病科','4','2',19580067,0,'感染楼3楼','感染楼住院科室；发热门诊/肠道门诊/肝病科归属本科',1,1,'sql582',NOW(),'sql582',NOW(),0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_department WHERE id=19580099 OR dept_code='10001204');

INSERT INTO sys_department (id,dept_code,dept_name,dept_type,node_type,parent_id,sort_order,location,dept_desc,is_open,status,create_by,create_time,update_by,update_time,del_flag)
SELECT 19580100,'10000111','血液净化中心','1,4','2',19580002,11,'门诊楼5楼','肾内科血透单元独立设科',1,1,'sql582',NOW(),'sql582',NOW(),0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_department WHERE id=19580100 OR dept_code='10000111');

INSERT INTO sys_department (id,dept_code,dept_name,dept_type,node_type,parent_id,sort_order,location,dept_desc,is_open,status,create_by,create_time,update_by,update_time,del_flag)
SELECT 19580101,'10000232','介入科','1,4','2',19580012,13,'外科楼2楼','介入诊疗单元（诊疗科目 3109 介入放射学）',1,1,'sql582',NOW(),'sql582',NOW(),0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_department WHERE id=19580101 OR dept_code='10000232');

UPDATE sys_department SET subject_code='0301', update_by='sql582', update_time=NOW() WHERE id=19580003;

UPDATE sys_department SET subject_code='0302', update_by='sql582', update_time=NOW() WHERE id=19580004;

UPDATE sys_department SET subject_code='0304', update_by='sql582', update_time=NOW() WHERE id=19580005;

UPDATE sys_department SET subject_code='0303', update_by='sql582', update_time=NOW() WHERE id=19580006;

UPDATE sys_department SET subject_code='0307', update_by='sql582', update_time=NOW() WHERE id=19580007;

UPDATE sys_department SET subject_code='0306', update_by='sql582', update_time=NOW() WHERE id=19580008;

UPDATE sys_department SET subject_code='0305', update_by='sql582', update_time=NOW() WHERE id=19580009;

UPDATE sys_department SET subject_code='0308', update_by='sql582', update_time=NOW() WHERE id=19580010;

UPDATE sys_department SET subject_code='0309', update_by='sql582', update_time=NOW() WHERE id=19580011;

UPDATE sys_department SET subject_code='0401', update_by='sql582', update_time=NOW() WHERE id=19580013;

UPDATE sys_department SET subject_code='0403', update_by='sql582', update_time=NOW() WHERE id=19580014;

UPDATE sys_department SET subject_code='0402', update_by='sql582', update_time=NOW() WHERE id=19580015;

UPDATE sys_department SET subject_code='0405', update_by='sql582', update_time=NOW() WHERE id=19580016;

UPDATE sys_department SET subject_code='0404', update_by='sql582', update_time=NOW() WHERE id=19580017;

UPDATE sys_department SET subject_code='0406', update_by='sql582', update_time=NOW() WHERE id=19580018;

UPDATE sys_department SET subject_code='0401', update_by='sql582', update_time=NOW() WHERE id=19580019;

UPDATE sys_department SET subject_code='0401', update_by='sql582', update_time=NOW() WHERE id=19580020;

UPDATE sys_department SET subject_code='0501', update_by='sql582', update_time=NOW() WHERE id=19580022;

UPDATE sys_department SET subject_code='0502', update_by='sql582', update_time=NOW() WHERE id=19580023;

UPDATE sys_department SET subject_code='0505', update_by='sql582', update_time=NOW() WHERE id=19580024;

UPDATE sys_department SET subject_code='07', update_by='sql582', update_time=NOW() WHERE id=19580026;

UPDATE sys_department SET subject_code='08', update_by='sql582', update_time=NOW() WHERE id=19580027;

UPDATE sys_department SET subject_code='0701', update_by='sql582', update_time=NOW() WHERE id=19580028;

UPDATE sys_department SET subject_code='10', update_by='sql582', update_time=NOW() WHERE id=19580030;

UPDATE sys_department SET subject_code='11', update_by='sql582', update_time=NOW() WHERE id=19580031;

UPDATE sys_department SET subject_code='12', update_by='sql582', update_time=NOW() WHERE id=19580032;

UPDATE sys_department SET subject_code='13', update_by='sql582', update_time=NOW() WHERE id=19580033;

UPDATE sys_department SET subject_code=NULL, update_by='sql582', update_time=NOW() WHERE id=19580034;

UPDATE sys_department SET subject_code='29', update_by='sql582', update_time=NOW() WHERE id=19580035;

UPDATE sys_department SET subject_code='31', update_by='sql582', update_time=NOW() WHERE id=19580036;

UPDATE sys_department SET subject_code='3105', update_by='sql582', update_time=NOW() WHERE id=19580037;

UPDATE sys_department SET subject_code='30', update_by='sql582', update_time=NOW() WHERE id=19580038;

UPDATE sys_department SET subject_code='26', update_by='sql582', update_time=NOW() WHERE id=19580039;

UPDATE sys_department SET subject_code='29', update_by='sql582', update_time=NOW() WHERE id=19580040;

UPDATE sys_department SET subject_code='21', update_by='sql582', update_time=NOW() WHERE id=19580041;

UPDATE sys_department SET subject_code='20', update_by='sql582', update_time=NOW() WHERE id=19580048;

UPDATE sys_department SET subject_code='20', update_by='sql582', update_time=NOW() WHERE id=19580049;

UPDATE sys_department SET subject_code='28', update_by='sql582', update_time=NOW() WHERE id=19580050;

UPDATE sys_department SET subject_code='20', update_by='sql582', update_time=NOW() WHERE id=19580051;

UPDATE sys_department SET subject_code=NULL, update_by='sql582', update_time=NOW() WHERE id=19580052;

UPDATE sys_department SET subject_code='3201', update_by='sql582', update_time=NOW() WHERE id=19580053;

UPDATE sys_department SET subject_code='3210', update_by='sql582', update_time=NOW() WHERE id=19580054;

UPDATE sys_department SET subject_code='3213', update_by='sql582', update_time=NOW() WHERE id=19580055;

UPDATE sys_department SET subject_code='3203', update_by='sql582', update_time=NOW() WHERE id=19580056;

UPDATE sys_department SET subject_code='3204', update_by='sql582', update_time=NOW() WHERE id=19580057;

UPDATE sys_department SET subject_code='19', update_by='sql582', update_time=NOW() WHERE id=19580059;

UPDATE sys_department SET subject_code='19', update_by='sql582', update_time=NOW() WHERE id=19580060;

UPDATE sys_department SET subject_code='3110', update_by='sql582', update_time=NOW() WHERE id=19580061;

UPDATE sys_department SET subject_code='24', update_by='sql582', update_time=NOW() WHERE id=19580062;

UPDATE sys_department SET subject_code=NULL, update_by='sql582', update_time=NOW() WHERE id=19580063;

UPDATE sys_department SET subject_code='15', update_by='sql582', update_time=NOW() WHERE id=19580064;

UPDATE sys_department SET subject_code='15', update_by='sql582', update_time=NOW() WHERE id=19580065;

UPDATE sys_department SET subject_code='15', update_by='sql582', update_time=NOW() WHERE id=19580066;

UPDATE sys_department SET subject_code=NULL, update_by='sql582', update_time=NOW() WHERE id=19580067;

UPDATE sys_department SET subject_code='1602', update_by='sql582', update_time=NOW() WHERE id=19580068;

UPDATE sys_department SET subject_code='1601', update_by='sql582', update_time=NOW() WHERE id=19580069;

UPDATE sys_department SET subject_code='1603', update_by='sql582', update_time=NOW() WHERE id=19580070;

UPDATE sys_department SET subject_code=NULL, update_by='sql582', update_time=NOW() WHERE id=19580071;

UPDATE sys_department SET subject_code='01', update_by='sql582', update_time=NOW() WHERE id=19580072;

UPDATE sys_department SET subject_code='01', update_by='sql582', update_time=NOW() WHERE id=19580073;

UPDATE sys_department SET subject_code='01', update_by='sql582', update_time=NOW() WHERE id=19580074;

UPDATE sys_department SET subject_code='02', update_by='sql582', update_time=NOW() WHERE id=19580086;

UPDATE sys_department SET subject_code='0401', update_by='sql582', update_time=NOW() WHERE id=19580087;

UPDATE sys_department SET subject_code='0401', update_by='sql582', update_time=NOW() WHERE id=19580088;

UPDATE sys_department SET subject_code='0502', update_by='sql582', update_time=NOW() WHERE id=19580089;

UPDATE sys_department SET subject_code='09', update_by='sql582', update_time=NOW() WHERE id=19580090;

UPDATE sys_department SET subject_code='14', update_by='sql582', update_time=NOW() WHERE id=19580091;

UPDATE sys_department SET subject_code='3104', update_by='sql582', update_time=NOW() WHERE id=19580092;

UPDATE sys_department SET subject_code='03', update_by='sql582', update_time=NOW() WHERE id=19580093;

UPDATE sys_department SET subject_code=NULL, update_by='sql582', update_time=NOW() WHERE id=19580094;

UPDATE sys_department SET subject_code=NULL, update_by='sql582', update_time=NOW() WHERE id=19580097;

UPDATE sys_department SET subject_code='27', update_by='sql582', update_time=NOW() WHERE id=19580098;

UPDATE sys_department SET subject_code='16', update_by='sql582', update_time=NOW() WHERE id=19580099;

UPDATE sys_department SET subject_code='0306', update_by='sql582', update_time=NOW() WHERE id=19580100;

UPDATE sys_department SET subject_code='3109', update_by='sql582', update_time=NOW() WHERE id=19580101;

UPDATE sys_department SET belong_dept_id=19580022, update_by='sql582', update_time=NOW() WHERE id=19580024;

UPDATE sys_department SET belong_dept_id=19580064, update_by='sql582', update_time=NOW() WHERE id=19580066;

UPDATE sys_department SET belong_dept_id=19580099, update_by='sql582', update_time=NOW() WHERE id=19580068;

UPDATE sys_department SET belong_dept_id=19580099, update_by='sql582', update_time=NOW() WHERE id=19580069;

UPDATE sys_department SET belong_dept_id=19580099, update_by='sql582', update_time=NOW() WHERE id=19580070;

UPDATE sys_department SET belong_dept_id=19580023, update_by='sql582', update_time=NOW() WHERE id=19580089;

UPDATE sys_department SET belong_dept_id=19580008, update_by='sql582', update_time=NOW() WHERE id=19580100;

UPDATE sys_department SET display_name = CASE
    WHEN dept_name LIKE '%门诊' OR dept_name LIKE '%中心' THEN dept_name
    WHEN FIND_IN_SET('6', dept_type) > 0 THEN dept_name
    ELSE CONCAT(dept_name, '门诊') END,
  update_by='sql582', update_time=NOW()
WHERE node_type='2' AND FIND_IN_SET('1', dept_type) > 0;

UPDATE sys_department SET display_name = dept_name, update_by='sql582', update_time=NOW()
WHERE display_name IS NULL;

-- 补正：营养科无独立诊疗科目（原误填 03-内科）
UPDATE sys_department SET subject_code=NULL WHERE dept_name='营养科';
-- 补正：ICU 不出门诊，显示名不带「门诊」后缀
UPDATE sys_department SET display_name='重症医学科' WHERE dept_name LIKE '重症医学科%';
