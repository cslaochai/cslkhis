-- 696 CSSD 消毒供应菜单 IA 收口：医技医辅(400)下统一「消毒供应」菜单组
--
-- 背景（PM 复评，2026-12-25）：
--   693 初版把临床「我的器械包」挂门户(100)，但同脚本 ON DUPLICATE KEY UPDATE 在
--   重跑时把 parent/sort 改成了医技医辅(400)，文档仍写门户，实现与文档不一致；
--   且 903/2932/904/693 在 400 内平铺、命名不成组，住院护士站 303 又有内嵌页签，
--   看起来入口混乱。对标 WS 310.1 / T-WSJD 39 与主流 CSSD 厂商功能结构：
--   临床端（申领/签收/使用追溯）与供应端（回收/清洗/包装/灭菌/发放）是同一业务链的
--   两类岗位界面，统一在医技医辅下按流程成组；护士站页签保留为站内快捷，不占侧栏菜单。
--
-- 本脚本只做菜单命名/排序/父级兜底，不改权限码、不改 role_menu、不改路由组件：
--   400 内顺序：申领签收(693) → 供应作业(903) → 医废交接(904，相邻协同不冠 CSSD 前缀)
--              → 器械模板(2932，配置置后) → 检查/检验项目字典(404/405)
--   693 menu_key=portal.cssdMy 为历史稳定标识，即使迁入医技也不改名（无代码按此前缀路由）。
--
-- 幂等：按主键 UPDATE，可重复执行。
-- 生效：菜单树登录时加载，相关账号退出重登；本次无 role_menu 变更，无需清权限缓存。

SET NAMES utf8mb4;

-- 1) 临床端：申领/签收/本科室追溯（asset:cssd:apply；授权仍为 10014/10021/10042/10012，见 693）
UPDATE sys_menu
SET menu_name = '消毒供应-申领签收',
    parent_id = 400,
    sort_order = 9,
    update_by = 'sql696',
    update_time = NOW()
WHERE id = 8930000000000000693
  AND del_flag = 0;

-- 2) 供应室端：回收/清洗/包装/灭菌/发放流转（asset:cssd:list + edit；仅 10049/10012 见菜单）
UPDATE sys_menu
SET menu_name = '消毒供应-供应作业',
    parent_id = 400,
    sort_order = 10,
    update_by = 'sql696',
    update_time = NOW()
WHERE id = 903
  AND del_flag = 0;

-- 3) 医废交接：相邻感控协同业务，保持原名、仅紧随 CSSD 作业排序
UPDATE sys_menu
SET parent_id = 400,
    sort_order = 11,
    update_by = 'sql696',
    update_time = NOW()
WHERE id = 904
  AND del_flag = 0;

-- 4) 器械包模板：低频基础配置，置于业务操作之后
UPDATE sys_menu
SET menu_name = '消毒供应-器械模板',
    parent_id = 400,
    sort_order = 12,
    update_by = 'sql696',
    update_time = NOW()
WHERE id = 2932
  AND del_flag = 0;

-- 5) 检查/检验项目字典：医技域配置项顺延
UPDATE sys_menu
SET sort_order = 13,
    update_by = 'sql696',
    update_time = NOW()
WHERE id = 404
  AND del_flag = 0;

UPDATE sys_menu
SET sort_order = 14,
    update_by = 'sql696',
    update_time = NOW()
WHERE id = 405
  AND del_flag = 0;

-- 回滚（恢复 693 执行后、696 之前的库内顺序与名称；693 当时已在 400）：
-- UPDATE sys_menu SET menu_name='我的器械包',     parent_id=400, sort_order=14, update_by='rb696', update_time=NOW() WHERE id=8930000000000000693;
-- UPDATE sys_menu SET menu_name='消毒供应作业',   parent_id=400, sort_order=9,  update_by='rb696', update_time=NOW() WHERE id=903;
-- UPDATE sys_menu SET menu_name='医废交接',       parent_id=400, sort_order=11, update_by='rb696', update_time=NOW() WHERE id=904;
-- UPDATE sys_menu SET menu_name='器械包模板',     parent_id=400, sort_order=10, update_by='rb696', update_time=NOW() WHERE id=2932;
-- UPDATE sys_menu SET sort_order=12, update_by='rb696', update_time=NOW() WHERE id=404;
-- UPDATE sys_menu SET sort_order=13, update_by='rb696', update_time=NOW() WHERE id=405;
-- 若要完全回到 693 初版门户挂载：再执行
-- UPDATE sys_menu SET parent_id=100, sort_order=7 WHERE id=8930000000000000693;
