-- ============================================================================
-- 700-专科模块字典（his_specialty_module）
--
-- 用途：菜单「所属专科模块」下拉、科室「已开通专科模块」多选的码值来源。
--      只在 sys_dict_data 里加**已经有页面**的码；页面没做出来之前不建空码
--      （产科分娩、口腔牙位图、眼科验光、耳鼻喉听力等，等页面落地再加）。
--
-- 幂等：INSERT IGNORE（主键兜底），重跑 0 行。
-- ============================================================================

INSERT IGNORE INTO sys_dict_type
  (id, dict_type, dict_name, status, create_by, create_time, update_by, update_time, del_flag, dict_source, create_by_id, update_by_id)
VALUES
  (880000000000000100, 'his_specialty_module', '专科模块', 1, 'sql700', NOW(), 'sql700', NOW(), 0, 1, 1, 1);

INSERT IGNORE INTO sys_dict_data
  (id, dict_type, dict_label, dict_value, dict_sort, list_class, is_default, status,
   create_by, create_time, update_by, update_time, del_flag, dict_source, create_by_id, update_by_id)
VALUES
  (9223122300000007641, 'his_specialty_module', 'ICU 专科监护', 'icu',        1, 'primary', 0, 1, 'sql700', NOW(), 'sql700', NOW(), 0, 1, 1, 1),
  (9223122300000007642, 'his_specialty_module', '内镜检查',     'endoscopy',  2, 'success', 0, 1, 'sql700', NOW(), 'sql700', NOW(), 0, 1, 1, 1),
  (9223122300000007643, 'his_specialty_module', '麻醉记录',     'anesthesia', 3, 'warning', 0, 1, 'sql700', NOW(), 'sql700', NOW(), 0, 1, 1, 1);
