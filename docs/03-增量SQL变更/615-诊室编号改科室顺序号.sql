-- 诊室编号收口为「科室内部顺序号」：A01、A02、A03…
-- 旧口径是「上级编码链-序号」（10000103-01），一行 11 位，界面里既长又不像房间号；
-- 诊室是科室自己的物理房间，编号只需在科室内唯一，跨科室靠所属科室区分。
-- 关联只走 sys_clinic_room.id（SimRosterMapper 按 id 关联，无任何表按 code 引用），改 code 不影响业务。
UPDATE sys_clinic_room r
    JOIN (SELECT id,
                 CONCAT('A', LPAD(ROW_NUMBER() OVER (PARTITION BY dept_id ORDER BY code, id), 2, '0')) AS new_code
          FROM sys_clinic_room
          WHERE del_flag = 0) t ON t.id = r.id
SET r.code = t.new_code
WHERE r.del_flag = 0;

-- 列注释同步新口径（码值含义变了，注释必须跟着变）
ALTER TABLE sys_clinic_room
    MODIFY COLUMN `code` varchar(100) NOT NULL DEFAULT '' COMMENT '诊室编号（科室内部顺序号 A01、A02…）';
