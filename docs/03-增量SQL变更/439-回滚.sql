-- 439-回滚（员工离职流程与账号停用分离）
-- 注意：回滚后任职状态信息丢失，执行前确认没有依赖 employment_status 的在办离职单。
ALTER TABLE `sys_employee`
    DROP COLUMN `leave_reason`,
    DROP COLUMN `leave_date`,
    DROP COLUMN `employment_status`;
