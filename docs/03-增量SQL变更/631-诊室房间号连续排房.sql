-- 631-诊室房间号按科室相邻连续排房
--
-- 背景：
--   铺底时同一科室的多间诊室共用同一个房间号（如中医骨伤科 A01/A02 都挂「门诊楼7楼702」），
--   物理房间一号多用、列表位置重复。诊室编号 A01/A02 是科室内顺序号，物理房间号应逐间独立。
--
-- 口径：
--   · 门诊楼各楼层按科室顺序相邻连续排房：同一科室诊室占连续房号（A01 首间、A02 次间…），
--     楼层内房号不重号。本次重排 2/3/4/5/6/7/8 楼共 91 间带房号诊室。
--   · 不带房号的楼栋（住院部各楼、急诊楼、感染楼、体检楼、康复楼、肿瘤中心楼、外科楼）
--     保留原有楼层描述，不编房号。
--   · 只改 location 展示文本；诊室关联一律走 id（SimRoster/排班/队列），改 location 不影响业务关联。
--   · 幂等：重复执行结果不变。

-- 门诊楼2楼
UPDATE sys_clinic_room SET location = '门诊楼2楼201' WHERE id = 8610000000000000071;  -- 眼科一诊室
UPDATE sys_clinic_room SET location = '门诊楼2楼202' WHERE id = 8610000000000000072;  -- 眼科二诊室
UPDATE sys_clinic_room SET location = '门诊楼2楼203' WHERE id = 8610000000000000073;  -- 眼科三诊室
UPDATE sys_clinic_room SET location = '门诊楼2楼204' WHERE id = 8610000000000000074;  -- 耳鼻喉科一诊室
UPDATE sys_clinic_room SET location = '门诊楼2楼205' WHERE id = 8610000000000000075;  -- 耳鼻喉科二诊室
UPDATE sys_clinic_room SET location = '门诊楼2楼206' WHERE id = 8610000000000000076;  -- 口腔科一诊室
UPDATE sys_clinic_room SET location = '门诊楼2楼207' WHERE id = 8610000000000000077;  -- 口腔科二诊室
UPDATE sys_clinic_room SET location = '门诊楼2楼208' WHERE id = 8610000000000000078;  -- 口腔科三诊室
UPDATE sys_clinic_room SET location = '门诊楼2楼209' WHERE id = 8610000000000000079;  -- 皮肤科一诊室
UPDATE sys_clinic_room SET location = '门诊楼2楼210' WHERE id = 8610000000000000080;  -- 皮肤科二诊室
UPDATE sys_clinic_room SET location = '门诊楼2楼211' WHERE id = 8610000000000000081;  -- 医疗美容科一诊室
UPDATE sys_clinic_room SET location = '门诊楼2楼212' WHERE id = 8610000000000000082;  -- 医疗美容科二诊室
-- 门诊楼3楼
UPDATE sys_clinic_room SET location = '门诊楼3楼301' WHERE id = 8610000000000000001;  -- 呼吸内科一诊室
UPDATE sys_clinic_room SET location = '门诊楼3楼302' WHERE id = 8610000000000000002;  -- 呼吸内科二诊室
UPDATE sys_clinic_room SET location = '门诊楼3楼303' WHERE id = 8610000000000000003;  -- 呼吸内科三诊室
UPDATE sys_clinic_room SET location = '门诊楼3楼304' WHERE id = 8610000000000000004;  -- 呼吸内科四诊室
UPDATE sys_clinic_room SET location = '门诊楼3楼305' WHERE id = 8610000000000000005;  -- 消化内科一诊室
UPDATE sys_clinic_room SET location = '门诊楼3楼306' WHERE id = 8610000000000000006;  -- 消化内科二诊室
UPDATE sys_clinic_room SET location = '门诊楼3楼307' WHERE id = 8610000000000000007;  -- 消化内科三诊室
UPDATE sys_clinic_room SET location = '门诊楼3楼308' WHERE id = 8610000000000000008;  -- 心血管内科一诊室
UPDATE sys_clinic_room SET location = '门诊楼3楼309' WHERE id = 8610000000000000009;  -- 心血管内科二诊室
UPDATE sys_clinic_room SET location = '门诊楼3楼310' WHERE id = 8610000000000000010;  -- 心血管内科三诊室
UPDATE sys_clinic_room SET location = '门诊楼3楼311' WHERE id = 8610000000000000011;  -- 心血管内科四诊室
UPDATE sys_clinic_room SET location = '门诊楼3楼312' WHERE id = 8610000000000000012;  -- 神经内科一诊室
UPDATE sys_clinic_room SET location = '门诊楼3楼313' WHERE id = 8610000000000000013;  -- 神经内科二诊室
UPDATE sys_clinic_room SET location = '门诊楼3楼314' WHERE id = 8610000000000000014;  -- 神经内科三诊室
UPDATE sys_clinic_room SET location = '门诊楼3楼315' WHERE id = 8610000000000000015;  -- 内分泌科一诊室
UPDATE sys_clinic_room SET location = '门诊楼3楼316' WHERE id = 8610000000000000016;  -- 内分泌科二诊室
UPDATE sys_clinic_room SET location = '门诊楼3楼317' WHERE id = 8610000000000000017;  -- 内分泌科三诊室
UPDATE sys_clinic_room SET location = '门诊楼3楼318' WHERE id = 8610000000000000022;  -- 风湿免疫科一诊室
UPDATE sys_clinic_room SET location = '门诊楼3楼319' WHERE id = 8610000000000000023;  -- 风湿免疫科二诊室
UPDATE sys_clinic_room SET location = '门诊楼3楼320' WHERE id = 8610000000000000026;  -- 全科医学科一诊室
UPDATE sys_clinic_room SET location = '门诊楼3楼321' WHERE id = 8610000000000000027;  -- 全科医学科二诊室
UPDATE sys_clinic_room SET location = '门诊楼3楼322' WHERE id = 8610000000000000028;  -- 全科医学科三诊室
-- 门诊楼4楼
UPDATE sys_clinic_room SET location = '门诊楼4楼401' WHERE id = 8610000000000000029;  -- 普通外科一诊室
UPDATE sys_clinic_room SET location = '门诊楼4楼402' WHERE id = 8610000000000000030;  -- 普通外科二诊室
UPDATE sys_clinic_room SET location = '门诊楼4楼403' WHERE id = 8610000000000000031;  -- 普通外科三诊室
UPDATE sys_clinic_room SET location = '门诊楼4楼404' WHERE id = 8610000000000000032;  -- 普通外科四诊室
UPDATE sys_clinic_room SET location = '门诊楼4楼405' WHERE id = 8610000000000000033;  -- 骨科一诊室
UPDATE sys_clinic_room SET location = '门诊楼4楼406' WHERE id = 8610000000000000034;  -- 骨科二诊室
UPDATE sys_clinic_room SET location = '门诊楼4楼407' WHERE id = 8610000000000000035;  -- 骨科三诊室
UPDATE sys_clinic_room SET location = '门诊楼4楼408' WHERE id = 8610000000000000036;  -- 神经外科一诊室
UPDATE sys_clinic_room SET location = '门诊楼4楼409' WHERE id = 8610000000000000037;  -- 神经外科二诊室
UPDATE sys_clinic_room SET location = '门诊楼4楼410' WHERE id = 8610000000000000038;  -- 心胸外科一诊室
UPDATE sys_clinic_room SET location = '门诊楼4楼411' WHERE id = 8610000000000000039;  -- 心胸外科二诊室
UPDATE sys_clinic_room SET location = '门诊楼4楼412' WHERE id = 8610000000000000040;  -- 泌尿外科一诊室
UPDATE sys_clinic_room SET location = '门诊楼4楼413' WHERE id = 8610000000000000041;  -- 泌尿外科二诊室
UPDATE sys_clinic_room SET location = '门诊楼4楼414' WHERE id = 8610000000000000042;  -- 烧伤整形外科一诊室
UPDATE sys_clinic_room SET location = '门诊楼4楼415' WHERE id = 8610000000000000043;  -- 烧伤整形外科二诊室
UPDATE sys_clinic_room SET location = '门诊楼4楼416' WHERE id = 8610000000000000044;  -- 血管外科一诊室
UPDATE sys_clinic_room SET location = '门诊楼4楼417' WHERE id = 8610000000000000045;  -- 血管外科二诊室
UPDATE sys_clinic_room SET location = '门诊楼4楼418' WHERE id = 8610000000000000046;  -- 肝胆外科一诊室
UPDATE sys_clinic_room SET location = '门诊楼4楼419' WHERE id = 8610000000000000047;  -- 肝胆外科二诊室
UPDATE sys_clinic_room SET location = '门诊楼4楼420' WHERE id = 8610000000000000048;  -- 甲乳外科一诊室
UPDATE sys_clinic_room SET location = '门诊楼4楼421' WHERE id = 8610000000000000049;  -- 甲乳外科二诊室
UPDATE sys_clinic_room SET location = '门诊楼4楼422' WHERE id = 8610000000000000050;  -- 肛肠外科一诊室
UPDATE sys_clinic_room SET location = '门诊楼4楼423' WHERE id = 8610000000000000051;  -- 肛肠外科二诊室
UPDATE sys_clinic_room SET location = '门诊楼4楼424' WHERE id = 8610000000000000121;  -- 疼痛科1诊室
-- 门诊楼5楼
UPDATE sys_clinic_room SET location = '门诊楼5楼501' WHERE id = 8610000000000000052;  -- 妇科一诊室
UPDATE sys_clinic_room SET location = '门诊楼5楼502' WHERE id = 8610000000000000053;  -- 妇科二诊室
UPDATE sys_clinic_room SET location = '门诊楼5楼503' WHERE id = 8610000000000000054;  -- 妇科三诊室
UPDATE sys_clinic_room SET location = '门诊楼5楼504' WHERE id = 8610000000000000055;  -- 产科一诊室
UPDATE sys_clinic_room SET location = '门诊楼5楼505' WHERE id = 8610000000000000056;  -- 产科二诊室
UPDATE sys_clinic_room SET location = '门诊楼5楼506' WHERE id = 8610000000000000057;  -- 产科三诊室
UPDATE sys_clinic_room SET location = '门诊楼5楼507' WHERE id = 8610000000000000058;  -- 生殖医学中心一诊室
UPDATE sys_clinic_room SET location = '门诊楼5楼508' WHERE id = 8610000000000000059;  -- 生殖医学中心二诊室
UPDATE sys_clinic_room SET location = '门诊楼5楼509' WHERE id = 8610000000000000060;  -- 产前诊断中心一诊室
UPDATE sys_clinic_room SET location = '门诊楼5楼510' WHERE id = 8610000000000000061;  -- 产前诊断中心二诊室
-- 门诊楼6楼
UPDATE sys_clinic_room SET location = '门诊楼6楼601' WHERE id = 8610000000000000062;  -- 小儿内科一诊室
UPDATE sys_clinic_room SET location = '门诊楼6楼602' WHERE id = 8610000000000000063;  -- 小儿内科二诊室
UPDATE sys_clinic_room SET location = '门诊楼6楼603' WHERE id = 8610000000000000064;  -- 小儿内科三诊室
UPDATE sys_clinic_room SET location = '门诊楼6楼604' WHERE id = 8610000000000000065;  -- 小儿外科一诊室
UPDATE sys_clinic_room SET location = '门诊楼6楼605' WHERE id = 8610000000000000066;  -- 小儿外科二诊室
UPDATE sys_clinic_room SET location = '门诊楼6楼606' WHERE id = 8610000000000000069;  -- 儿童保健科一诊室
UPDATE sys_clinic_room SET location = '门诊楼6楼607' WHERE id = 8610000000000000070;  -- 儿童保健科二诊室
-- 门诊楼7楼
UPDATE sys_clinic_room SET location = '门诊楼7楼701' WHERE id = 8610000000000000093;  -- 中医内科一诊室
UPDATE sys_clinic_room SET location = '门诊楼7楼702' WHERE id = 8610000000000000094;  -- 中医内科二诊室
UPDATE sys_clinic_room SET location = '门诊楼7楼703' WHERE id = 8610000000000000095;  -- 中医骨伤科一诊室
UPDATE sys_clinic_room SET location = '门诊楼7楼704' WHERE id = 8610000000000000096;  -- 中医骨伤科二诊室
UPDATE sys_clinic_room SET location = '门诊楼7楼705' WHERE id = 8610000000000000097;  -- 针灸推拿科一诊室
UPDATE sys_clinic_room SET location = '门诊楼7楼706' WHERE id = 8610000000000000098;  -- 针灸推拿科二诊室
UPDATE sys_clinic_room SET location = '门诊楼7楼707' WHERE id = 8610000000000000099;  -- 中医妇科一诊室
UPDATE sys_clinic_room SET location = '门诊楼7楼708' WHERE id = 8610000000000000100;  -- 中医妇科二诊室
UPDATE sys_clinic_room SET location = '门诊楼7楼709' WHERE id = 8610000000000000101;  -- 中医儿科一诊室
UPDATE sys_clinic_room SET location = '门诊楼7楼710' WHERE id = 8610000000000000102;  -- 中医儿科二诊室
-- 门诊楼8楼
UPDATE sys_clinic_room SET location = '门诊楼8楼801' WHERE id = 8610000000000000103;  -- 精神科门诊一诊室
UPDATE sys_clinic_room SET location = '门诊楼8楼802' WHERE id = 8610000000000000104;  -- 精神科门诊二诊室
UPDATE sys_clinic_room SET location = '门诊楼8楼803' WHERE id = 8610000000000000105;  -- 临床心理科一诊室
UPDATE sys_clinic_room SET location = '门诊楼8楼804' WHERE id = 8610000000000000106;  -- 临床心理科二诊室
UPDATE sys_clinic_room SET location = '门诊楼8楼805' WHERE id = 8610000000000000107;  -- 睡眠医学中心一诊室
UPDATE sys_clinic_room SET location = '门诊楼8楼806' WHERE id = 8610000000000000108;  -- 睡眠医学中心二诊室


