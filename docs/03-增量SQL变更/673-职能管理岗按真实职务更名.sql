-- 673 职能管理岗按真实职务更名（role 25/26/36；role_code、权限、岗位归属均不动）
-- 口径：
--   26 医务科管理员 -> 医务部主任：医务部为院内职能部门，主任是部门负责人职务；
--   25 门诊办管理员 -> 门诊办主任：门诊办公室负责人职务；
--   36 院办值班管理员 -> 院办值班岗：该岗同时维护值班表与值班点位，不是单一“管理员”职务，也不设为主任。
-- 药库管理员、设备与供应室管理员、信息系统运维岗属于执行/运维岗位，保留管理员或库管员称谓，不按科室主任更名。
-- 执行后清理 his:perm:role:* 与 his:user:identity:*，相关账号重新登录。

SET NAMES utf8mb4;

START TRANSACTION;

UPDATE sys_role
SET role_name = '医务部主任',
    remark = '医务部主任（医疗管理综合岗）：负责会诊转诊、日间手术准入、死亡证明审核签发与作废、病历与专项质控、技术授权、医师排班与值班、签名管理；全院医疗业务监管。',
    update_by = 'sql673',
    update_time = NOW()
WHERE id = 26
  AND role_code = '10036';

UPDATE sys_role
SET role_name = '门诊办主任',
    remark = '门诊办公室主任（门诊管理职能岗）：负责号源与门诊排班审核、诊室管理、双向转诊、体检业务与满意度；管辖全院门诊。',
    update_by = 'sql673',
    update_time = NOW()
WHERE id = 25
  AND role_code = '10035';

UPDATE sys_role
SET role_name = '院办值班岗',
    remark = '院办公室值班管理岗：负责行政总值班与院领导带班排班、值班点位与类型维护、交班本管理；全院发布审核。',
    update_by = 'sql673',
    update_time = NOW()
WHERE id = 36
  AND role_code = '10046';

COMMIT;

-- 回查：
-- SELECT id, role_code, role_name, status FROM sys_role WHERE id IN (25,26,36) ORDER BY id;
-- 期望：10035/门诊办主任、10036/医务部主任、10046/院办值班岗，status 均为 1。
