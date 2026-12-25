-- =============================================================
-- 652 医师称谓规范化 + 管床关系维护分权 + 「我的未报」正名
--
-- 背景（三甲口径核对）：
--   1. sys_role 中主诊疗岗 10013 名为「医生」、急诊岗 10019 名为「急诊医生」，
--      其余卫生技术岗均为「XX医师」。岗位名称统一为「医师」。
--      注：「医生工作站/住院医生站」是行业通用产品名，菜单不改。
--   2. 主管医师/责任护士关系此前任意持 ipd:inpatient:edit 的医师、护士都能改。
--      应用层已分权：主管医师线仅科主任(10037)，责任护士线仅病区护士长(10021)，
--      本脚本只改名称，不改授权（两岗原本就持有 ipd:inpatient:edit）。
--   3. 菜单 2950「我的未报」实际是传染病报告卡应报未报自查，名称语义不清，
--      改为「传染病待报自查」；路由 path/menu_key/permission 均不变。
--
-- 幂等：按旧名称限定，重复执行 0 行。
-- 回滚：
--   UPDATE sys_role SET role_name='医生'     WHERE role_code='10013';
--   UPDATE sys_role SET role_name='急诊医生' WHERE role_code='10019';
--   UPDATE sys_menu SET menu_name='我的未报' WHERE id=2950;
-- =============================================================
SET NAMES utf8mb4;

UPDATE `sys_role`
SET `role_name` = '医师', `update_time` = NOW()
WHERE `role_code` = '10013' AND `role_name` = '医生';

UPDATE `sys_role`
SET `role_name` = '急诊医师', `update_time` = NOW()
WHERE `role_code` = '10019' AND `role_name` = '急诊医生';

UPDATE `sys_menu`
SET `menu_name` = '传染病待报自查',
    `remark`    = '医师自查本人传染病报告卡应报未报（后端强制本人，非全院台账）',
    `update_time` = NOW()
WHERE `id` = 2950 AND `menu_name` = '我的未报';
