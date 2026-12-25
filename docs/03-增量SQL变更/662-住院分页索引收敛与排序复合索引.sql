-- =============================================================
-- 662 住院分页索引收敛与排序复合索引
--
-- 背景：BizAdmissionMapper.selectInpatientPage 按状态/科室/病区/主管医生筛选，
--       并固定 ORDER BY admit_status DESC, admit_time DESC。
--       应用慢 SQL 拦截器记录到 639ms；当前表仅数千行，单次抖动不代表必须堆索引，
--       但索引结构存在重复索引与“只有状态列、接不上排序”的问题。
--
-- 依据（performance_schema.table_io_waits_summary_by_index_usage，约 27h）：
--   idx_adm_status 读事件约 1.46 亿，仅 admit_status 单列，状态筛选后仍需排序；
--   idx_adm_patient 与 idx_patient_id 完全重复，启动后使用量 0；
--   idx_adm_bed 与 idx_bed_id 完全重复，启动后使用量 0；
--   科室子树（dept_id IN）和主管医生（admit_doctor_id）是住院列表两条服务端收口路径，
--   原表没有对应联合索引。
--
-- 改动：
--   1. 删除两个重复索引；
--   2. idx_adm_status 升级为 (admit_status, admit_time)，最左前缀仍覆盖原状态查询；
--   3. 新增科室、主管医生两条“等值过滤 + 状态 + 时间排序”联合索引。
--
-- 不处理：病区路径已有 idx_admit_ward_level；患者姓名前导通配 LIKE 无法用普通 BTree
--         索引消除，当前数据量不引入全文索引。
--
-- 回滚：
--   ALTER TABLE `biz_admission`
--     ADD KEY `idx_adm_status` (`admit_status`),
--     ADD KEY `idx_adm_patient` (`patient_id`),
--     ADD KEY `idx_adm_bed` (`bed_id`),
--     DROP INDEX `idx_adm_status_time`,
--     DROP INDEX `idx_adm_dept_status_time`,
--     DROP INDEX `idx_adm_doctor_status_time`;
-- =============================================================
SET NAMES utf8mb4;

ALTER TABLE `biz_admission`
    DROP INDEX `idx_adm_patient`,
    DROP INDEX `idx_adm_bed`,
    DROP INDEX `idx_adm_status`,
    ADD KEY `idx_adm_status_time` (`admit_status`, `admit_time`),
    ADD KEY `idx_adm_dept_status_time` (`dept_id`, `admit_status`, `admit_time`),
    ADD KEY `idx_adm_doctor_status_time` (`admit_doctor_id`, `admit_status`, `admit_time`),
    ALGORITHM = INPLACE, LOCK = NONE;
