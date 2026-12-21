-- sys_flow_definition  铺底数据：10 行（按主键序 自 dev 库 2026-12-18 导出）
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;
START TRANSACTION;
INSERT INTO `sys_flow_definition` (`id`, `flow_code`, `flow_name`, `flow_desc`, `status`, `version`, `model_json`, `create_by`, `create_by_id`, `create_time`, `update_by`, `update_by_id`, `update_time`)
VALUES
(296430000000000001, 'PATIENT_CONSULT', '患者咨询分流', '患者在小程序里问健康/就医问题的通用入口。凡是问“怎么办/挂什么科/报告怎么看”且没有具体业务单据的，都走这条。', 1, 1, '{"nodes":["START","ROUTE","ANSWER_REPORT","ANSWER_REGISTRATION","ANSWER_GENERAL","END"]}', 'sql328', 1, '2026-11-14 17:33:17', 'sql328', 1, '2026-11-14 17:33:17'),
(296430000000000002, 'EMR_QC_REVIEW', '病历内涵复核', '规则质控命中或病历提交前的内涵复核：AI 先出问题清单，再由科室质控员确认整改。只提示不计分。', 1, 1, '{"nodes":["START","AI_CHECK","REVIEW","END"]}', 'sql328', 1, '2026-11-14 17:33:17', 'sql328', 1, '2026-11-14 17:33:17'),
(296430000000000003, 'PURCHASE_ORDER', '采购订单审批', '药品、耗材、设备采购订单的审批：科室审批（科主任）→ 金额 5 万以上加院领导。审批动作在统一待办处理。', 1, 1, '{"nodes":["START","APPROVE_DEPT","GW_AMOUNT","APPROVE_VP","END"]}', 'sql495', 1, '2026-12-14 10:17:36', 'sql495', 1, '2026-12-14 10:17:36'),
(296430000000000004, 'DRUG_INBOUND', '药品入库审核', '药品入库单生成后由药学侧复核（药剂师 / 临床药师或签），审核通过才允许入库。审批动作在统一待办处理。', 1, 1, '{"nodes":["START","APPROVE_PHARMACIST","END"]}', 'sql500', 1, '2026-12-16 16:13:36', 'sql500', 1, '2026-12-16 16:13:36'),
(296430000000000005, 'REFUND_APPLY', '退费申请审批', '收费员发起退费后由收费处复核（role 10015 或签）→ 财务科负责人审批（role 10058）→ 结束。退费不到院领导，审批动作在统一待办处理。', 1, 1, '{"nodes":["START","APPROVE_CASHIER","APPROVE_FINANCE","END"]}', 'sql502', 1, '2026-12-16 22:38:39', 'sql580', 1, '2026-12-18 12:48:26'),
(296430000000000006, 'ARCHIVE_BORROW', '病案借阅复印审批', '借阅/复印申请提交后由病案质控员复核（role 10026 或签），通过后借阅单转已借出、复印单转已复印。审批动作在统一待办处理。', 1, 1, '{"nodes":["START","APPROVE_ARCHIVIST","END"]}', 'sql504', 1, '2026-12-17 10:07:55', 'sql504', 1, '2026-12-17 10:07:55'),
(296430000000000007, 'CHECKUP_PACKAGE_PRICE', '体检套餐定价审批', '体检套餐定价审核：财务科负责人初审（role:10058）→ 分档网关（新套餐 或 让利额>2000 元加院领导 role:10029）→ 结束。审批动作在统一待办处理。', 1, 1, '{"nodes":["START","APPROVE_PRICE","GW_CHANGE","APPROVE_VP","END"]}', 'sql559', 1, '2026-12-17 17:23:37', 'sql579', 1, '2026-12-18 12:40:00'),
(296430000000000008, 'PRICE_CHANGE_APPROVAL', '价格调整审批', '调价单审核：财务科负责人初审（role:10058）→ 分档网关（审批层级>1 加院领导 role:10029）→ 结束。审批动作在统一待办处理。', 1, 1, '{"nodes":["START","APPROVE_FINANCE","GW_LEVEL","APPROVE_VP","END"]}', 'sql561', 1, '2026-12-17 19:47:52', 'sql561', 1, '2026-12-17 19:47:52'),
(296430000000000009, 'DEVICE_RENTAL', '设备租借审批', '临床科室提交设备借用申请后由设备科审批（role 10049 设备与供应室管理员或签），通过进入待发放、驳回进入已驳回。审批动作在统一待办处理。', 1, 1, '{"nodes":["START","APPROVE_EQUIP","END"]}', 'sql570', 1, '2026-12-17 22:22:12', 'sql570', 1, '2026-12-17 22:22:12'),
(296430000000000010, 'PRICE_FILING_REVIEW', '市场调节价备案复核', '物价员登记备案件后提交复核，由财务科负责人（role 10058）核对成本测算能否支撑备案价、是否低于成本销售；通过后物价员才可对外公示，驳回则退回重新提交。审批动作在统一待办处理。', 1, 1, '{"nodes":["START","APPROVE_FILING_FINANCE","END"]}', 'admin', NULL, '2026-12-18 16:16:23', 'admin', NULL, '2026-12-18 16:16:23');
COMMIT;
