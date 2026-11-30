-- =====================================================================
-- 441 设备科全院口径（数据范围·机器人去科室·台账科室ID回填）
--
-- 背景：
--   1) 39 设备与供应室管理员 data_scope=3（本部门），设备保障岗却只看得到
--      挂在"设备科"名下的设备：10 台机器人只出 RBT-02，CT/MR/彩超全空。
--      设备科是管理方不是使用方，全院可见应靠角色数据范围表达，不靠把设备挂到设备科。
--   2) 421 已定机器人 dept_id=NULL（全院共享车队，科室/楼层只是收发站点），
--      但 RBT-02 被回填成设备科，成了唯一"有科室"的车队行；查询按 dept 收口时反而只剩它。
--   3) sys_equipment.dept_id 90/101 为空，只有 dept_name 文本，台账侧按科室统计/维保归属拿不到 ID。
--
-- 口径：
--   * 设备档案 dept_id = 使用/安装科室；设备科不再作为资产归属写入。
--   * 共享车队（robot）无使用科室，查询按类型直取全量，不参与科室收口。
--   * 设备科看全院 = role 39 data_scope 1。
--
-- 执行后回查：
--   SELECT role_name, data_scope FROM sys_role WHERE role_code='10049';
--   SELECT device_no, dept_id FROM biz_iot_device WHERE device_type='robot' ORDER BY device_no;
--   SELECT COUNT(*) total, SUM(dept_id IS NULL) nullCnt FROM sys_equipment WHERE del_flag=0;
-- 执行完清权限缓存：workspace/_redis_del_perm.mjs（his:perm:role:*、his:user:identity:*）
-- =====================================================================
USE `hn_biz_his`;

-- ---------- 一、设备科改全院数据范围 ----------
UPDATE sys_role
SET data_scope = 1, update_by = 'admin', update_time = NOW()
WHERE role_code = '10049' AND del_flag = 0;

-- ---------- 二、共享车队去科室归属 ----------
UPDATE biz_iot_device
SET dept_id = NULL, update_by = 'admin', update_time = NOW()
WHERE device_type = 'robot' AND del_flag = 0 AND dept_id IS NOT NULL;

-- ---------- 三、台账科室 ID 回填 ----------
-- 3.1 先认物联网档案：CT/MR/DR/超声等接入设备已有使用科室
UPDATE sys_equipment e
    JOIN biz_iot_device d ON d.equipment_id = e.id AND d.dept_id IS NOT NULL AND d.del_flag = 0
SET e.dept_id = d.dept_id, e.update_time = NOW()
WHERE e.del_flag = 0 AND e.dept_id IS NULL AND e.dept_name <> '设备科';

-- 3.2 再按科室名精确匹配组织树（设备科是管理方，不作为使用科室回填）
UPDATE sys_equipment e
    JOIN sys_department d ON d.dept_name = e.dept_name AND d.del_flag = 0
SET e.dept_id = d.id, e.update_time = NOW()
WHERE e.del_flag = 0 AND e.dept_id IS NULL AND e.dept_name <> '设备科';

-- 3.3 台账旧简称 → 组织树正式名称（一对一无歧义的 5 组）
UPDATE sys_equipment SET dept_id = 19580035, update_time = NOW()
WHERE del_flag = 0 AND dept_id IS NULL AND dept_name = '检验科';      -- 医学检验科
UPDATE sys_equipment SET dept_id = 19580050, update_time = NOW()
WHERE del_flag = 0 AND dept_id IS NULL AND dept_name = 'ICU';         -- 重症医学科(ICU)
UPDATE sys_equipment SET dept_id = 19580041, update_time = NOW()
WHERE del_flag = 0 AND dept_id IS NULL AND dept_name = '康复科';      -- 康复医学科
UPDATE sys_equipment SET dept_id = 19580003, update_time = NOW()
WHERE del_flag = 0 AND dept_id IS NULL AND dept_name = '呼吸科';      -- 呼吸内科
UPDATE sys_equipment SET dept_id = 19580037, update_time = NOW()
WHERE del_flag = 0 AND dept_id IS NULL AND dept_name = '超声科';      -- 超声医学科

-- 3.4 未回填（需人工确认，当前保持 NULL，不猜）：
--   手术室 14 台（组织树无手术室节点）、血透室 2、介入科 1、急诊科 1（有内科/外科/儿科三个分支）、
--   心电图室 1、高压氧室 1、中医科 1、门诊大厅 1
