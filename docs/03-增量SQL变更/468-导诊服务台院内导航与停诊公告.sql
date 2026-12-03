-- 468 导诊服务台补充：院内位置指引 + 今日停诊公告（2026-12-03）
-- 依据《110-前台导诊真实职责与系统功能清单》P6-7：
--   导诊要回答“CT 室在哪、收费窗口在哪、某医生今天停诊没有”，
--   位置指引由导诊台维护（导诊最清楚怎么走），停诊公告只读（发布权在门诊办公室/排班审核）。
-- id 段：菜单 29663；授权 92100000000000468xx；种子位置 9210000000000046810~685。

SET NAMES utf8mb4;

-- ---------------------------------------------------------------
-- 1) 院内位置指引
-- ---------------------------------------------------------------
CREATE TABLE IF NOT EXISTS biz_frontdesk_location (
  id                BIGINT       NOT NULL COMMENT '主键',
  location_name     VARCHAR(100) NOT NULL COMMENT '地点名称',
  location_alias    VARCHAR(200) DEFAULT NULL COMMENT '速查别名/关键字（逗号分隔）',
  location_type     TINYINT      NOT NULL COMMENT '位置类别（1-临床科室 2-检查/检验 3-收费/服务窗口 4-药房 5-病区 6-其他）',
  building          VARCHAR(50)  DEFAULT NULL COMMENT '楼栋',
  floor             VARCHAR(20)  DEFAULT NULL COMMENT '楼层',
  room_no           VARCHAR(50)  DEFAULT NULL COMMENT '房间号/窗口号',
  route_tip         VARCHAR(500) DEFAULT NULL COMMENT '路线指引',
  service_time      VARCHAR(100) DEFAULT NULL COMMENT '服务时间',
  status            TINYINT      NOT NULL DEFAULT 1 COMMENT '状态（1-启用 0-停用）',
  sort_no           INT          NOT NULL DEFAULT 0 COMMENT '排序号',
  remark            VARCHAR(500) DEFAULT NULL COMMENT '备注',
  del_flag          TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除（0-未删除 1-已删除）',
  create_by         VARCHAR(64)  DEFAULT NULL COMMENT '创建人',
  create_time       DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by         VARCHAR(64)  DEFAULT NULL COMMENT '更新人',
  update_time       DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  create_by_id      BIGINT       DEFAULT 0 COMMENT '创建人ID',
  update_by_id      BIGINT       DEFAULT 0 COMMENT '更新人ID',
  PRIMARY KEY (id),
  KEY idx_location_type (location_type, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='院内位置指引（导诊问路速查）';

-- ---------------------------------------------------------------
-- 2) 菜单：院内导航-维护（按钮，挂导诊服务台）
-- ---------------------------------------------------------------
INSERT INTO sys_menu (id, menu_name, parent_id, path, component, permission, menu_type, icon, sort_order, del_flag, create_by, create_time)
SELECT 29663, '院内导航-维护', 29657, NULL, NULL, 'frontdesk:location:edit', 3, NULL, 5, 0, 'sql468', NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 29663 OR permission = 'frontdesk:location:edit');

UPDATE sys_menu SET status = 1, is_visible = 1, is_frame = 0, is_cache = 0 WHERE id = 29663;

-- ---------------------------------------------------------------
-- 3) role7 授权
-- ---------------------------------------------------------------
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000046801, 7, 29663, 'sql468', 'sql468' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 7 AND x.menu_id = 29663);

-- ---------------------------------------------------------------
-- 4) 种子位置（可按本院实际改；id 段本文件专属）
-- ---------------------------------------------------------------
INSERT INTO biz_frontdesk_location (id, location_name, location_alias, location_type, building, floor, room_no, route_tip, service_time, status, sort_no, del_flag, create_by, create_time)
SELECT 9210000000000046810, '门诊收费窗口', '收费,交费,挂号收费,窗口', 3, '门诊楼', '1F', '1-4 号窗口', '进门诊大厅右手边，导诊台旁', '08:00-12:00 14:30-17:30', 1, 1, 0, 'sql468', NOW()
WHERE NOT EXISTS (SELECT 1 FROM biz_frontdesk_location WHERE id = 9210000000000046810);

INSERT INTO biz_frontdesk_location (id, location_name, location_alias, location_type, building, floor, room_no, route_tip, service_time, status, sort_no, del_flag, create_by, create_time)
SELECT 9210000000000046811, '门诊西药房', '药房,取药,西药', 4, '门诊楼', '1F', '药房窗口', '大厅直走到尽头左转，收费窗口后方', '08:00-17:30', 1, 2, 0, 'sql468', NOW()
WHERE NOT EXISTS (SELECT 1 FROM biz_frontdesk_location WHERE id = 9210000000000046811);

INSERT INTO biz_frontdesk_location (id, location_name, location_alias, location_type, building, floor, room_no, route_tip, service_time, status, sort_no, del_flag, create_by, create_time)
SELECT 9210000000000046812, '医学影像科（CT/磁共振）', 'CT,磁共振,MR,放射,影像,X光', 2, '医技楼', '2F', 'CT 室 201-203', '门诊大厅出门右转，沿连廊到医技楼，电梯上 2 楼', '08:00-12:00 14:30-17:30', 1, 3, 0, 'sql468', NOW()
WHERE NOT EXISTS (SELECT 1 FROM biz_frontdesk_location WHERE id = 9210000000000046812);

INSERT INTO biz_frontdesk_location (id, location_name, location_alias, location_type, building, floor, room_no, route_tip, service_time, status, sort_no, del_flag, create_by, create_time)
SELECT 9210000000000046813, '检验科（抽血/化验）', '抽血,化验,检验,血常规', 2, '医技楼', '1F', '采血室 105', '门诊大厅出门右转，连廊尽头左手边', '07:30-12:00 14:30-17:30', 1, 4, 0, 'sql468', NOW()
WHERE NOT EXISTS (SELECT 1 FROM biz_frontdesk_location WHERE id = 9210000000000046813);

INSERT INTO biz_frontdesk_location (id, location_name, location_alias, location_type, building, floor, room_no, route_tip, service_time, status, sort_no, del_flag, create_by, create_time)
SELECT 9210000000000046814, '内科门诊诊区', '内科,心内,呼吸,消化', 1, '门诊楼', '2F', '201-210 诊室', '大厅扶梯上 2 楼，出扶梯右转', '08:00-12:00 14:30-17:30', 1, 5, 0, 'sql468', NOW()
WHERE NOT EXISTS (SELECT 1 FROM biz_frontdesk_location WHERE id = 9210000000000046814);

INSERT INTO biz_frontdesk_location (id, location_name, location_alias, location_type, building, floor, room_no, route_tip, service_time, status, sort_no, del_flag, create_by, create_time)
SELECT 9210000000000046815, '住院部一楼护士站', '住院,病区,护士站,住院办理', 5, '住院楼', '1F', '护士站', '门诊大厅出门左转 50 米，住院楼大厅', '24 小时', 1, 6, 0, 'sql468', NOW()
WHERE NOT EXISTS (SELECT 1 FROM biz_frontdesk_location WHERE id = 9210000000000046815);

-- 清缓存：his:perm:role:10018（role7 前台导诊）

-- ---------------------------------------------------------------
-- 回滚
-- ---------------------------------------------------------------
-- DELETE FROM sys_role_menu WHERE id = 9210000000000046801;
-- DELETE FROM sys_menu WHERE id = 29663;
-- DROP TABLE IF EXISTS biz_frontdesk_location;
