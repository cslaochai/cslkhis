-- ============================================================================
-- 517-麻醉科岗位扩容与账号开通（麻醉医师 30 人 / 麻醉护士 8 人）
--
-- 问题（2026-12-15 核查）：
--   sys_operation_room 20 间手术室，能进麻醉工作站的「麻醉医师」只有 4 人——其中 3 人靠
--   「医生 × 麻醉科」主岗 + 「麻醉医师 × 麻醉科」兼岗拼出第二身份，1 人（袁凤芝）是 ICU 医生跨科兼岗；
--   而麻醉科在编 29 名医生里 26 人连 sys_user 账号都没有。手术申请单 564 条实际署名了 20 多位
--   麻醉医师，其中 20 人在岗位表里查无此人（排期数据与岗位数据脱节）；322 张术前访视单 315 张
--   全署名袁凤芝一人。
--
-- 处置：
--   1) 刘桂凤/江夏静/陈贵：删「麻醉医师」兼岗行，主岗 role_id 2→31（麻醉医师 × 麻醉科），一人一岗。
--   2) 26 名麻醉科医生开通账号 + 「麻醉医师 × 麻醉科」主岗（第一批 17 + 第二批 9）。
--   3) 7 名麻醉护士开通账号 + 「护士 × 麻醉科」主岗。
--   4) 袁凤芝跨科兼岗保留（她是 315 张访视单的署名医师），删掉失效残留的「医生×麻醉科」行并补生效日。
--   5) 手术排期署名治理：护士/串名被署进 anesthetist 栏的台次交回真麻醉医师，护士落到巡回护士栏。
--   6) 访视单署名按对应手术申请的实际麻醉医师对齐。
--
-- 口径：账号密码统一 123456（与全部演示账号同一 bcrypt hash）；一人一行 is_primary=1；
--       麻醉医师 role 31（data_scope=1 全院）、护士 role 3、科室麻醉科 19580039。
-- 幂等：账号按 user_name、岗位按 (employee_id, role_id, dept_id)、排期按「署名不在麻醉医师池内」判重。
-- 执行后：node workspace/_flush_identity_cache.mjs（清 his:user:identity:* 与 his:perm:role:*）
-- ============================================================================
SET NAMES utf8mb4;

-- 1) 三位医生：先删兼岗行，再把主岗改成麻醉医师（顺序不可颠倒，否则撞 uk_emp_role_dept_date）
DELETE FROM `sys_employee_post` WHERE `id` IN (8926102620000000151, 8926102620000000152, 8926102620000000153);
UPDATE `sys_employee_post` SET `role_id` = 31, `update_by` = 'admin', `update_time` = now()
 WHERE `id` IN (897002348, 897002349, 897002350) AND `role_id` = 2;

-- 2) 袁凤芝：先删失效的「医生×麻醉科」残留行，兼岗行补生效日
DELETE FROM `sys_employee_post` WHERE `id` = 897002347 AND `employee_id` = 897001347 AND `expire_date` IS NOT NULL;
UPDATE `sys_employee_post` SET `effective_date` = '2024-01-01', `update_by` = 'admin', `update_time` = now()
 WHERE `id` = 8926102620000000150 AND `effective_date` IS NULL;

-- 3) 26 名麻醉医师账号（含排期里已署名的 25 人）+ 7 名麻醉护士账号

INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'guchengze', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '顾承泽', 897001470, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'guchengze');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'shenwenting', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '沈文婷', 897001471, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'shenwenting');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'jiangliqun', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '蒋立群', 897001472, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'jiangliqun');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'zoudehai', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '邹德海', 897001475, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'zoudehai');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'ruanlijun', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '阮丽君', 897001474, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'ruanlijun');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'taosiyuan', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '陶思远', 897001460, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'taosiyuan');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'gongxiaohai', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '龚晓海', 897001473, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'gongxiaohai');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'wansiqi', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '万思齐', 897001484, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'wansiqi');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'lujianing', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '卢佳宁', 897001461, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'lujianing');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'heqiming', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '何启明', 897001463, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'heqiming');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'shiyutong', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '石雨桐', 897001462, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'shiyutong');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'yanzijian', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '颜子健', 897001476, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'yanzijian');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'haowei', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '郝伟', 897001479, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'haowei');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'shajing', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '沙婧', 897001480, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'shajing');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'ouyangjing', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '欧阳静', 897001478, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'ouyangjing');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'bailu', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '白露', 897001477, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'bailu');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'zhaiming', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '翟明', 897001481, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'zhaiming');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'tangwanqing', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '唐婉清', 897001482, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'tangwanqing');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'fuzhengyang', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '傅正阳', 897001483, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'fuzhengyang');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'miaoyuqing', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '苗雨青', 897001485, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'miaoyuqing');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'zuowenbo', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '左文博', 897001486, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'zuowenbo');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'longjiahao', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '龙嘉豪', 897001487, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'longjiahao');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'kexin', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '柯欣', 897001488, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'kexin');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'lejiayi', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '乐嘉懿', 897001489, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'lejiayi');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'yuanbo', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '苑博', 897001490, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'yuanbo');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'huaxin', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '花鑫', 897001491, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'huaxin');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'shangyaqi', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '商雅琪', 897001498, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'shangyaqi');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'quxiaoman', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '屈小满', 897001497, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'quxiaoman');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'ximengqi', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '席梦琪', 897001494, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'ximengqi');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'yingcaixia', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '应彩霞', 897001495, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'yingcaixia');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'quwanru', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '曲婉如', 897001492, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'quwanru');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'biwenli', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '毕文丽', 897001496, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'biwenli');
INSERT INTO `sys_user` (`id`,`user_name`,`password`,`real_name`,`emp_id`,`user_type`,`status`,`create_by`,`create_time`,`update_by`,`update_time`,`del_flag`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 'zhenzhen', '$2a$10$wnMHh1IGlx.hjaj6A97Ose7POcAJv4osIBPjvtkrgf1QCS.FLT1ca', '甄珍', 897001493, 1, 1, 'admin', now(), 'admin', now(), 0, 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_user` WHERE `user_name` = 'zhenzhen');

-- 4) 岗位：26 名医师「麻醉医师×麻醉科」主岗、7 名护士「护士×麻醉科」主岗

INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 897001470, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001470 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 897001471, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001471 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 897001472, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001472 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 897001475, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001475 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 897001474, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001474 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 897001460, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001460 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 897001473, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001473 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 897001484, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001484 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 897001461, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001461 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 897001463, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001463 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 897001462, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001462 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 897001476, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001476 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 897001479, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001479 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 897001480, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001480 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 897001478, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001478 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 897001477, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001477 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 897001481, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001481 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000094000, 897001482, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001482 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000094000, 897001483, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001483 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000094000, 897001485, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001485 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000094000, 897001486, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001486 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000094000, 897001487, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001487 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000094000, 897001488, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001488 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000094000, 897001489, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001489 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000094000, 897001490, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001490 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000094000, 897001491, 31, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001491 AND `role_id` = 31 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 897001498, 3, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001498 AND `role_id` = 3 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 897001497, 3, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001497 AND `role_id` = 3 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 897001494, 3, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001494 AND `role_id` = 3 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 897001495, 3, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001495 AND `role_id` = 3 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 897001492, 3, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001492 AND `role_id` = 3 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 897001496, 3, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001496 AND `role_id` = 3 AND `dept_id` = 19580039);
INSERT INTO `sys_employee_post` (`id`,`employee_id`,`role_id`,`dept_id`,`is_primary`,`effective_date`,`create_by`,`create_time`,`update_by`,`update_time`,`create_by_id`,`update_by_id`)
SELECT 8999000000000093000, 897001493, 3, 19580039, 1, '2026-12-15', 'admin', now(), 'admin', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 897001493 AND `role_id` = 3 AND `dept_id` = 19580039);

-- 5) 手术排期署名纠错（两类写错的值，不需要判重，重复执行结果一致）
--    「袁和玉」的 employee_id 就是袁凤芝 → 名字改回袁凤芝
UPDATE `biz_operation_apply` SET `anesthetist_name` = '袁凤芝', `update_by` = 'admin', `update_time` = now()
 WHERE `anesthetist_id` = 897001347 AND `anesthetist_name` <> '袁凤芝';
--    手术间存了英文码「OR-3」，与「3号手术间」并存 → 归到中文名
UPDATE `biz_operation_apply` SET `operation_room` = '3号手术间', `update_by` = 'admin', `update_time` = now()
 WHERE `operation_room` = 'OR-3';

-- 6) 护士被署进 anesthetist（麻醉医师）栏的台次 → 落到本表自带的 circulating_nurse（巡回护士）栏
--    本表另有 scrub_nurse（洗手护士）；护士不该出现在麻醉医师栏
UPDATE `biz_operation_apply`
   SET `circulating_nurse_id` = COALESCE(`circulating_nurse_id`, `anesthetist_id`),
       `circulating_nurse_name` = COALESCE(`circulating_nurse_name`, `anesthetist_name`),
       `update_by` = 'admin', `update_time` = now()
 WHERE `anesthetist_id` IN (897001492, 897001493, 897001494, 897001495, 897001496, 897001351);

-- 7) 麻醉医师栏里不是「持麻醉医师岗的人」的台次（上面落位的护士、串名的 9302、其它脏值）
--    → 按台数最少优先，轮转分给麻醉医师池。夹具账号 8900000000000040001（医生甲）不动。
DROP TEMPORARY TABLE IF EXISTS `t_anes`;
CREATE TEMPORARY TABLE `t_anes` AS
SELECT p.employee_id AS id, e.emp_name AS nm,
       ROW_NUMBER() OVER (ORDER BY (SELECT COUNT(*) FROM `biz_operation_apply` a WHERE a.anesthetist_id = p.employee_id),
                          p.employee_id) AS rn,
       COUNT(*) OVER () AS cnt
  FROM `sys_employee_post` p JOIN `sys_employee` e ON e.id = p.employee_id
 WHERE p.role_id = 31 AND p.dept_id = 19580039 AND e.emp_type = 1 AND e.del_flag = 0;

-- MySQL 不允许同一条语句里两次打开同一张临时表，池子人数先落到变量
SET @anes_cnt = (SELECT cnt FROM `t_anes` LIMIT 1);

DROP TEMPORARY TABLE IF EXISTS `t_fix`;
CREATE TEMPORARY TABLE `t_fix` AS
SELECT a.id, ROW_NUMBER() OVER (ORDER BY a.planned_start_time, a.id) AS rn
  FROM `biz_operation_apply` a
 WHERE a.anesthetist_id IS NOT NULL
   AND a.anesthetist_id <> 8900000000000040001
   AND NOT EXISTS (SELECT 1 FROM `t_anes` t WHERE t.id = a.anesthetist_id);

UPDATE `biz_operation_apply` a
  JOIN `t_fix` f ON f.id = a.id
  JOIN `t_anes` t ON t.rn = MOD(f.rn - 1, @anes_cnt) + 1
   SET a.anesthetist_id = t.id, a.anesthetist_name = t.nm,
       a.update_by = 'admin', a.update_time = now();

DROP TEMPORARY TABLE IF EXISTS `t_fix`;
DROP TEMPORARY TABLE IF EXISTS `t_anes`;

-- 8) 访视单署名按对应手术申请的实际麻醉医师对齐（原来是 315 张全署名袁凤芝，与排期脱节）
UPDATE `biz_anesthesia_visit` v
  JOIN `biz_operation_apply` a ON a.id = v.apply_id
   SET v.visit_doctor_id = a.anesthetist_id,
       v.visit_doctor_name = a.anesthetist_name,
       v.update_by = 'admin', v.update_time = now()
 WHERE a.anesthetist_id IS NOT NULL AND a.anesthetist_name IS NOT NULL
   AND (v.visit_doctor_id IS NULL OR v.visit_doctor_id <> a.anesthetist_id);

-- 回查（期望：麻醉医师 30 / 护士 8 / 手术室护士 3；访视署名分散到 30 人）
-- SELECT r.role_name, COUNT(*) FROM sys_employee_post p JOIN sys_role r ON r.id = p.role_id
--  WHERE p.dept_id = 19580039 GROUP BY r.role_name;
-- SELECT visit_doctor_name, COUNT(*) FROM biz_anesthesia_visit GROUP BY visit_doctor_id, visit_doctor_name;
