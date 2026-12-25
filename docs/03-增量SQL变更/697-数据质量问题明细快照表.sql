-- 697-数据质量问题明细快照表.sql
-- 背景：/report/quality/listIssuePage 原先把 23 条规则的明细各查一遍（每条全表扫 biz_patient / biz_fee_record 等），
--       再在内存里过滤排序分页，实测 58s，前端必然超时。改为重算时把明细一并落本表，接口做 SQL 分页。
-- 展示型列一律允许 NULL：明细来自 23 条异构 SQL，本来就有取不到值的列，落表时不该为此报错。
-- 幂等：IF NOT EXISTS。
CREATE TABLE IF NOT EXISTS biz_quality_issue (
    id            BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    rule_code     VARCHAR(64)   NOT NULL COMMENT '规则编码',
    dimension     VARCHAR(32)   NOT NULL COMMENT '质量维度码',
    severity      TINYINT       NOT NULL COMMENT '严重度（1-提示 2-警告 3-严重）',
    table_name    VARCHAR(64)   NULL COMMENT '业务表名',
    record_id     BIGINT        NULL COMMENT '业务行主键',
    record_no     VARCHAR(100)  NULL COMMENT '业务单号',
    patient_id    BIGINT        NULL COMMENT '患者ID',
    patient_no    VARCHAR(64)   NULL COMMENT '患者号',
    patient_name  VARCHAR(64)   NULL COMMENT '患者姓名',
    dept_name     VARCHAR(100)  NULL COMMENT '科室',
    doctor_name   VARCHAR(100)  NULL COMMENT '责任医师',
    detail        VARCHAR(1000) NULL COMMENT '问题描述',
    occurred_time VARCHAR(19)   NULL COMMENT '发生时间（yyyy-MM-dd HH:mm:ss）',
    stat_time     DATETIME      NOT NULL COMMENT '统计时刻',
    PRIMARY KEY (id),
    KEY idx_qissue_sev_rule_time (severity, rule_code, occurred_time),
    KEY idx_qissue_dim (dimension)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT = '数据质量问题明细快照';
