-- 594-角色菜单职责边界梳理（撤越权 · 补职责缺口）
--
-- 背景：
--   45 个角色 × 1596 条授权逐角色比对岗位职责后，存在三类问题：
--   ① 越权：审批人拿了业务单据页（采购订单）、非主数据岗拿了字典维护页（药品字典）、
--      体检前台/门诊办拿了体检价格定价、发药与临床药师拿了药库入库单；
--   ② 缺口：岗位职责写了但页面一条没授（物资库管员无出入库、财务科负责人无日结/对账、
--      护理部主任无护理质控、手术室调度无工作台）；
--   ③ 患者角色拿到院内审批待办。
--
-- 口径：
--   · 只动 sys_role_menu，不动 sys_menu 结构、不动 URL、不动任何业务代码；
--   · 全部幂等（NOT EXISTS / 精确 DELETE），可重复执行；sys_role_menu 有 uk_role_menu(role_id,menu_id)；
--   · 补页面必须同时补其父目录，否则侧栏渲染不出、守卫按菜单树判不可达；
--   · 审批人看单据一律走「统一待办」只读详情，不给业务页面（AGENTS §8.1）。
--
-- 回滚：
--   撤权部分按本文件「一、撤权」逐条 INSERT 回 sys_role_menu 即可；
--   补权部分 DELETE FROM sys_role_menu WHERE (role_id, menu_id) IN (...) 或按 id 段删。
--
-- 执行后必须清权限缓存：his:perm:role:*（TTL 10 分钟，不清则 10 分钟内行为不变）

-- ============ 一、撤权 ============
-- 医生(2)：体检登记归体检中心、门诊治疗室归门诊护士、医嘱基础字典归信息科/药事
DELETE FROM sys_role_menu WHERE role_id = 2  AND menu_id IN (905, 206, 2383);
-- 药剂师(5)、临床药师(13)：药品入库单归药库管理员；药品字典是主数据，归药库/信息科
DELETE FROM sys_role_menu WHERE role_id IN (5, 13) AND menu_id IN (506, 5660000000000000001);
-- 检验技师(11)：检验项目白话词典是患者/客服侧科普页
DELETE FROM sys_role_menu WHERE role_id = 11 AND menu_id = 1133;
-- 患者(19)：统一待办是院内审批待办
DELETE FROM sys_role_menu WHERE role_id = 19 AND menu_id = 29654;
-- 护理调配员(34)：排班维护归科室排班员/护士长，590 已收口过一次，此处清回退残留
DELETE FROM sys_role_menu WHERE role_id = 34 AND menu_id IN (331, 2935);
-- 门诊办管理员(25)、体检中心前台(43)：体检价格定价归物价员/财务科
DELETE FROM sys_role_menu WHERE role_id IN (25, 43) AND menu_id = 29901;
-- 科主任(27)、设备与供应室管理员(39)：采购订单是药品采购单据页，审批在统一待办
DELETE FROM sys_role_menu WHERE role_id IN (27, 39) AND menu_id = 505;
-- 财务科负责人(48)：体检套餐维护归体检中心
DELETE FROM sys_role_menu WHERE role_id = 48 AND menu_id = 2930;

-- ============ 二、补权（页面 + 父目录） ============
-- 医生(2)：危急值管理（危急值必须直达开单医生）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time)
SELECT 9223000000005940001, 2, 608, 'sql594', NOW(), 'sql594', NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 2 AND menu_id = 608);

-- 住院护士(3)：护理管理目录 + VTE 防控与监测（措施落实人是护士）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time)
SELECT 9223000000005940010 + seq, 3, mid, 'sql594', NOW(), 'sql594', NOW()
FROM (SELECT 0 AS seq, 330 AS mid UNION ALL SELECT 1, 332) t
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 3 AND rm.menu_id = t.mid);

-- 前台导诊(7)：患者中心(700) + 患者管理(701)，门（急）诊管理(200) + 就诊总览(204)
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time)
SELECT 9223000000005940020 + seq, 7, mid, 'sql594', NOW(), 'sql594', NOW()
FROM (SELECT 0 AS seq, 700 AS mid UNION ALL SELECT 1, 701 UNION ALL SELECT 2, 200 UNION ALL SELECT 3, 204) t
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 7 AND rm.menu_id = t.mid);

-- 审计统计员(17)：报表统计(1200) + 运营统计报表(1201) + AI 运营问数(2940)
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time)
SELECT 9223000000005940030 + seq, 17, mid, 'sql594', NOW(), 'sql594', NOW()
FROM (SELECT 0 AS seq, 1200 AS mid UNION ALL SELECT 1, 1201 UNION ALL SELECT 2, 2940) t
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 17 AND rm.menu_id = t.mid);

-- 护理部主任(29)、科护士长(30)：护理管理(330) + 护理质控(334) + 院内 VTE 监测(333) + 护士长手册
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time)
SELECT 9223000000005940040 + r.rk * 10 + t.seq, r.rid, t.mid, 'sql594', NOW(), 'sql594', NOW()
FROM (SELECT 0 AS rk, 29 AS rid UNION ALL SELECT 1, 30) r
JOIN (SELECT 0 AS seq, 330 AS mid UNION ALL SELECT 1, 334 UNION ALL SELECT 2, 333 UNION ALL SELECT 3, 8920614350000000001) t
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.rid AND rm.menu_id = t.mid);

-- 手术室护士(32)：医技医辅(400) + 器械包追溯(903)
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time)
SELECT 9223000000005940060 + seq, 32, mid, 'sql594', NOW(), 'sql594', NOW()
FROM (SELECT 0 AS seq, 400 AS mid UNION ALL SELECT 1, 903) t
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 32 AND rm.menu_id = t.mid);

-- 体检中心前台(43)：患者中心(700) + 患者管理(701)（此前只有「患者管理-新增」按钮却无页面）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time)
SELECT 9223000000005940070 + seq, 43, mid, 'sql594', NOW(), 'sql594', NOW()
FROM (SELECT 0 AS seq, 700 AS mid UNION ALL SELECT 1, 701) t
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 43 AND rm.menu_id = t.mid);

-- 手术室调度(45)：门户(100) + 工作台(101) + 消息中心(102) + 统一待办（原先只有一页业务页，登录后首页空白）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time)
SELECT 9223000000005940080 + seq, 45, mid, 'sql594', NOW(), 'sql594', NOW()
FROM (SELECT 0 AS seq, 100 AS mid UNION ALL SELECT 1, 101 UNION ALL SELECT 2, 102 UNION ALL SELECT 3, 29654) t
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 45 AND rm.menu_id = t.mid);

-- 财务科负责人(48)：发票管理(1004) + 退费申请(1005) + 财务日结(1008) + 支付渠道对账(2320)
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time)
SELECT 9223000000005940090 + seq, 48, mid, 'sql594', NOW(), 'sql594', NOW()
FROM (SELECT 0 AS seq, 1004 AS mid UNION ALL SELECT 1, 1005 UNION ALL SELECT 2, 1008 UNION ALL SELECT 3, 2320) t
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 48 AND rm.menu_id = t.mid);

-- ============ 四、补父目录（页面已授、目录未授＝侧栏不渲染） ============
-- 全库扫描发现 27 条「页面授了、父目录没授」，这些人侧栏里根本看不到页面。
-- 典型：医生(2) 看不到手术排期/危急值；患者(19)、客服(24) 看不到门诊服务台；
--       病区护士长(10)/医务科(26)/科主任(27)/护理部主任(29) 看不到「权限申请」入口。
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time)
SELECT 9223000000005940100 + seq, rid, mid, 'sql594', NOW(), 'sql594', NOW()
FROM (SELECT 1 AS seq, 2 AS rid, 29810 AS mid
      UNION ALL SELECT 2, 2, 29700      -- 医生：手术管理、医疗质量与病案
      UNION ALL SELECT 3, 3, 29810      -- 住院护士：手术管理
      UNION ALL SELECT 4, 8, 29810      -- 急诊医生：手术管理
      UNION ALL SELECT 5, 10, 29810     -- 病区护士长：手术管理
      UNION ALL SELECT 6, 10, 1100      -- 病区护士长：系统管理（权限申请入口）
      UNION ALL SELECT 7, 19, 29656     -- 患者：门诊服务台
      UNION ALL SELECT 8, 23, 29656     -- 行政人员：门诊服务台
      UNION ALL SELECT 9, 24, 29656     -- 客服专员：门诊服务台
      UNION ALL SELECT 10, 25, 300      -- 门诊办管理员：住院管理（双向转诊）
      UNION ALL SELECT 11, 25, 29656    -- 门诊办管理员：门诊服务台（满意度评价）
      UNION ALL SELECT 12, 26, 1100     -- 医务科管理员：权限申请入口
      UNION ALL SELECT 13, 27, 1100     -- 科主任：权限申请入口
      UNION ALL SELECT 14, 29, 1100     -- 护理部主任：权限申请入口
      UNION ALL SELECT 15, 45, 29810    -- 手术室调度：手术管理
     ) t
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = t.rid AND rm.menu_id = t.mid);

-- ============ 三、回查 ============
-- ① 撤权后应 0 行
SELECT role_id, menu_id FROM sys_role_menu
WHERE (role_id = 2 AND menu_id IN (905, 206, 2383))
   OR (role_id IN (5, 13) AND menu_id IN (506, 5660000000000000001))
   OR (role_id = 11 AND menu_id = 1133)
   OR (role_id = 19 AND menu_id = 29654)
   OR (role_id = 34 AND menu_id IN (331, 2935))
   OR (role_id IN (25, 43) AND menu_id = 29901)
   OR (role_id IN (27, 39) AND menu_id = 505)
   OR (role_id = 48 AND menu_id = 2930);

-- ② 补权回查（应 33 行）
SELECT role_id, COUNT(*) AS cnt FROM sys_role_menu
WHERE id BETWEEN 9223000000005940000 AND 9223000000005940099
GROUP BY role_id ORDER BY role_id;