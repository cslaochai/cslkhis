-- 469 P4 零授权按钮归属（2026-12-03）
-- 口径：管理员统一持有；业务按钮按真实岗位归口；2084 门诊病历-修改 按 109 §6 暂不授（等质控流程）。
-- 2385 医嘱字典-修改 前后端均无引用，删除菜单（软删）。
-- 同时补 4 条页面授权，保证写按钮的岗位能打开对应页面。

SET NAMES utf8mb4;

UPDATE sys_menu SET del_flag = 1 WHERE id = 2385;

-- 1134 新增或修改 / lab:plain:upsert -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047001, 1, 1134, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 1134);
-- 1134 新增或修改 / lab:plain:upsert -> 检验技师
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047002, 11, 1134, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 11 AND x.menu_id = 1134);
-- 1135 删除 / lab:plain:delete -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047003, 1, 1135, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 1135);
-- 1135 删除 / lab:plain:delete -> 检验技师
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047004, 11, 1135, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 11 AND x.menu_id = 1135);
-- 2044 欠费管控-新增 / charge:arrearsControl:add -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047005, 1, 2044, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2044);
-- 2107 患者主索引-修改 / patient:empi:edit -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047006, 1, 2107, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2107);
-- 2107 患者主索引-修改 / patient:empi:edit -> 信息科管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047007, 33, 2107, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 33 AND x.menu_id = 2107);
-- 2108 患者主索引-删除 / patient:empi:delete -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047008, 1, 2108, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2108);
-- 2108 患者主索引-删除 / patient:empi:delete -> 信息科管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047009, 33, 2108, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 33 AND x.menu_id = 2108);
-- 2111 健康档案-新增 / patient:profile:add -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047010, 1, 2111, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2111);
-- 2111 健康档案-新增 / patient:profile:add -> 护士
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047011, 3, 2111, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 3 AND x.menu_id = 2111);
-- 2111 健康档案-新增 / patient:profile:add -> 临床药师
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047012, 13, 2111, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 13 AND x.menu_id = 2111);
-- 2111 健康档案-新增 / patient:profile:add -> 急诊分诊护士
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047013, 44, 2111, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 44 AND x.menu_id = 2111);
-- 2112 健康档案-修改 / patient:profile:edit -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047014, 1, 2112, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2112);
-- 2112 健康档案-修改 / patient:profile:edit -> 护士
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047015, 3, 2112, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 3 AND x.menu_id = 2112);
-- 2112 健康档案-修改 / patient:profile:edit -> 临床药师
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047016, 13, 2112, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 13 AND x.menu_id = 2112);
-- 2112 健康档案-修改 / patient:profile:edit -> 急诊分诊护士
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047017, 44, 2112, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 44 AND x.menu_id = 2112);
-- 2113 健康档案-删除 / patient:profile:delete -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047018, 1, 2113, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2113);
-- 2114 科室管理-新增 / org:dept:add -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047019, 1, 2114, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2114);
-- 2114 科室管理-新增 / org:dept:add -> 医务科管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047020, 26, 2114, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 26 AND x.menu_id = 2114);
-- 2115 科室管理-删除 / org:dept:delete -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047021, 1, 2115, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2115);
-- 2115 科室管理-删除 / org:dept:delete -> 医务科管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047022, 26, 2115, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 26 AND x.menu_id = 2115);
-- 2116 诊室管理-新增 / org:clinicRoom:add -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047023, 1, 2116, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2116);
-- 2116 诊室管理-新增 / org:clinicRoom:add -> 门诊办管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047024, 25, 2116, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 25 AND x.menu_id = 2116);
-- 2117 诊室管理-删除 / org:clinicRoom:delete -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047025, 1, 2117, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2117);
-- 2117 诊室管理-删除 / org:clinicRoom:delete -> 门诊办管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047026, 25, 2117, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 25 AND x.menu_id = 2117);
-- 2119 员工管理-删除 / org:employee:delete -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047027, 1, 2119, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2119);
-- 2119 员工管理-删除 / org:employee:delete -> 信息科管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047028, 33, 2119, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 33 AND x.menu_id = 2119);
-- 2126 设备管理-删除 / asset:equipment:delete -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047029, 1, 2126, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2126);
-- 2126 设备管理-删除 / asset:equipment:delete -> 设备与供应室管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047030, 39, 2126, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 39 AND x.menu_id = 2126);
-- 2134 绩效与成本核算-新增 / report:perf:add -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047031, 1, 2134, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2134);
-- 2134 绩效与成本核算-新增 / report:perf:add -> 审计统计员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047032, 17, 2134, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 17 AND x.menu_id = 2134);
-- 2171 医疗纠纷-登记与修改 / qc:dispute:add -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047033, 1, 2171, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2171);
-- 2171 医疗纠纷-登记与修改 / qc:dispute:add -> 医务科管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047034, 26, 2171, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 26 AND x.menu_id = 2171);
-- 2172 医疗纠纷-受理/调查/处理/结案/撤销 / qc:dispute:edit -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047035, 1, 2172, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2172);
-- 2172 医疗纠纷-受理/调查/处理/结案/撤销 / qc:dispute:edit -> 医务科管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047036, 26, 2172, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 26 AND x.menu_id = 2172);
-- 2175 日间手术-目录维护与预约登记 / ipd:daySurgery:add -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047037, 1, 2175, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2175);
-- 2175 日间手术-目录维护与预约登记 / ipd:daySurgery:add -> 医务科管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047038, 26, 2175, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 26 AND x.menu_id = 2175);
-- 2175 日间手术-目录维护与预约登记 / ipd:daySurgery:add -> 科主任
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047039, 27, 2175, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 27 AND x.menu_id = 2175);
-- 2176 日间手术-评估/安排/完成/出院/转住院/随访 / ipd:daySurgery:edit -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047040, 1, 2176, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2176);
-- 2176 日间手术-评估/安排/完成/出院/转住院/随访 / ipd:daySurgery:edit -> 医务科管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047041, 26, 2176, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 26 AND x.menu_id = 2176);
-- 2176 日间手术-评估/安排/完成/出院/转住院/随访 / ipd:daySurgery:edit -> 科主任
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047042, 27, 2176, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 27 AND x.menu_id = 2176);
-- 2321 支付渠道对账-拉取账单/手工登记 / finance:payChannel:import -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047043, 1, 2321, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2321);
-- 2321 支付渠道对账-拉取账单/手工登记 / finance:payChannel:import -> 审计统计员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047044, 17, 2321, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 17 AND x.menu_id = 2321);
-- 2322 支付渠道对账-勾对 / finance:payChannel:match -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047045, 1, 2322, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2322);
-- 2322 支付渠道对账-勾对 / finance:payChannel:match -> 审计统计员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047046, 17, 2322, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 17 AND x.menu_id = 2322);
-- 2323 支付渠道对账-长款短款处理 / finance:payChannel:diff -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047047, 1, 2323, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2323);
-- 2323 支付渠道对账-长款短款处理 / finance:payChannel:diff -> 审计统计员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047048, 17, 2323, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 17 AND x.menu_id = 2323);
-- 2341 复诊收费策略-新增/修改 / opd:revisitPolicy:add -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047049, 1, 2341, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2341);
-- 2341 复诊收费策略-新增/修改 / opd:revisitPolicy:add -> 物价员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047050, 40, 2341, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 40 AND x.menu_id = 2341);
-- 2342 复诊收费策略-删除 / opd:revisitPolicy:delete -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047051, 1, 2342, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2342);
-- 2342 复诊收费策略-删除 / opd:revisitPolicy:delete -> 物价员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047052, 40, 2342, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 40 AND x.menu_id = 2342);
-- 2369 知识库-新增/修改/启停 / system:drugKnowledge:add -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047053, 1, 2369, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2369);
-- 2369 知识库-新增/修改/启停 / system:drugKnowledge:add -> 临床药师
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047054, 13, 2369, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 13 AND x.menu_id = 2369);
-- 2370 知识库-删除 / system:drugKnowledge:delete -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047055, 1, 2370, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2370);
-- 2370 知识库-删除 / system:drugKnowledge:delete -> 临床药师
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047056, 13, 2370, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 13 AND x.menu_id = 2370);
-- 2384 医嘱基础字典-新增 / ipd:orderDict:add -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047057, 1, 2384, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2384);
-- 2384 医嘱基础字典-新增 / ipd:orderDict:add -> 信息科管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047058, 33, 2384, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 33 AND x.menu_id = 2384);
-- 2386 医嘱基础字典-删除 / ipd:orderDict:delete -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047059, 1, 2386, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2386);
-- 2386 医嘱基础字典-删除 / ipd:orderDict:delete -> 信息科管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047060, 33, 2386, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 33 AND x.menu_id = 2386);
-- 2610 技术授权-新增/修改 / org:techAuth:add -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047061, 1, 2610, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2610);
-- 2610 技术授权-新增/修改 / org:techAuth:add -> 医务科管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047062, 26, 2610, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 26 AND x.menu_id = 2610);
-- 2611 技术授权-审批/驳回/收回 / org:techAuth:edit -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047063, 1, 2611, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2611);
-- 2611 技术授权-审批/驳回/收回 / org:techAuth:edit -> 医务科管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047064, 26, 2611, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 26 AND x.menu_id = 2611);
-- 2612 技术授权-删除 / org:techAuth:delete -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047065, 1, 2612, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2612);
-- 2612 技术授权-删除 / org:techAuth:delete -> 医务科管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047066, 26, 2612, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 26 AND x.menu_id = 2612);
-- 2613 技术授权-越权确认 / org:techAuth:override -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047067, 1, 2613, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2613);
-- 2613 技术授权-越权确认 / org:techAuth:override -> 医务科管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047068, 26, 2613, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 26 AND x.menu_id = 2613);
-- 2630 满意度-模板与发放 / qc:survey:add -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047069, 1, 2630, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2630);
-- 2630 满意度-模板与发放 / qc:survey:add -> 门诊办管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047070, 25, 2630, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 25 AND x.menu_id = 2630);
-- 2630 满意度-模板与发放 / qc:survey:add -> 客服专员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047071, 24, 2630, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 24 AND x.menu_id = 2630);
-- 2631 满意度-答卷录入与作废 / qc:survey:edit -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047072, 1, 2631, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2631);
-- 2631 满意度-答卷录入与作废 / qc:survey:edit -> 客服专员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047073, 24, 2631, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 24 AND x.menu_id = 2631);
-- 2631 满意度-答卷录入与作废 / qc:survey:edit -> 门诊办管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047074, 25, 2631, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 25 AND x.menu_id = 2631);
-- 2671 值班日志-登记/修改 / org:duty:log:edit -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047075, 1, 2671, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2671);
-- 2671 值班日志-登记/修改 / org:duty:log:edit -> 院办值班管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047076, 36, 2671, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 36 AND x.menu_id = 2671);
-- 2672 值班日志-删除 / org:duty:log:delete -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047077, 1, 2672, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2672);
-- 2672 值班日志-删除 / org:duty:log:delete -> 院办值班管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047078, 36, 2672, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 36 AND x.menu_id = 2672);
-- 2673 值班日志-交班/签收 / org:duty:log:handover -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047079, 1, 2673, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2673);
-- 2673 值班日志-交班/签收 / org:duty:log:handover -> 院办值班管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047080, 36, 2673, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 36 AND x.menu_id = 2673);
-- 2941 问数查询 / ai:operationQa:ask -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047081, 1, 2941, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2941);
-- 2941 问数查询 / ai:operationQa:ask -> 院领导
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047082, 18, 2941, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 18 AND x.menu_id = 2941);
-- 2941 问数查询 / ai:operationQa:ask -> 统计上报员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047083, 41, 2941, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 41 AND x.menu_id = 2941);
-- 2941 问数查询 / ai:operationQa:ask -> 审计统计员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047084, 17, 2941, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 17 AND x.menu_id = 2941);
-- 2941 问数查询 / ai:operationQa:ask -> 医保结算员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047085, 16, 2941, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 16 AND x.menu_id = 2941);
-- 2944 问数配置 / ai:operationQa:config -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047086, 1, 2944, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2944);
-- 29391 班次字典-新增 / shift:dict:add -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047087, 1, 29391, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 29391);
-- 29391 班次字典-新增 / shift:dict:add -> 科室排班员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047088, 28, 29391, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 28 AND x.menu_id = 29391);
-- 29392 班次字典-修改 / shift:dict:edit -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047089, 1, 29392, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 29392);
-- 29392 班次字典-修改 / shift:dict:edit -> 科室排班员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047090, 28, 29392, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 28 AND x.menu_id = 29392);
-- 29393 班次字典-删除 / shift:dict:delete -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047091, 1, 29393, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 29393);
-- 29603 员工排班-审核发布 / staff:schedule:audit -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047092, 1, 29603, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 29603);
-- 29603 员工排班-审核发布 / staff:schedule:audit -> 科主任
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047093, 27, 29603, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 27 AND x.menu_id = 29603);
-- 29603 员工排班-审核发布 / staff:schedule:audit -> 护理调配员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047094, 34, 29603, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 34 AND x.menu_id = 29603);
-- 29615 急诊排班-审核发布 / staff:schedule:audit -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047095, 1, 29615, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 29615);
-- 29615 急诊排班-审核发布 / staff:schedule:audit -> 科主任
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047096, 27, 29615, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 27 AND x.menu_id = 29615);
-- 29615 急诊排班-审核发布 / staff:schedule:audit -> 医务调配员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047097, 35, 29615, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 35 AND x.menu_id = 29615);
-- 29622 签名验签-验签作废 / sign:verify:edit -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047098, 1, 29622, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 29622);
-- 29622 签名验签-验签作废 / sign:verify:edit -> 医务科管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047099, 26, 29622, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 26 AND x.menu_id = 29622);
-- 29642 工作流-待办处理 / workflow:task:handle -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047100, 1, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 医生
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047101, 2, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 2 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 护士
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047102, 3, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 3 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 收费员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047103, 4, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 4 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 药剂师
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047104, 5, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 5 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 医技人员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047105, 6, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 6 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 前台导诊
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047106, 7, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 7 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 急诊医生
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047107, 8, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 8 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 门诊分诊护士
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047108, 9, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 9 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 护士长
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047109, 10, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 10 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 检验技师
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047110, 11, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 11 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 检查技师
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047111, 12, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 12 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 临床药师
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047112, 13, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 13 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 病案编码员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047113, 14, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 14 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 病案质控员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047114, 15, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 15 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 医保结算员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047115, 16, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 16 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 审计统计员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047116, 17, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 17 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 院领导
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047117, 18, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 18 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 放射诊断医师
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047118, 20, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 20 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 营养师
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047119, 21, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 21 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 公卫医师
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047120, 22, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 22 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 行政人员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047121, 23, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 23 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 客服专员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047122, 24, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 24 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 门诊办管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047123, 25, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 25 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 医务科管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047124, 26, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 26 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 科主任
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047125, 27, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 27 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 科室排班员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047126, 28, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 28 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 护理部主任
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047127, 29, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 29 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 科护士长
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047128, 30, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 30 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 麻醉医师
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047129, 31, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 31 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 手术室护士
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047130, 32, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 32 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 信息科管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047131, 33, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 33 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 护理调配员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047132, 34, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 34 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 医务调配员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047133, 35, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 35 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 院办值班管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047134, 36, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 36 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 药库管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047135, 37, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 37 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 物资库管员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047136, 38, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 38 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 设备与供应室管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047137, 39, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 39 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 物价员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047138, 40, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 40 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 统计上报员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047139, 41, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 41 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 体检中心前台
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047140, 43, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 43 AND x.menu_id = 29642);
-- 29642 工作流-待办处理 / workflow:task:handle -> 急诊分诊护士
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047141, 44, 29642, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 44 AND x.menu_id = 29642);
-- 2383 页面 -> 系统管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047142, 1, 2383, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 2383);
-- 1133 页面 -> 检验技师
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047143, 11, 1133, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 11 AND x.menu_id = 1133);
-- 702 页面 -> 信息科管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047144, 33, 702, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 33 AND x.menu_id = 702);
-- 803 页面 -> 信息科管理员
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047145, 33, 803, 'sql469', 'sql469' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 33 AND x.menu_id = 803);

-- 清缓存：his:perm:role:*

-- 回滚：DELETE FROM sys_role_menu WHERE create_by = 'sql469'; UPDATE sys_menu SET del_flag = 0 WHERE id = 2385;
