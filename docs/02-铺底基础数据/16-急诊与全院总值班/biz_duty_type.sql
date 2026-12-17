-- biz_duty_type  铺底数据：4 行（按主键序 自 dev 库 2026-12-04 导出）
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;
START TRANSACTION;
INSERT INTO `biz_duty_type` (`id`, `type_code`, `type_name`, `manage_dept_id`, `manage_dept_name`, `required_staff_type`, `required_roles`, `leader_layer`, `sort_no`, `status`, `remark`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `create_by_id`, `update_by_id`)
VALUES
(896750000000000001, 'MEDICAL', '医疗总值班', 19580077, '医务科', 1, '27', 1, 1, 1, '临床、医技科室科主任担任，医务科按月排班', 'admin', '2026-11-16 11:07:31', 'admin', '2026-11-16 11:07:31', 0, 1, 1),
(896750000000000002, 'NURSING', '护理总值班', 19580078, '护理部', 2, '10,29,30', 1, 2, 1, '护士长、科护士长、护理部主任轮流承担，护理部按月排班', 'admin', '2026-11-16 11:07:31', 'admin', '2026-11-16 11:07:31', 0, 1, 1),
(896750000000000003, 'ADMIN', '行政总值班', 19580076, '院办', 6, '18,23,25,26,36', 1, 3, 1, '院领导、职能科室负责人与行政人员担任，院办按月排班并全院公开', 'admin', '2026-11-16 11:07:31', 'admin', '2026-11-16 11:07:31', 0, 1, 1),
(896750000000000004, 'LEADER', '院领导带班', 19580076, '院办', 6, '18', 0, 4, 1, '院级领导二线带班，院办随同月度值班表一并排', 'admin', '2026-11-16 11:07:31', 'admin', '2026-11-16 11:07:31', 0, 1, 1);
COMMIT;
