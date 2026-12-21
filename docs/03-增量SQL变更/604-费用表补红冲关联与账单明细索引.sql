-- 604 费用表补两条「单据维度」索引：红冲关联 orig_fee_id + 账单明细 bill_id
--
-- ============================ 一、症状 ============================
--   点「挂号预约」首屏要等十几分钟，日志里清一色是同一条 UPDATE 各花 11 秒：
--     UPDATE biz_fee_record SET fee_status=? WHERE del_flag=0 AND (orig_fee_id = ?)
--   同库同表实测（2026-12-21 10:20，连续三次，非偶发抖动）：
--     按 orig_fee_id 更新        11 304 ms / 11 556 ms / 12 319 ms
--     同一行按主键更新                3 ms
--   执行计划：type=ALL, key=NULL, rows=228 922 —— 全表扫，索引根本没参与。
--
-- ======================= 二、为什么这两条索引必须补 =======================
--   biz_fee_record 上 12 条索引，没有一条能以 orig_fee_id 为入口，
--   也没有一条能以 bill_id 单独为入口（602 删掉的 idx_fee_settle 是 (fee_status, bill_id)，
--   fee_status 选择性过低、又不在查询条件里，本来就进不去）。而这两列是「按单据找明细」的唯一入口：
--     orig_fee_id  红冲/退费联动。退号联动退费、日终结转逐张作废待支付账单，
--                  每一次都先用它定位「原记账行」，再插一条负数行。
--     bill_id      账单明细回读。取消结算前后各取一遍整张单的行（log 里 572 ms / 594 ms 那条 selectList）。
--   两者都是「一行单据 → 若干明细行」的等值查找，天然该走索引。
--
--   ⚠ 与 602 的口径差异（602 说「bill_id 在 biz_fee_record 上无人查询」）：
--     602 看的是聚合报表路径，属实；但收费域的「红冲 / 取消结算 / 整单撤销」是按 bill_id 取明细的，
--     这条路径当时没统计进来。本次以实测为准补回，602 的聚合索引一条不动。
--
-- ================== 三、为什么 11 秒不是「扫得慢」而是「读不到」 ==================
--   InnoDB 缓冲池只有 128 MB（默认值，全库共享）；biz_fee_record 单表 88 MB 数据 + 99 MB 索引，
--   再叠加 sys_oper_log / sys_field_change_log 的持续写入，这张表永远挤不进内存。
--   所以每一次全表扫都是磁盘顺序+随机读，22.9 万行稳定 11 秒，且重复执行不会变快（已实测三连）。
--   索引补齐后是单行定位，与缓冲池大小无关。
--
-- ============================== 四、执行 ==============================
--   1. 两条都是窄索引、单列等值查找，ALGORITHM=INPLACE / LOCK=NONE，仿真写库期间可直接跑。
--   2. 建索引耗时随写负载波动（本表 22.9 万行，正常几秒）；建完先 ANALYZE TABLE。
--   3. 本脚本不可重复执行；执行前确认 information_schema.STATISTICS 里没有 idx_fee_orig / idx_fee_bill。
--   4. 新环境从 docs/01-初始化DDL 建库时，这两条索引需并入基线（同 602 的第 3 条注意事项）。

ALTER TABLE biz_fee_record
    ADD INDEX idx_fee_orig (orig_fee_id),
    ALGORITHM = INPLACE, LOCK = NONE;

ALTER TABLE biz_fee_record
    ADD INDEX idx_fee_bill (bill_id),
    ALGORITHM = INPLACE, LOCK = NONE;

ANALYZE TABLE biz_fee_record;
