-- 596  科室负责人挂接（595 配编后 54 个临床科室 dept_leader_id 全空、全库 role 27 只有 1 人）
-- 口径：科主任 = 在职医生中「已是科主任 → 职称 401→301→201→102→101 → 入职最早」
-- 岗位：收敛为一条 role 27（role 27 菜单 96/96 全覆盖 role 2，不重复挂两岗）
-- 例外：儿童医学中心是分组节点（node_type=2 但下辖 4 个亚专业），不设科主任
SET NAMES utf8mb4;

UPDATE sys_department SET dept_leader_id=897001001 WHERE id=19580003;  -- 呼吸内科 → 沈春国（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001001 AND dept_id=19580003;
UPDATE sys_department SET dept_leader_id=8999000000000300032 WHERE id=19580004;  -- 消化内科 → 雷晓燕（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=8999000000000300032 AND dept_id=19580004;
UPDATE sys_department SET dept_leader_id=897001015 WHERE id=19580005;  -- 心血管内科 → 施志庆（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001015 AND dept_id=19580005;
UPDATE sys_department SET dept_leader_id=897001022 WHERE id=19580006;  -- 神经内科 → 倪金堂（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001022 AND dept_id=19580006;
UPDATE sys_department SET dept_leader_id=897001029 WHERE id=19580007;  -- 内分泌科 → 杨长祥（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001029 AND dept_id=19580007;
UPDATE sys_department SET dept_leader_id=897001036 WHERE id=19580008;  -- 肾内科 → 郭锦生（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001036 AND dept_id=19580008;
UPDATE sys_department SET dept_leader_id=897001043 WHERE id=19580009;  -- 血液科 → 吕立邦（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001043 AND dept_id=19580009;
UPDATE sys_department SET dept_leader_id=8999000000000300187 WHERE id=19580010;  -- 风湿免疫科 → 杜晓东（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=8999000000000300187 AND dept_id=19580010;
UPDATE sys_department SET dept_leader_id=897001057 WHERE id=19580011;  -- 老年医学中心 → 钱贵生（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001057 AND dept_id=19580011;
UPDATE sys_department SET dept_leader_id=897001071 WHERE id=19580013;  -- 普通外科 → 肖卫才（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001071 AND dept_id=19580013;
UPDATE sys_department SET dept_leader_id=897001078 WHERE id=19580014;  -- 骨科医学中心 → 杜金荣（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001078 AND dept_id=19580014;
UPDATE sys_department SET dept_leader_id=897001085 WHERE id=19580015;  -- 神经外科 → 谢建成（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001085 AND dept_id=19580015;
UPDATE sys_department SET dept_leader_id=8999000000000300320 WHERE id=19580016;  -- 胸外科 → 许嘉伟（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=8999000000000300320 AND dept_id=19580016;
UPDATE sys_department SET dept_leader_id=897001099 WHERE id=19580017;  -- 泌尿外科 → 肖春芝（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001099 AND dept_id=19580017;
UPDATE sys_department SET dept_leader_id=897001113 WHERE id=19580019;  -- 介入医学中心(介入血管外科) → 严吉邦（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001113 AND dept_id=19580019;
UPDATE sys_department SET dept_leader_id=897001120 WHERE id=19580020;  -- 肝胆医院 → 徐宝信（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001120 AND dept_id=19580020;
UPDATE sys_department SET dept_leader_id=897001141 WHERE id=19580022;  -- 妇产科 → 许秀云（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001141 AND dept_id=19580022;
UPDATE sys_department SET dept_leader_id=897001155 WHERE id=19580024;  -- 生殖中心 → 龙耀永（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001155 AND dept_id=19580024;
UPDATE sys_department SET dept_leader_id=8999000000000300451 WHERE id=19580026;  -- 小儿内科 → 钟倩倩（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=8999000000000300451 AND dept_id=19580026;
UPDATE sys_department SET dept_leader_id=897001176 WHERE id=19580027;  -- 小儿外科 → 钱云元（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001176 AND dept_id=19580027;
UPDATE sys_department SET dept_leader_id=8999000000000300489 WHERE id=19580028;  -- 新生儿科 → 廖文斌（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=8999000000000300489 AND dept_id=19580028;
UPDATE sys_department SET dept_leader_id=897001197 WHERE id=19580030;  -- 眼科 → 郭长峰（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001197 AND dept_id=19580030;
UPDATE sys_department SET dept_leader_id=897001204 WHERE id=19580031;  -- 耳鼻咽喉头颈外科 → 陈秋信（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001204 AND dept_id=19580031;
UPDATE sys_department SET dept_leader_id=897001211 WHERE id=19580032;  -- 口腔科 → 邱治生（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001211 AND dept_id=19580032;
UPDATE sys_department SET dept_leader_id=897001218 WHERE id=19580033;  -- 皮肤科 → 任卫政（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001218 AND dept_id=19580033;
UPDATE sys_department SET dept_leader_id=897001470 WHERE id=19580039;  -- 麻醉医学中心 → 顾承泽（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001470 AND dept_id=19580039;
UPDATE sys_department SET dept_leader_id=897001356 WHERE id=19580041;  -- 康复医学科 → 徐治福（副主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001356 AND dept_id=19580041;
UPDATE sys_department SET dept_leader_id=9301 WHERE id=19580048;  -- 急诊医学科 → 周海永（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=9301 AND dept_id=19580048;
UPDATE sys_department SET dept_leader_id=897001408 WHERE id=19580050;  -- 重症医学科 → 石淑娥（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001408 AND dept_id=19580050;
UPDATE sys_department SET dept_leader_id=8999000000000300543 WHERE id=19580053;  -- 中医科 → 程露露（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=8999000000000300543 AND dept_id=19580053;
UPDATE sys_department SET dept_leader_id=8999000000000300557 WHERE id=19580054;  -- 中医骨伤科 → 江伟东（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=8999000000000300557 AND dept_id=19580054;
UPDATE sys_department SET dept_leader_id=8999000000000300570 WHERE id=19580055;  -- 针灸理疗科 → 陶浩然（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=8999000000000300570 AND dept_id=19580055;
UPDATE sys_department SET dept_leader_id=897001253 WHERE id=19580056;  -- 中医妇科 → 康定明（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001253 AND dept_id=19580056;
UPDATE sys_department SET dept_leader_id=8999000000000300597 WHERE id=19580057;  -- 中医儿科 → 秦语桐（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=8999000000000300597 AND dept_id=19580057;
UPDATE sys_department SET dept_leader_id=897001274 WHERE id=19580059;  -- 肿瘤科 → 严志堂（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001274 AND dept_id=19580059;
UPDATE sys_department SET dept_leader_id=8999000000000300656 WHERE id=19580062;  -- 安宁疗护科 → 余桂英（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=8999000000000300656 AND dept_id=19580062;
UPDATE sys_department SET dept_leader_id=897001288 WHERE id=19580064;  -- 精神科 → 石爱芬（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001288 AND dept_id=19580064;
UPDATE sys_department SET dept_leader_id=897001295 WHERE id=19580065;  -- 临床心理科 → 何有贵（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001295 AND dept_id=19580065;
UPDATE sys_department SET dept_leader_id=897001302 WHERE id=19580066;  -- 睡眠医学中心 → 谭兰花（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001302 AND dept_id=19580066;
UPDATE sys_department SET dept_leader_id=897001414 WHERE id=19580068;  -- 发热门诊 → 苏凤娥（副主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001414 AND dept_id=19580068;
UPDATE sys_department SET dept_leader_id=897001418 WHERE id=19580069;  -- 肠道门诊 → 江倩静（主治医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001418 AND dept_id=19580069;
UPDATE sys_department SET dept_leader_id=8999000000000300679 WHERE id=19580070;  -- 肝病科 → 王雪梅（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=8999000000000300679 AND dept_id=19580070;
UPDATE sys_department SET dept_leader_id=8999000000000100001 WHERE id=19580074;  -- 预防保健科 → 黄立澈（主治医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=8999000000000100001 AND dept_id=19580074;
UPDATE sys_department SET dept_leader_id=8999000000000300694 WHERE id=19580086;  -- 全科医学科 → 钟秀英（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=8999000000000300694 AND dept_id=19580086;
UPDATE sys_department SET dept_leader_id=897001127 WHERE id=19580087;  -- 乳甲外科 → 崔锦军（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001127 AND dept_id=19580087;
UPDATE sys_department SET dept_leader_id=897001134 WHERE id=19580088;  -- 肛肠外科 → 于志明（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001134 AND dept_id=19580088;
UPDATE sys_department SET dept_leader_id=897001162 WHERE id=19580089;  -- 产前诊断中心 → 康秋元（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001162 AND dept_id=19580089;
UPDATE sys_department SET dept_leader_id=897001190 WHERE id=19580090;  -- 儿童保健科 → 黄建平（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001190 AND dept_id=19580090;
UPDATE sys_department SET dept_leader_id=897001225 WHERE id=19580091;  -- 整形激光美容科 → 吕福堂（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=897001225 AND dept_id=19580091;
UPDATE sys_department SET dept_leader_id=8999000000000100113 WHERE id=19580098;  -- 疼痛科 → 鲍涛中（主治医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=8999000000000100113 AND dept_id=19580098;
UPDATE sys_department SET dept_leader_id=8999000000000100124 WHERE id=19580099;  -- 感染科 → 李奕德（主治医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=8999000000000100124 AND dept_id=19580099;
UPDATE sys_department SET dept_leader_id=8999000000000100138 WHERE id=19580100;  -- 血液净化中心 → 王川海（主治医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=8999000000000100138 AND dept_id=19580100;
UPDATE sys_department SET dept_leader_id=8999000000000300765 WHERE id=19580113;  -- 心脏大血管外科 → 薛秋菊（主任医师）
UPDATE sys_employee_post SET role_id=27 WHERE employee_id=8999000000000300765 AND dept_id=19580113;
