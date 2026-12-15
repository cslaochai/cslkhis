-- 497 病历内涵复核流程审批人修正（role:DOCTOR → 病案质控员 10026）
--
-- 背景：EMR_QC_REVIEW 的 REVIEW 节点（科室质控员确认）permission_flag 写的是 role:DOCTOR。
--       引擎判的是 currentRole = sys_role.role_code（医生是 10013），全库没有 DOCTOR 这个码，
--       所以这条流程一旦被业务调用，待办永远分不出去，流程卡在节点上。
-- 依据：节点名「科室质控员确认」，对应角色 10026 病案质控员（dev 在职 6 人：康芳欣、王雨晶…）。
-- 回退：想改回科主任（10037）或换别人，直接在「流程定义 → 设计器 → 审批人」里点两下，不必动 SQL。

SET NAMES utf8mb4;

UPDATE `sys_flow_node`
SET `permission_flag` = 'role:10026'
WHERE `definition_id` = 296430000000000002
  AND `node_code` = 'REVIEW'
  AND `permission_flag` = 'role:DOCTOR';

-- 自检：应返回 1 行 role:10026
-- SELECT definition_id, node_code, node_name, permission_flag FROM sys_flow_node
--  WHERE definition_id = 296430000000000002;