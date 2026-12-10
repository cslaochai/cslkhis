-- 475-导诊院内导航改真数据与服务时间分上午下午.sql
-- 问题（用户 2026-12-10 指出）：
--   468 给 biz_frontdesk_location 塞的 6 条是「照着想象写的位置」，其中 5 条与科室主数据
--   sys_department.location 重复（门诊西药房 门诊楼1楼101、放射科 医技楼2楼、医学检验科 医技楼1楼101、
--   内科各诊区 门诊楼3楼3xx…）。同一家医院的地址存在两份，迟早说不到一起去 ——
--   医生结诊打印的「患者就诊引导单」取的就是 sys_department.location（EmrServiceImpl.deptLocationTexts）。
--
-- 改法：
--   1) 院内导航的主数据源换成 sys_department（97 个科室，95 个已维护位置），前端按科室名/位置/别名过滤；
--   2) biz_frontdesk_location 只留「科室主数据里没有的地点」：窗口、输液室、护士站、导诊台这类
--      物理点位不是科室，进不了 sys_department，只能现场维护。删除与科室重复的 4 条；
--   3) 服务时间拆成「上午 / 下午」两段（医院口径：上午 08:00-12:00、下午 14:30-17:30，中午休息），
--      原 service_time 单串既排不了序也判断不了「现在是否在服务」。
--
-- 验收：
--   SELECT location_name, am_start, am_end, pm_start, pm_end FROM biz_frontdesk_location WHERE del_flag=0;
--     → 只剩 4 条非科室点位，每条上下午都有值；
--   SELECT COUNT(*) FROM sys_department WHERE del_flag=0 AND location IS NOT NULL AND location<>'';  → 95

-- ---------------------------------------------------------------------------
-- 1) 服务时间拆段（新增 4 列，旧单串列删除——迁移值见第 4 步，删列前先回填）
-- ---------------------------------------------------------------------------
ALTER TABLE biz_frontdesk_location
    ADD COLUMN am_start VARCHAR(5)  DEFAULT NULL COMMENT '上午开诊（HH:mm）' AFTER route_tip,
    ADD COLUMN am_end   VARCHAR(5)  DEFAULT NULL COMMENT '上午结束（HH:mm）' AFTER am_start,
    ADD COLUMN pm_start VARCHAR(5)  DEFAULT NULL COMMENT '下午开诊（HH:mm）' AFTER am_end,
    ADD COLUMN pm_end   VARCHAR(5)  DEFAULT NULL COMMENT '下午结束（HH:mm）' AFTER pm_start;

-- ---------------------------------------------------------------------------
-- 2) 删掉与科室主数据重复的 4 条造数据（内科诊区 / 西药房 / CT / 检验抽血 —— 都由科室位置回答）
--    物理删：这 4 行是我造的种子，不是业务数据；留软删行会让「院内导航」出现查不到的幽灵条目。
-- ---------------------------------------------------------------------------
DELETE FROM biz_frontdesk_location
 WHERE id IN (9210000000000046811, 9210000000000046812, 9210000000000046813, 9210000000000046814);

-- ---------------------------------------------------------------------------
-- 3) 保留下来的非科室点位：改成真实口径的位置 + 上下午时间
-- ---------------------------------------------------------------------------
UPDATE biz_frontdesk_location
   SET building    = '门诊楼',
       floor       = '1F',
       room_no     = '大厅东侧 3-6 号窗口',
       route_tip   = '进门诊大厅后右转，沿导医标识直行约 20 米',
       am_start    = '08:00', am_end = '12:00',
       pm_start    = '14:30', pm_end = '17:30',
       remark      = '现场维护点位：收费处不是科室，不进 sys_department'
 WHERE id = 9210000000000046810;  -- 门诊收费窗口

UPDATE biz_frontdesk_location
   SET building    = '住院部',
       floor       = '1F',
       room_no     = '电梯厅对面',
       route_tip   = '住院部大厅左转，护士站 24 小时有人',
       am_start    = '00:00', am_end = '24:00',
       pm_start    = NULL,    pm_end = NULL,
       remark      = '24 小时点位：上午段放全天，下午段留空'
 WHERE id = 9210000000000046815;  -- 住院部一楼护士站

-- ---------------------------------------------------------------------------
-- 4) 补两个导诊台真会指路的点位（输液室、导诊台本身）
-- ---------------------------------------------------------------------------
INSERT INTO biz_frontdesk_location
    (id, location_name, location_alias, location_type, building, floor, room_no, route_tip,
     am_start, am_end, pm_start, pm_end, status, sort_no, remark, del_flag)
VALUES
    (9210000000000047501, '门诊输液室', '输液,打针,吊水,静脉输液', 6, '门诊楼', '2F', '201',
     '门诊大厅扶梯上二楼，出扶梯右转第一间', '08:00', '12:00', '14:30', '17:30', 1, 10,
     '现场维护点位：输液室不是科室', 0),
    (9210000000000047502, '导诊服务台', '导诊,问询,便民,轮椅,失物', 3, '门诊楼', '1F', '大厅中央',
     '进门诊大厅正对', '08:00', '12:00', '14:30', '17:30', 1, 20,
     '现场维护点位：导诊台自身位置', 0);

-- ---------------------------------------------------------------------------
-- 5) 删旧单串列（第 2~4 步已完成数据改写，不再需要它）
-- ---------------------------------------------------------------------------
ALTER TABLE biz_frontdesk_location DROP COLUMN service_time;

-- ---------------------------------------------------------------------------
-- 回滚（结构 + 数据一起回）
-- ---------------------------------------------------------------------------
-- ALTER TABLE biz_frontdesk_location
--     ADD COLUMN service_time VARCHAR(100) DEFAULT NULL COMMENT '服务时间' AFTER route_tip;
-- UPDATE biz_frontdesk_location SET service_time = CONCAT_WS(' ', CONCAT_WS('-', am_start, am_end), CONCAT_WS('-', pm_start, pm_end));
-- DELETE FROM biz_frontdesk_location WHERE id IN (9210000000000047501, 9210000000000047502);
-- ALTER TABLE biz_frontdesk_location
--     DROP COLUMN am_start, DROP COLUMN am_end, DROP COLUMN pm_start, DROP COLUMN pm_end;
-- -- 4 条造数据如需恢复，见 468-导诊服务台院内导航与停诊公告.sql 的种子段。

-- ---------------------------------------------------------------------------
-- 说明：科室位置由「系统管理 → 科室管理 → 地理位置」维护，改一处全系统生效
--      （引导单、院内导航、患者详情都读 sys_department.location）。
--      导诊台不再维护科室位置，只维护上面这类非科室点位。
-- ---------------------------------------------------------------------------
