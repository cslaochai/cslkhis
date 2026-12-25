-- 696-数据质量规则统计快照表.sql
-- 背景：数据质量总览（P5.3，his-ms-medicaltech/QualityMapper#selectRuleTotals）原来在 HTTP 请求里
--       同步跑 23 条全库统计，实测 96s（biz_patient 29.4 万行被反复全表扫、biz_settlement_bill 逐行标量子查询），
--       前端必然请求超时。改为定时预聚合落本表，接口只读本表。
-- 幂等：IF NOT EXISTS。
CREATE TABLE IF NOT EXISTS biz_quality_rule_stat (
    rule_code     VARCHAR(64) NOT NULL COMMENT '规则编码',
    checked_total BIGINT      NOT NULL DEFAULT 0 COMMENT '检查总数（分母）',
    hit_total     BIGINT      NOT NULL DEFAULT 0 COMMENT '命中问题数（分子）',
    stat_time     DATETIME    NOT NULL COMMENT '统计时刻',
    PRIMARY KEY (rule_code)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT = '数据质量规则统计快照';
