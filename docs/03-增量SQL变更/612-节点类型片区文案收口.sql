-- 612 节点类型文案收口：管理片区 → 片区
-- 背景：node_type=1 在界面上被叫「管理片区」，但它在系统里只做组织归集与护理审核权落点
--       （DeptNodeTypeEnum.AREA 的 javadoc 早就写明「不是可排班、可收治的科室」）。
--       下拉框与树节点后缀上「管理片区」四个字比「片区」多一个词，落库口径却是同一个码值 1，
--       两侧措辞不一致时最容易读成「片区之上还有一层管理片区」。
-- 同步三处：DeptNodeTypeEnum.AREA 的 label（"片区"）、前端 DEPT_NODE_TYPE_OPTIONS/后缀、
--       本列 COMMENT。码值不变（1），只改文案，不动任何业务数据。
-- 影响：患者360 科室 tag、诊疗科目树、CSSD 追溯详情里 nodeTypeText 的显字一并对齐。

ALTER TABLE sys_department
    MODIFY COLUMN `node_type` varchar(2) NOT NULL DEFAULT '2'
        COMMENT '节点类型（0-医疗机构 1-片区 2-临床科室 3-医技科室 4-药剂科室 5-行政后勤 6-医疗辅助 7-其他）';
