-- ============================================================
-- 499 操作日志模块枚举化
-- 说明：操作日志 sys_oper_log 原 title 列被 Swagger @Tag 功能名占用（粒度是功能点/流程，
--       如“住院手术闭环”），不能当模块。新增 module 列存 OperModuleEnum 的 code（一级业务域），
--       title 列语义降级为功能名；模块文案由后端按枚举翻译。
--       sys_audit_log.module 列结构不变，新日志存枚举 code，存量旧中文保留、查询兜底原值。
-- 幂等：按 information_schema.COLUMNS 判断，重复执行不重复加列；存量行 module 为 NULL，不回刷。
-- ============================================================

SET NAMES utf8mb4;

-- ----------------------------
-- sys_oper_log：新增 module（业务模块码值），置于 title 之前
-- ----------------------------
SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_oper_log' AND COLUMN_NAME = 'module');
SET @s := IF(@c = 0,
    'ALTER TABLE sys_oper_log ADD COLUMN module varchar(50) NULL COMMENT ''业务模块码值（OperModuleEnum code，对齐一级业务域；空=存量记录）'' AFTER id',
    'DO 0');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;
