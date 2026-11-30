-- 439-员工离职流程与账号停用分离
-- 背景：原先 sys_employee.status 只有 0-停用 / 1-启用，前端把它标成「在职/离职」，
--       导致「暂时停用账号」和「离职终止人事关系」共用同一个开关，也无法在离职时只处理证书。
-- 处理：任职状态独立成 employment_status；离职/退休走独立「办理离职」流程（停账号 + 吊销证书 + 医务科备案），
--       账号停用仍只改 status，不再触碰证书。
-- 执行库：hn_biz_his（dev）

ALTER TABLE `sys_employee`
    MODIFY COLUMN `status` tinyint COMMENT '账号状态（0-停用 1-启用）',
    ADD COLUMN `employment_status` tinyint NOT NULL DEFAULT 1 COMMENT '任职状态（1-在职 2-离职 3-退休）' AFTER `status`,
    ADD COLUMN `leave_date` date NULL COMMENT '离职（退休）日期' AFTER `employment_status`,
    ADD COLUMN `leave_reason` varchar(200) NULL COMMENT '离职（退休）原因' AFTER `leave_date`;

-- 存量回填：改造前 status=0 在界面上就是「离职」，按离职归档；具体离职日期已不可考，留空。
UPDATE `sys_employee`
SET `employment_status` = 2,
    `leave_reason` = COALESCE(`leave_reason`, '历史停用按离职回填')
WHERE `status` = 0
  AND `employment_status` = 1;
