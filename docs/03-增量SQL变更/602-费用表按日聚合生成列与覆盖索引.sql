-- 602 费用表「按日聚合」生成列 + 覆盖索引（索引总数 8 条 → 7 条，净减 1 条）
--
-- ============================ 一、为什么慢 ============================
--   biz_fee_record 22 万行 / 87.6MB 数据 + 80.2MB 索引，其中 99% 落在最近 30 天
--   （仿真把数据压在近期），所以任何「近 30 天」的范围条件都等价于全表扫。原表 8 条索引：
--     idx_fee_book_time(book_time)           —— 只有时间
--     idx_fee_dept_time(dept_id, book_time)  —— 没有金额
--     idx_fee_patient(patient_id, book_time) —— 没有金额
--   「按科室 SUM 金额」「按天 SUM 金额」「按类型 SUM 金额」全都要回表，
--   而 InnoDB 缓冲池只有 128MB（默认值），被 sys_oper_log 888MB、sys_field_change_log 732MB
--   持续冲出内存，回表就等于磁盘随机读。优化前实测：
--     科室收入 TOP5（近 30 日）        7772 ms
--     7 日收入趋势（DATE_FORMAT 分组）  611 ms（冷态 4–6 s）
--     今日收入（DATE(book_time)=CURDATE）411 ms
--     急诊科月度收入（DATE_FORMAT 月份比较）484 ms
--
-- ====================== 二、为什么加日期生成列 ======================
--   业务 SQL 里到处是 DATE(book_time) / DATE_FORMAT(book_time,'%Y-%m')，列被函数包住，
--   book_time 上的索引整列失效；而且 GROUP BY 表达式一律要建临时表：
--   即使加了 (book_date,dept_id) 索引，GROUP BY DATE_FORMAT(book_date,'%m-%d') 仍然用不上。
--   加一个 VIRTUAL 生成列后：
--     · 由 MySQL 自动维护，收费、退费、红冲等所有写入路径零改动；
--     · 永不与 book_time 不一致；
--     · 按天分组变成按索引列分组（GROUP BY book_date），不需要临时表。
--   选 VIRTUAL 不选 STORED：VIRTUAL 加列走 ALGORITHM=INSTANT（实测 329ms），
--   STORED 要 ALGORITHM=COPY 重建全表，仿真在写库时会长时间阻塞。
--
-- ============ 三、为什么金额要进索引（覆盖索引，不是「给金额建索引」） ============
--   不是为了按金额查询，而是为了让 SUM(amount) 不回表——覆盖索引（covering index）。
--   MySQL 官方 GROUP BY 优化的前提就是「GROUP BY 的列都来自同一索引」，
--   聚合列不在索引里就必须回表取数。
--
--   同一台库、同一份数据实测（FORCE INDEX 强制走不同索引，临时索引测完即删）：
--
--     查询                    覆盖索引(含 amount)   只 (book_date,dept_id)   (book_date,dept_id,del_flag)
--     30 日按科室 SUM            331 ms                 3498 ms                 4524 ms
--     7 日趋势                   187 ms                 2697 ms                    —
--     今日 SUM                    16 ms                  205 ms                  242 ms
--
--   只按「时间 + 科室」时 EXPLAIN 是 type=range 但 Extra 里没有 Using index，
--   意味着 11.4 万行逐行回到聚簇索引取 amount，慢 10 倍以上。
--   业界同类案例：1100 万行订单表 SUM(total_amount)，普通索引 12.6s，
--   把 total_amount 放进联合索引做覆盖后 579ms。
--
-- ================= 四、索引总数：8 条 → 7 条（净减 1 条） =================
--   删除（三条都有硬依据，不是拍脑袋）：
--     idx_fee_patient(patient_id, book_time)
--         performance_schema COUNT_READ = 0；且全仓 grep「按 biz_fee_record.patient_id 查」
--         零命中——费用明细是按 encounter_type+encounter_id 或 source_type+source_id 查的，
--         从没有「按患者查费用流水」这条路径。
--     idx_fee_settle(fee_status, bill_id)
--         COUNT_READ = 373。bill_id 在 biz_fee_record 上无人查询
--         （biz_payment_txn / biz_invoice / biz_settlement_bill_item 各自的 bill_id 才是热点）；
--         fee_status 只有 3 个值，选择性过低，优化器拿它当入口反而不如 idx_fee_encounter 精确定位。
--     idx_fee_book_time(book_time)
--         COUNT_READ = 0；且所有 book_time 范围查询已改写成 book_date 范围，
--         功能被 idx_fee_bookdate_* 完全接管。
--   升级（数量不变，能力变强）：
--     idx_fee_dept_time(dept_id, book_time) → idx_fee_dept_date(dept_id, book_date, amount, del_flag)
--         单科室按日聚合（绩效月度收入、报表传 deptId）也能免回表了。
--   新增：
--     idx_fee_bookdate_main(book_date, dept_id, encounter_type, amount, del_flag)
--     idx_fee_bookdate_type(book_date, item_type, amount, del_flag)
--   最终 7 条，对应 7 条独立访问路径（⚠ 后续 604 号脚本又补了 idx_fee_bill / idx_fee_orig
--   两条红冲与账单明细定位索引，当前实库为 9 条；604 明确更正了本文「bill_id 无人查」的口径）：
--     PRIMARY                             主键
--     uk_fee_no                           流水号唯一约束
--     idx_fee_encounter                   按就诊查费用（clinician 门禁、日清单、引导单）
--     idx_fee_source                      按来源单据查/溯源（记账幂等、净应收）
--     idx_fee_dept_date                   单科室按日聚合 + 单科室明细
--     idx_fee_bookdate_main               全院按日+科室聚合
--     idx_fee_bookdate_type               全院按日+项目类型聚合
--
--   ⚠ 这里没有把 fee_status 放进 idx_fee_bookdate_main——净额口径是 SUM(amount)，
--     没有任何一条聚合 SQL 按 fee_status 过滤，放了就是白占一列。
--
-- ============================== 五、执行注意 ==============================
--   1. 先加列再加索引：虚拟列 + 索引写在同一条 ALTER 里会要求 LOCK=SHARED（阻塞写入），
--      拆开后分别是 INSTANT 与 INPLACE/LOCK=NONE，仿真持续写库也不用停。
--   2. 本脚本不可重复执行（MySQL 8 没有 ADD COLUMN IF NOT EXISTS）；
--      执行前先确认 information_schema.COLUMNS 里没有 book_date。
--   3. 新环境从 docs/01-初始化DDL 建库时，这些索引已并入基线，不需要再跑本脚本。
--   4. 新建索引后首跑是冷缓存，会比热态慢 20 倍（结构查询 8109ms → 418ms）。
--   5. 建索引期间仿真在写库，实测耗时波动很大（2 列小索引 275s、6 列索引 13s），属正常 IO 争抢。

ALTER TABLE biz_fee_record
    ADD COLUMN book_date DATE GENERATED ALWAYS AS (DATE(book_time)) VIRTUAL,
    ALGORITHM = INSTANT;

-- 主索引：全院按日 + 科室聚合，覆盖 amount / encounter_type / del_flag。
ALTER TABLE biz_fee_record
    ADD INDEX idx_fee_bookdate_main (book_date, dept_id, encounter_type, amount, del_flag),
    ALGORITHM = INPLACE, LOCK = NONE;

-- 类型索引：全院按日 + 收费项目大类聚合，覆盖 amount / del_flag。
ALTER TABLE biz_fee_record
    ADD INDEX idx_fee_bookdate_type (book_date, item_type, amount, del_flag),
    ALGORITHM = INPLACE, LOCK = NONE;

-- 单科室索引升级：把 book_time 换成 book_date 并带上 amount，让单科室聚合也免回表。
ALTER TABLE biz_fee_record
    DROP INDEX idx_fee_dept_time,
    ADD INDEX idx_fee_dept_date (dept_id, book_date, amount, del_flag),
    ALGORITHM = INPLACE, LOCK = NONE;

-- 删三条零引用索引。
ALTER TABLE biz_fee_record
    DROP INDEX idx_fee_patient,
    DROP INDEX idx_fee_settle,
    DROP INDEX idx_fee_book_time,
    ALGORITHM = INPLACE, LOCK = NONE;

ANALYZE TABLE biz_fee_record;
