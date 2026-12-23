-- 648-心血管内科补两间诊室（号满扩容）
-- 背景：门诊输液站改处方驱动后，仿真链路（建档→挂号→开方→输液站接单）依赖 19580005 心血管内科有可用号源。
--       一日班次被跑满（10 班 × total=20 全部 used）后无法挂号，而 HIS 加号受 OpdSourceQuota.PER_SHIFT_MAX=20
--       硬卡（totalSource + addNum ≤ 20），满班无法靠加号解决，只能加开诊次，且一间诊室同一时段只允许一名出诊医师。
--       故补两间诊室供加开诊次使用。
-- 幂等：id 固定，重复执行报 Duplicate entry 即为已存在，无需重跑。

INSERT INTO sys_clinic_room
(id, name, queue_prefix, code, location, dept_id, status, remark, create_by, create_time, update_by, update_time, del_flag, create_by_id, update_by_id)
VALUES
(8610000000000000201, '心血管内科五诊室', 'C', 'A05', '门诊楼3楼303', 19580005, 1, '号满扩容补建（648）', 'admin', '2026-12-23 11:00:00', 'admin', '2026-12-23 11:00:00', 0, 1, 1),
(8610000000000000202, '心血管内科六诊室', 'C', 'A06', '门诊楼3楼303', 19580005, 1, '号满扩容补建（648）', 'admin', '2026-12-23 11:00:00', 'admin', '2026-12-23 11:00:00', 0, 1, 1);
