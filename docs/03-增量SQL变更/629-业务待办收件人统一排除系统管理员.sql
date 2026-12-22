-- 629-业务待办收件人统一排除系统管理员（危急值、病历更正、签名资格/证书、权限申请、病危审签）
-- 承接 628：628 修了急诊三条（候诊/复评/留观）、手术器械清点、器械包回收；
-- 本次把其余「按权限码圈业务待办收件人」的调用点按同一口径收口。
--
-- 代码侧（本次同步改）：
--   CriticalValueServiceImpl#fallbackReceiver          兜底人不得是超管（配成超管按未配置处理并留痕）
--   EmrCorrectionServiceImpl#notifyPermissionHolders  病历更正审批（科室初审 → 医务终审）
--   SignQualReviewServiceImpl#notifyReview/notifyIssueCert  签名资格复核（医务科）、办证（信息科）
--   SignCertServiceImpl#doNotifyAfterRevoke           证书吊销后的双向待办
--   SysEmployeeServiceImpl#notifyLeave                离职备案（医务科）
--   SysPermApplyServiceImpl#apply                      权限申请审批
--   CriticalNoticeServiceImpl#notifySeniorReview      病危/病重上级审签
--   统一改用 listEmployeesByPermissionExcludingRole / selectEmployeeIdsByPermissionExcludingRole(..., '10012')。
--
-- 本文件只改配置与历史收件箱：
--   ① 危急值兜底接收人铺底值是 admin —— 超管点不动危急值处置（缺 portal:messages:edit），
--      等于一条 urgent 消息掉进没人处置的收件箱；
--   ② 超管名下已挂着的这三类待办（critical / emr-correction / sign-cert）按「已关闭」收口。
--      业务事实不动：危急值上报记录、更正申请单、证书状态都在各自台账里。

-- 一、危急值兜底接收人不再指向超管（只改值仍是 admin 的行，可重复执行）
UPDATE `sys_config`
   SET `config_value` = '',
       `remark`      = '填检验科/医务科值班人员登录名；系统管理员账号不接受危急值',
       `update_time` = NOW()
 WHERE `config_key` = 'lab.critical_value_fallback_receiver'
   AND `config_value` = 'admin';

-- 二、超管名下这批未办结待办 → 已关闭
UPDATE `sys_message` m
  JOIN `sys_user` u ON u.`emp_id` = m.`receiver_id`
   SET m.`handle_status` = 2,
       m.`update_time`   = NOW()
 WHERE m.`handle_status` = 0
   AND u.`user_name` = 'admin'
   AND m.`biz_type` IN ('critical', 'emr-correction', 'sign-cert', 'sign-review', 'emp-qual', 'notice-review');

-- 核对：超管名下业务待办应只剩「系统域」的（如 perm-apply），临床/病历/签名类为 0
-- SELECT m.biz_type, COUNT(*) FROM sys_message m JOIN sys_user u ON u.emp_id = m.receiver_id
--  WHERE u.user_name = 'admin' AND m.handle_status = 0 GROUP BY m.biz_type;