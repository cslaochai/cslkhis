/**
 * 站内信 biz_type 唯一展示口径（单点定义，页面禁止各写映射）
 *
 * 后端口径：his-system BizTypeEnum（21 个码值），列注释见 sql/69-消息业务类型扩码值.sql。
 * 本文件吞掉了原 lib/messageAction.js（仅 3 类的映射副本）——类型目录、紧急度、
 * 权限锁、岗位归属、筛选下拉，全部从这里出，改一处全端生效。
 *
 * 两条口径（与后端注释一致）：
 *   · 通知是「投给人的待办」，不是「投给角色的菜单」——列表对所有角色可见
 *     （多角色账号切身份不丢消息），但「处理」按钮按当前角色权限锁，见 kind/permissions；
 *   · 未知码值渲染「未知(n)」，不回落成某个看似合法的值。
 */

/**
 * @typedef {Object} MessageCatalogEntry
 * @property {string}  label       类型名（下拉/标签共用）
 * @property {string}  tagClass    类型 chip 的 tailwind 配色
 * @property {'urgent'|'warning'|'info'} severity 紧急度：urgent 置顶红标（危急值），
 *          warning 待办型，info 普通通知
 * @property {'task'|'notify'} kind task=待办型（必须显式处置回执）；notify=通知型（已读即闭环）
 * @property {string}  owner       归属岗位（当前角色处理不了时的提示文案）
 * @property {string[]} permissions 处理所需权限码（hasAnyPermission 语义：任一命中即可），
 *          权限码复用 sys_menu.permission，不新建权限体系
 */

const CATALOG = {
    /* ---------- 已接通发送方（3）---------- */
    // 危急值：全站唯一 urgent。确认/处置是临床动作，走 critical 闭环
    //（receive/handle 接口，状态机 1 待接收 → 2 已接收 → 3 已处置）
    critical: {
        label: '危急值', tagClass: 'bg-red-100 text-red-700',
        severity: 'urgent', kind: 'task',
        owner: '医生 / 护士', permissions: ['medtech:criticalValue:list'],
    },
    // 检查报告：医生读报告用 emr:records:list，检查技师在自己工作站看用 inspectionWorkstation
    inspection: {
        label: '检查报告', tagClass: 'bg-purple-100 text-purple-700',
        severity: 'info', kind: 'notify',
        owner: '医生 / 检查技师', permissions: ['emr:records:list', 'medtech:inspectionWorkstation:list'],
    },
    // 检验报告：同上，技师侧码为 laboratoryWorkstation
    report: {
        label: '检验报告', tagClass: 'bg-orange-100 text-orange-700',
        severity: 'info', kind: 'notify',
        owner: '医生 / 检验技师', permissions: ['emr:records:list', 'medtech:laboratoryWorkstation:list'],
    },

    /* ---------- 枚举已有、尚未接发送方（先给目录占位，别让新消息一来就渲染成未知）---------- */
    regist: {
        label: '挂号', tagClass: 'bg-blue-100 text-blue-700',
        severity: 'info', kind: 'notify',
        owner: '', permissions: ['portal:messages:view'],
    },
    appointment: {
        label: '预约', tagClass: 'bg-green-100 text-green-700',
        severity: 'info', kind: 'notify',
        owner: '', permissions: ['portal:messages:view'],
    },
    prescription: {
        label: '处方', tagClass: 'bg-amber-100 text-amber-700',
        severity: 'warning', kind: 'task',
        owner: '医生 / 药剂师', permissions: ['portal:messages:view'],
    },
    drug: {
        label: '药品', tagClass: 'bg-red-100 text-red-700',
        severity: 'info', kind: 'notify',
        owner: '药剂师', permissions: ['portal:messages:view'],
    },

    /* ---------- BizTypeEnum 扩码值（sql/69 同步列注释）---------- */
    'appt-remind': {
        label: '预约提醒', tagClass: 'bg-green-100 text-green-700',
        severity: 'info', kind: 'notify',
        owner: '医生 / 患者端', permissions: ['portal:messages:view'],
    },
    'regist-refund': {
        label: '退号退费', tagClass: 'bg-blue-100 text-blue-700',
        severity: 'info', kind: 'notify',
        owner: '收费员', permissions: ['portal:messages:view'],
    },
    // 接通发送方（OperationApplyServiceImpl.preopCheck）：二级及以上手术完成术前核对 →
    // 给指派的洗手护士/巡回护士发器械清点待办（切皮前第一轮）；三轮签齐相符后由 OperationCountServiceImpl 闭环。
    'op-count': {
        label: '手术器械清点', tagClass: 'bg-amber-100 text-amber-700',
        severity: 'warning', kind: 'task',
        owner: '手术室护士', permissions: ['ipd:operationCount:list', 'ipd:operationCount:edit'],
    },
    // 接通发送方（CssdServiceImpl.apply）：临床/手术室护士发起器械包回收申请 → 投「去回收」待办
    // 给持 asset:cssd:edit 的供应室岗位。同一批多只包共用一条（bizId = 申请批次号），
    // 批次全部回收确认后由 CssdServiceImpl.closeRecycleTodoIfDone 闭环，缺件未收保持待处理。
    'cssd-recycle': {
        label: '器械包待回收', tagClass: 'bg-amber-100 text-amber-700',
        severity: 'warning', kind: 'task',
        owner: '供应室', permissions: ['asset:cssd:edit'],
    },
    // 接通发送方（CssdServiceImpl.advance 发放节点）：灭菌合格发放并下送 → 投「待签收」给包归属科室里
    // 既在岗、又持 asset:cssd:apply 的人（页面「签收」按钮同一个码，按钮与待办同源）。
    // 一个包一条（bizId = 条码数字段），签收后 closeTodoByBiz 闭环；不签就一直是待处理 ——
    // 器械到门口没人接，正是该被催的地方。
    'cssd-sign': {
        label: '器械包待签收', tagClass: 'bg-teal-100 text-teal-700',
        severity: 'warning', kind: 'task',
        owner: '申领科室护士', permissions: ['asset:cssd:apply'],
    },
    // 接通发送方（EmergencyServiceImpl.escalateOverdue）：急诊候诊超过该分诊级别的应接诊时限
    // → 催办给派单医生；无人认领的发当班医生/科室主任；严重超时两路一起发。
    // 闭环动作是「接诊」（status 离开候诊即不再被扫到），不是在收件箱点已读 → 待办型，
    // 同一条急诊对同一收件人只催一次。紧急度 warning：全站唯一 urgent 留给危急值。
    'emg-wait': {
        label: '急诊候诊超时', tagClass: 'bg-red-100 text-red-700',
        severity: 'warning', kind: 'task',
        owner: '医生 / 急诊科主任', permissions: ['portal:messages:view'],
    },
    // 接通发送方（EmergencyServiceImpl.escalateObservation）：留观超过上限（默认 72h，
    // sys_config emergency.observation_max_hours）→ 催办主管/当班医生/科室主任，
    // 要求当场定去向（转住院 / 离院 / 写明继续留观理由）。48h 预警只上看板不发消息，
    // 否则同一个人在 24h 内被催两轮，阶梯也收敛不完。
    'emg-obs': {
        label: '急诊留观超时限', tagClass: 'bg-red-100 text-red-700',
        severity: 'warning', kind: 'task',
        owner: '医生 / 急诊科主任', permissions: ['portal:messages:view'],
    },
    // 接通发送方（EmergencyServiceImpl.submitHandover）：交班受理后逐条把责任医生改派到
    // 接班人名下，并给每位接续医生发一条接收待办。闭环动作是「接诊/继续处理」，
    // 点已读不算完成 → 待办型，一次交班对一人只发一条。
    'emg-ho': {
        label: '急诊交班接收', tagClass: 'bg-amber-100 text-amber-700',
        severity: 'warning', kind: 'task',
        owner: '医生', permissions: ['portal:messages:view'],
    },
    // 接通发送方（EmergencyServiceImpl.escalateReeval）：候诊超过应接诊时限仍未接诊
    // → 催分诊台复评（受众：当班护理；级别只升不降）。闭环是「复评并调整级别」，落点在分诊工作站。
    'emg-reeval': {
        label: '急诊分诊复评到期', tagClass: 'bg-red-100 text-red-700',
        severity: 'warning', kind: 'task',
        owner: '急诊护士 / 分诊台', permissions: ['portal:messages:view'],
    },
    // 复评时级别上调 → 通知负责医生 / 当班医生。与 emg-reeval 分开计数，
    // 否则同一条急诊先催过护士就会把医生的升级通知吞掉。落点在急诊医生工作站。
    'emg-reeval-up': {
        label: '急诊分诊级别上调', tagClass: 'bg-red-100 text-red-700',
        severity: 'urgent', kind: 'task',
        owner: '医生 / 急诊科主任', permissions: ['portal:messages:view'],
    },
    // 接通发送方（sql/169、sql629）：全院协调待办，三个触发点 ——
    // ① EmergencyServiceImpl 候诊/留观升级阶梯走完仍没人接（收件人仍是当日总值班）
    // ② BedCenterServiceImpl 跨科调配 / 等床超时（收件人仍是当日总值班：借床与收治的协调本来就是
    //    值班院长的活）。等床超时已改为「超时阈值判超时、24 小时判重发间隔」两个参数分开，
    //    并在安排床位/办理入院/取消排队时收口 —— sql630 清的就是只发不收留下的僵尸待办。
    // ③ ReferralService 转诊登记与待确认超时 —— 收件人已改为「办公时间：医务科转诊协调岗
    //    （角色 10036/10045 在职员工，可能多人）；非办公时间 18:00–次日 08:00：当日总值班代接」。
    //    转诊归属是医务科（国卫办医政发〔2024〕21 号要求转诊由固定职能部门承接），总值班按职能科室
    //    滚动排班，轮到信息科就是信息科接单 —— 2026-12-12 信息科管理员一天收 16 条转诊待办即此因。
    // 跨科调配/转诊登记是 warning（通知要协调），等床与转诊超时是 urgent（已挂住必须处置）。
    'duty-coord': {
        label: '全院协调', tagClass: 'bg-purple-100 text-purple-700',
        severity: 'warning', kind: 'task',
        owner: '当日总值班 / 医务科转诊协调岗', permissions: ['portal:messages:view'],
    },
    // 接通发送方（DutyCallServiceImpl.call，sql/297）：临床二/三线听班呼叫。
    // 收件人是当班听班医生（排班上、点位 attend_mode=2），不是岗位、不是全科室 ——
    // 听班是「叫这一班的那个人」。待办型：闭环动作是「到岗应答」，点已读不算到岗。
    'duty-call': {
        label: '听班呼叫', tagClass: 'bg-orange-100 text-orange-700',
        severity: 'warning', kind: 'task',
        owner: '听班值班医生', permissions: ['portal:messages:view'],
    },
    // 接通发送方（DutyCallServiceImpl.escalateOne，sql/297）：听班呼叫到岗超时 →
    // 升级给上一层级（三线 / 全院总值班）。与 duty-call 分码：原被叫人仍要看到
    // 自己那条呼叫，混成一条码会让原被叫人的待办被升级通知顶掉。
    'duty-call-esc': {
        label: '听班呼叫超时升级', tagClass: 'bg-red-100 text-red-700',
        severity: 'urgent', kind: 'task',
        owner: '三线值班医生 / 总值班', permissions: ['portal:messages:view'],
    },
    // 接通发送方（FlowRuntimeServiceImpl.urge / remindOverdueTasks）：审批待办催办。
    // 收件人是该节点候选人解析出的在职员工（手动催办 4 小时判重、超时自动催办 24 小时一次）。
    // 通知型：真正的待办条目在统一待办里，这条只是「这张单卡了多久」的提醒，已读即闭环。
    'flow-task': {
        label: '待办催办', tagClass: 'bg-amber-100 text-amber-700',
        severity: 'urgent', kind: 'notify',
        owner: '当前节点审批人', permissions: ['portal:messages:view'],
    },
    // admit 当前发送方语义是「患者已收治入院 → 通知开证医生」（InpatientServiceImpl.notifyAdmitted），
    // 医生知道收进哪张床即可，无需动作 → 通知型。若日后接「待收治待办」再拆码值，别复用这个。
    admit: {
        label: '入院收治通知', tagClass: 'bg-cyan-100 text-cyan-700',
        severity: 'info', kind: 'notify',
        owner: '医生', permissions: ['portal:messages:view'],
    },
    // 接通发送方（InpatientOrderServiceImpl.verify）：医嘱校对完成 → 按开嘱医生+住院分组汇总通知。
    // 校对完成不需要医生动作，已读即闭环 → 通知型。组内含急嘱时后端发 warning。
    'inpat-order': {
        label: '住院医嘱提醒', tagClass: 'bg-amber-100 text-amber-700',
        severity: 'info', kind: 'notify',
        owner: '医生', permissions: ['portal:messages:view'],
    },
    // 接通发送方（InpatientConsultationServiceImpl.save）：新会诊申请 → 会诊方（指定医生或会诊科室全员）。
    // 待办型：接诊时后端联动 handle_status 0→1，取消时 0→2，收件箱不会永远挂「待处理」。
    consult: {
        label: '会诊邀请', tagClass: 'bg-indigo-100 text-indigo-700',
        severity: 'warning', kind: 'task',
        owner: '医生', permissions: ['portal:messages:view'],
    },
    dispense: {
        label: '待发药', tagClass: 'bg-amber-100 text-amber-700',
        severity: 'warning', kind: 'task',
        owner: '药剂师', permissions: ['portal:messages:view'],
    },
    // 审方只有「通过」一个出口（签名锚点流程，无打回状态），医生看一眼意见即可 → 通知型
    drugaudit: {
        label: '处方审核结果', tagClass: 'bg-amber-100 text-amber-700',
        severity: 'warning', kind: 'notify',
        owner: '医生 / 药剂师', permissions: ['portal:messages:view'],
    },
    stock: {
        label: '缺药库存预警', tagClass: 'bg-amber-100 text-amber-700',
        severity: 'warning', kind: 'notify',
        owner: '药剂师', permissions: ['portal:messages:view'],
    },
    // 接通发送方（MedicalRecordArchiveServiceImpl.notifyOverdueArchives）：
    // 门诊病历超 3 天未归档 → 每日一条提醒给病历医生（定时 08:00 + POST /charge/archive/notifyOverdue 补跑）。
    // 整改动作是「去归档」，无消息内闭环接口 → 通知型。
    'emr-arch': {
        label: '病历归档超期', tagClass: 'bg-slate-100 text-slate-700',
        severity: 'warning', kind: 'notify',
        owner: '医生', permissions: ['portal:messages:view'],
    },
    // 接通发送方（QualityControlServiceImpl.executeQc）：质控发现问题 → 通知病历书写医生。
    // 病历整改无系统内闭环动作（改病历重新质控即可），质控单流转在质控员侧 → 通知型。
    'emr-qc': {
        label: '病历质控问题', tagClass: 'bg-slate-100 text-slate-700',
        severity: 'warning', kind: 'notify',
        owner: '医生', permissions: ['portal:messages:view'],
    },
    // 接通发送方（QualityControlServiceImpl.remindOverdueOutpatientDrafts）：门诊病历就诊次日仍为草稿
    // → 分级督办：本人 → 超期达阈值升级科室上级/科室医生 → 再超期升级质控/医务岗（24h 判重，提交后闭环）。
    'emr-draft-overdue': {
        label: '病历草稿超时未提交', tagClass: 'bg-red-100 text-red-700',
        severity: 'urgent', kind: 'task',
        owner: '书写医生 / 科室上级 / 质控岗', permissions: ['portal:messages:view'],
    },
    // 接通发送方（InpatientRecordServiceImpl.remindOverdueDrafts）：住院文书草稿超过规范时限
    // （入院24h/首程8h/手术24h/出院24h/转入24h）→ 催书写医生补写提交；24h 判重。
    'inpat-draft-overdue': {
        label: '住院文书草稿超时', tagClass: 'bg-red-100 text-red-700',
        severity: 'urgent', kind: 'task',
        owner: '书写医生', permissions: ['ipd:record:list'],
    },
    // 接通发送方（InpatientRecordServiceImpl.remindMissingDischargeRecords，定时 InpatDischargeRecordMissingTrigger）：
    // 出院满 24 小时、该住院一份出院记录都没有（不是草稿超时，那条走上一个码）
    // → 催主管医师补写并签名 + 在病案质控落一张 F08 单；24h 判重，出院记录签名后闭环。
    'inpat-discharge-missing': {
        label: '出院记录超时未建', tagClass: 'bg-red-100 text-red-700',
        severity: 'urgent', kind: 'task',
        owner: '主管医师', permissions: ['ipd:record:list'],
    },
    // 接通发送方（EmrHandoverServiceImpl.assign）：离岗/调离医生名下草稿移交上级医师或质控岗代补
    // → 待办投给承接人；代补提交后由结诊收尾闭环待办。经治医生不变，代补留痕。
    'emr-draft-handover': {
        label: '病历草稿移交代补', tagClass: 'bg-orange-100 text-orange-700',
        severity: 'warning', kind: 'task',
        owner: '承接医师/质控', permissions: ['portal:messages:view'],
    },
    // 接通发送方（EmrCorrectionServiceImpl）：已提交/归档病历发起更正申请 → 科室初审、医务终审两级待办；
    // 批准后通知申请人在授权范围内回写，回写完成闭环待办。
    'emr-correction': {
        label: '病历更正申请', tagClass: 'bg-orange-100 text-orange-700',
        severity: 'warning', kind: 'task',
        owner: '科室主任 / 医务科', permissions: ['emr:correction:deptApprove', 'emr:correction:medicalApprove'],
    },
    // 接通发送方（RecordQcFlowServiceImpl.notifyDoctorRework）：三级质控退回整改 → 待办投给病历书写医生，
    // 就地改完提交即闭环（bizId = 病历 id）；提交后流转单自动回到退回那一级重审。
    'emr-rework': {
        label: '病历质控退回整改', tagClass: 'bg-red-100 text-red-700',
        severity: 'urgent', kind: 'task',
        owner: '书写医生', permissions: ['opd:doctorWorkstation:add'],
    },
    // 接通发送方（ArchiveBorrowServiceImpl.notifyOverdue）：借阅单应还日期已过仍未归还
    // → 每日一条提醒申请人（定时 08:30 + POST /charge/archiveBorrow/notifyOverdue 补跑）。
    // 整改动作是「去病案室归还」，无消息内闭环接口 → 通知型。
    'arch-borrow': {
        label: '病案借阅超期', tagClass: 'bg-amber-100 text-amber-700',
        severity: 'warning', kind: 'notify',
        owner: '病案室', permissions: ['portal:messages:view'],
    },
    // 接通发送方（ArchiveCodeTaskServiceImpl.audit）：编码任务被退修 → 提醒编码员改编码重新提交，
    // 提交动作在编码任务池页面完成 → 通知型。
    'code-task': {
        label: '编码任务退修', tagClass: 'bg-slate-100 text-slate-700',
        severity: 'warning', kind: 'notify',
        owner: '病案编码员', permissions: ['portal:messages:view'],
    },
    // 传染病报卡时限预警：限期未填报 → 按天提醒填报医师（公卫上报）。填报动作在「我的未报」完成
    'infectious-report': {
        label: '传染病报卡时限预警', tagClass: 'bg-rose-100 text-rose-700',
        severity: 'warning', kind: 'notify',
        owner: '医生 / 公卫科', permissions: ['portal:messages:view'],
    },
    sign: {
        label: '签名待办提醒', tagClass: 'bg-indigo-100 text-indigo-700',
        severity: 'warning', kind: 'task',
        owner: '医生 / 药剂师', permissions: ['portal:messages:view'],
    },
    // 证书吊销后的双向待办：业务吊销→信息科重办；应急吊销→医务科补备案。bizId 是证书主键
    'sign-cert': {
        label: '证书处置待办', tagClass: 'bg-indigo-100 text-indigo-700',
        severity: 'warning', kind: 'task',
        owner: '信息科 / 医务科', permissions: ['portal:messages:view'],
    },
    // 人事异动触发的签名资格复核（bizId 是员工ID）：医务科决定保留/吊销，信息科按需重办
    'sign-review': {
        label: '签名资格复核', tagClass: 'bg-indigo-100 text-indigo-700',
        severity: 'warning', kind: 'task',
        owner: '医务科 / 信息科', permissions: ['portal:messages:view'],
    },
    // 员工资格证书临期/已过期 → 催医务科、护理部办理换证登记；有过期证书发 urgent，仅临期发 warning。
    // 待办型：闭环动作是「换证登记」，点已读不算完成；发送方 EmployeeQualificationServiceImpl。
    'emp-qual': {
        label: '资格证书到期预警', tagClass: 'bg-amber-100 text-amber-700',
        severity: 'warning', kind: 'task',
        owner: '医务科 / 护理部', permissions: ['portal:messages:view'],
    },
    settle: {
        label: '医保结算结果', tagClass: 'bg-teal-100 text-teal-700',
        severity: 'info', kind: 'notify',
        owner: '收费员', permissions: ['portal:messages:view'],
    },
    arrears: {
        label: '欠费提醒', tagClass: 'bg-amber-100 text-amber-700',
        severity: 'warning', kind: 'notify',
        owner: '收费员', permissions: ['portal:messages:view'],
    },
    // 接通发送方（InsuranceReconcileTrigger，charge，每小时扫昨天账期）：本地医保结算账单 vs 局端 3201/3202 账不平
    // → 投给持 finance:insurance:edit 的经办岗。待办型：处置动作是到医保结算页逐笔勾对，账期补平后按同一 bizId 自动闭环；
    // 24 小时同人同账期判重，同一账期反复告警不会刷屏。
    'ins-reconcile': {
        label: '医保对账差异', tagClass: 'bg-rose-100 text-rose-700',
        severity: 'warning', kind: 'task',
        owner: '医保结算经办岗', permissions: ['finance:insurance:edit'],
    },
    'ins-chronic-apply': {
        label: '慢特病待遇申请', tagClass: 'bg-amber-100 text-amber-700',
        severity: 'warning', kind: 'task',
        owner: '医保审核岗', permissions: ['finance:insuranceChronic:audit'],
    },
    // 接通发送方（DrgRegroupTrigger，charge，每 5 分钟扫已出院病案）：主诊断未编码 / 编码未命中病组 / 官方歧义组
    // → 投「补编码」待办给持编码处置权的病案编码员（按权限码圈人，排除系统管理员）。
    // 待办型：就地补录 ICD 后由首页保存链路立即重跑入组，出组即 closeTodoByBiz 自动闭环；
    // 24 小时同人同病案判重，补录期不会一天催 288 次。不跳页：处置动作就在病案首页/编码任务池里。
    'drg-ungrouped': {
        label: 'DRG 未入组待补编码', tagClass: 'bg-amber-100 text-amber-700',
        severity: 'warning', kind: 'task',
        owner: '病案编码员', permissions: ['emr:codeTask:edit'],
    },
    // 收费/支付回执（库内历史码值，his-ms-charge 发出）：已收款结果通知，收费员查阅即可
    pay: {
        label: '支付结果', tagClass: 'bg-teal-100 text-teal-700',
        severity: 'info', kind: 'notify',
        owner: '收费员', permissions: ['portal:messages:view'],
    },
    notice: {
        label: '系统公告', tagClass: 'bg-slate-100 text-slate-600',
        severity: 'info', kind: 'notify',
        owner: '', permissions: ['portal:messages:view'],
    },
    // 接通发送方（CriticalNoticeServiceImpl.notifySeniorReview）：病危/重通知由告知医师电子签发后
    // → 投「上级审签」待办给同科室、持 ipd:criticalNotice:edit、职称 201/301/401 的上级医师（排除告知医师本人）。
    // 待办型：闭环动作是「本人复签」，点已读不算签；复签 / 家属签收 / 作废三处后端 closeTodoByBiz 收口。
    // urgent 取目录口径：这一条挡着家属签收，病危单晚一小时复签，告知事实就晚一小时成立。
    'notice-review': {
        label: '病危通知上级审签', tagClass: 'bg-rose-100 text-rose-700',
        severity: 'urgent', kind: 'task',
        owner: '主治及以上上级医师', permissions: ['ipd:criticalNotice:edit'],
    },
    // 接通发送方（DeathCertificateServiceImpl.notifyOverdue）：已开具且逾院内上报时限仍未上报
    // → 每日一条提醒病案/防保科补报（定时 09:00 + POST /patient/death/cert/notifyOverdue 补跑）。
    // 上报动作在死亡证明工作台「证明台账」行内（第 4 个重复页签已并入台账）→ 通知型。
    'death-cert': {
        label: '死亡证明上报时限', tagClass: 'bg-rose-100 text-rose-700',
        severity: 'warning', kind: 'notify',
        owner: '病案室 / 防保科', permissions: ['ipd:deathCertificate:report'],
    },
    // 接通发送方（ChronicRecordServiceImpl.notifyExpiringArchives）：档案到期前 30 天催认定医生复审续期。
    // 待办型（handleStatus=0），复审后 closeTodoByBiz 关单；处理动作在慢病档案台账的「复审」按钮
    'chronic-review': {
        label: '慢病档案到期复审', tagClass: 'bg-amber-100 text-amber-700',
        severity: 'warning', kind: 'task',
        owner: '认定医生 / 公卫科', permissions: ['opd:chronicRecord:add'],
    },
    // 接通发送方（InpatientLeaveServiceImpl.scanOverdueLeaves，每 5 分钟）：已登记离院、
    // 过预计返回时间 15 分钟仍未回院销假 → 投患者科室护理岗核实（同护士同单 2 小时节流）。
    // 系统只判定「超时未登记」，患者实际是否在院外由护士核实；回院登记后 closeTodoByBiz 自动关单，
    // 也可在消息里手动办结。处置入口在「住院请假离院」台账的「回院登记」。
    'leave-overdue': {
        label: '请假逾期未归核实', tagClass: 'bg-red-100 text-red-700',
        severity: 'warning', kind: 'task',
        owner: '病区护士 / 护士长', permissions: ['ipd:leave:add'],
    },
}

/** 未知业务类型：只要求「能进消息页」这个码，不额外收紧（新类型不能一上线就点不动） */
const FALLBACK = {
    label: null, tagClass: 'bg-slate-100 text-slate-600',
    severity: 'info', kind: 'notify',
    owner: '', permissions: ['portal:messages:view'],
}

/**
 * payload 详情字段的中文标签（弹框内「业务要素」表用；未知键按原键名渲染，不静默丢弃）。
 * 与 _chips_ 用的白名单分开：chips 要克制（一行塞得下），详情表要全（这是收件人判断的依据）。
 *
 * 注意：收件箱**不再有落地页路由**。处置一律在 MessageProcessDialog 内完成——
 * 弹框里给信息（本表）+ 给动作（危急值/听班/急诊接诊/会诊/门诊病历/住院文书各自闭环），
 * 没有页面跳转。历史跳转的两个硬伤：收件人常是上级/质控/总值班，没有业务页菜单（一跳被守卫
 * 弹回工作台）；催办是发送时的快照，单据早已办完时列表里根本查不到这张单。
 */
const PAYLOAD_FIELD_LABELS = {
    patientName: '患者',
    genderText: '性别',
    age: '年龄',
    patientNo: '患者编号',
    emergencyNo: '急诊号',
    applyNo: '手术单号',
    operationRoom: '手术间',
    callNo: '呼叫单号',
    targetLevelText: '被叫层级',
    deptName: '科室',
    wardName: '病区',
    bedNo: '床号',
    itemName: '项目',
    prescriptionNo: '处方',
    criticalNo: '危急值号',
    admissionNo: '住院号',
    opinion: '审方意见',
    consultationNo: '会诊号',
    toDeptName: '会诊科室',
    reason: '会诊理由',
    isUrgent: '是否急会诊',
    qcNo: '质控单',
    recordNo: '病历号',
    orderNo: '医嘱号',
    count: '条数',
    issueCount: '问题数',
    grade: '等级',
    visitDate: '就诊日',
    recordTypeText: '文书类型',
    overdueHours: '超时小时',
    overdueDays: '超期天数',
    verifyNurse: '校对护士',
    arrears: '欠费',
    referralNo: '转诊单号',
    direction: '转诊方向',
    toHospital: '转入机构',
    diagnosis: '诊断',
    contactPhone: '联系电话',
    handoverNo: '交班单号',
    fromEmpName: '交班人',
    waitMinutes: '已候诊(分钟)',
    targetSeeMinutes: '应接诊时限(分钟)',
    triageLevelText: '分诊级别',
    beforeLevelText: '原级别',
    afterLevelText: '新级别',
    mewsScore: 'MEWS 评分',
    statusText: '状态',
    certNo: '证书号',
    chronicRecordNo: '慢病档案号',
    settleNo: '结算单号',
    billNo: '账单号',
    refundNo: '退费单号',
    drugCode: '药品编码',
    taskNo: '任务号',
    borrowNo: '借阅单号',
    registNo: '挂号号',
    apptNo: '预约号',
    examNo: '检查号',
    reportNo: '检验号',
    deadlineTime: '处理时限',
    overdue: '是否超时',
    noticeNo: '通知单号',
    noticeTypeText: '通知类别',
    doctorName: '告知医师',
    summaryId: '病案首页ID',
    packNo: '器械包条码',
    billDate: '账期日',
    localCount: '本地笔数',
    remoteCount: '医保侧笔数',
    localTotal: '本地总费用',
    remoteTotal: '医保侧总费用',
    diffCount: '差异条数',
    // 补齐要素键（键名与后端各 *PayloadVO / 手拼 payloadMap 对齐）
    handlerName: '处理人',
    allocateNo: '调配单号',
    applyDeptName: '申请科室',
    auditBy: '审核人',
    balance: '账户余额',
    bizDate: '业务日期',
    criticalDesc: '危急值说明',
    deadline: '处理时限',
    deviceName: '设备名称',
    dischargeTime: '出院时间',
    expectReturnDate: '应还日期',
    lateDays: '超期天数',
    notGrouped: '未入组例数',
    obsHours: '留观时长(小时)',
    observationBed: '留观床号',
    ownDeptName: '床位科室',
    requirement: '整改要求',
    returnCount: '退回次数',
    scene: '业务场景',
    score: '评分',
    uncoded: '未编码例数',
    useDeptName: '用床科室',
    waitNo: '等床单号',
    waitedHours: '已等待(小时)',
    leaveNo: '请假单号',
    expectedReturnTime: '应返回时间',
    overdueMinutes: '超期时长',
}

/**
 * 纯内部路由/开关键：只供前端深链定位或后端流转判定，不进「业务要素」表展示。
 * 新增强路由键在这里登记，避免把主键 ID、布尔开关裸显成英文标签。
 */
const PAYLOAD_HIDDEN_KEYS = new Set([
    'patientId', 'recordId', 'certId',
    'escalateLevel', 'flowCode', 'nodeName', 'businessId',
    'taskId', 'taskIds', 'instanceId',
    'escalate', 'toLeader', 'deadlineMinutes', 'auditResult',
])

/** payload 是 JSON 字符串（SysMessageVO.payload 为 String），脏数据不能把详情表打断 */
const payloadOf = (message) => {
    const raw = message?.payload
    if (!raw) return null
    if (typeof raw === 'object') return raw
    try {
        return JSON.parse(raw)
    } catch (e) {
        console.error('消息 payload 解析失败', e)
        return null
    }
}

/**
 * 弹框内「业务要素」表：payload 全量字段 → [{label, text}]。
 * 已知键走中文标签；内部路由/开关键直接隐藏；未登记键不裸显英文键名
 * （新消息类型新增要素键时，须在上表 PAYLOAD_FIELD_LABELS 补中文标签）。
 * 空值不展示——渲染一排「—」比不渲染更像系统坏掉。
 */
export function messagePayloadFields(payload) {
    const obj = typeof payload === 'string' ? payloadOf({payload}) : payload
    if (!obj || typeof obj !== 'object') return []
    return Object.entries(obj)
        .filter(([k, v]) => {
            if (PAYLOAD_HIDDEN_KEYS.has(k)) return false
            if (v === undefined || v === null || v === '') return false
            if (typeof v === 'object' && !Array.isArray(v) && !Object.keys(v).length) return false
            if (!PAYLOAD_FIELD_LABELS[k]) {
                console.warn('[messageCatalog] 未登记的 payload 键已忽略：', k)
                return false
            }
            return true
        })
        .map(([k, v]) => ({
            label: PAYLOAD_FIELD_LABELS[k],
            text: typeof v === 'object' ? JSON.stringify(v) : String(v),
        }))
}


/**
 * 截止处理时间：payload 里的绝对时间优先（deadlineTime/deadline…），
 * 其次用「时限分钟 + 发送时间」推算（急诊候诊 targetSeeMinutes、危急值 deadlineMinutes）；
 * 都没有返回空串，列表显示「—」表示这类消息本身没有办理时限。
 */
export function messageDeadline(message) {
    const payload = payloadOf(message)
    if (!payload) return ''
    for (const key of ['deadlineTime', 'deadline', 'expectReturnDate', 'dueTime', 'expireTime', 'handleDeadline']) {
        if (payload[key]) return String(payload[key]).replace('T', ' ').slice(0, 16)
    }
    // 只有危急值的 deadlineMinutes 是「从本条消息发出起算」的处置时限，可以推算；
    // 急诊候诊的 targetSeeMinutes 起算点是挂号而非发消息，从 sendTime 加会算出一个还没到的假截止时间，故不推算。
    const minutes = payload.deadlineMinutes
    const base = message?.sendTime ? new Date(String(message.sendTime).replace(' ', 'T')) : null
    if (minutes != null && base && !isNaN(base.getTime())) {
        const due = new Date(base.getTime() + Number(minutes) * 60000)
        const pad = (n) => String(n).padStart(2, '0')
        return `${due.getFullYear()}-${pad(due.getMonth() + 1)}-${pad(due.getDate())} ${pad(due.getHours())}:${pad(due.getMinutes())}`
    }
    return ''
}

/** 紧急度权重：urgent 排最前（工作台排序用），其余按时间倒序 */
const SEVERITY_RANK = {urgent: 0, warning: 1, info: 2}

/** @returns {MessageCatalogEntry} */
export function messageCatalogOf(bizType) {
    return CATALOG[bizType] || FALLBACK
}

/** 类型名；未知码值渲染「未知(n)」，不回落成看似合法的值 */
export function messageLabel(bizType) {
    const hit = CATALOG[bizType]
    return hit ? hit.label : `未知(${bizType ?? ''})`
}

export function messageTagClass(bizType) {
    return messageCatalogOf(bizType).tagClass
}

export function messageSeverity(bizType) {
    return messageCatalogOf(bizType).severity
}

export function messageSeverityRank(bizType) {
    return SEVERITY_RANK[messageCatalogOf(bizType).severity] ?? 2
}

/** 待办型消息（工作台「待办」Tab / 红点提示用） */
export function isTaskMessage(bizType) {
    return messageCatalogOf(bizType).kind === 'task'
}

/** 这类站内信「处理」所需权限码（hasAnyPermission 语义） */
export function messageActionPermissions(bizType) {
    return messageCatalogOf(bizType).permissions
}

/** 这类站内信归属岗位（当前角色处理不了时的提示文案） */
export function messageActionOwner(bizType) {
    return messageCatalogOf(bizType).owner
}

/** 筛选下拉选项（目录驱动，不会漏 critical） */
export const MESSAGE_TYPE_OPTIONS = Object.entries(CATALOG)
    .map(([value, e]) => ({value, label: e.label}))
    .sort((a, b) => messageSeverityRank(a.value) - messageSeverityRank(b.value))

/**
 * 处理状态展示口径（sys_message.handle_status，见 sql/70）。
 * NULL = 通知型（用 read_status 闭环），不渲染处理状态标签。
 */
export function messageHandleStatusMeta(handleStatus) {
    if (handleStatus === 0) return {label: '待处理', tagClass: 'bg-amber-100 text-amber-700'}
    if (handleStatus === 1) return {label: '已处理', tagClass: 'bg-emerald-100 text-emerald-700'}
    if (handleStatus === 2) return {label: '已关闭', tagClass: 'bg-slate-100 text-slate-500'}
    return null
}

/** payload 里值得渲染成摘要 chip 的已知键（后端新增键时在这里登记，未知键一律忽略） */
const PAYLOAD_KEYS = [
    ['patientName', '患者'],
    ['diseaseName', '病种'],
    ['regNo', '申请单号'],
    ['emergencyNo', '急诊号'],
    ['applyNo', '手术单号'],
    ['operationRoom', '手术间'],
    ['callNo', '呼叫单号'],
    ['targetLevelText', '被叫层级'],
    ['deptName', '科室'],
    ['itemName', '项目'],
    ['prescriptionNo', '处方'],
    ['criticalNo', '危急值号'],
    ['wardName', '病区'],
    ['bedNo', '床号'],
    ['admissionNo', '住院号'],
    ['opinion', '审方意见'],
    ['consultationNo', '会诊号'],
    ['toDeptName', '会诊科室'],
    ['qcNo', '质控单'],
    ['recordNo', '病历号'],
    ['orderNo', '医嘱号'],
    ['count', '条数'],
    ['issueCount', '问题数'],
    ['grade', '等级'],
    ['visitDate', '就诊日'],
    ['recordTypeText', '文书类型'],
    ['overdueHours', '超时小时'],
    ['overdueDays', '超期天数'],
    ['verifyNurse', '校对护士'],
    ['arrears', '欠费'],
    ['noticeNo', '通知单号'],
    ['noticeTypeText', '类别'],
    ['packNo', '条码'],
    ['leaveNo', '请假单号'],
    ['expectedReturnTime', '应返回'],
    ['overdueMinutes', '超期'],
]

/**
 * payload（JSON 字符串或已解析对象）→ [{label, text}] 摘要 chips。
 * 解析失败返回空数组——不抛错、不把原始 JSON 甩在页面上。
 */
export function messagePayloadChips(payload) {
    let obj = payload
    if (typeof payload === 'string') {
        try {
            obj = JSON.parse(payload)
        } catch {
            return []
        }
    }
    if (!obj || typeof obj !== 'object') return []
    return PAYLOAD_KEYS
        .filter(([k]) => obj[k] !== undefined && obj[k] !== null && obj[k] !== '')
        .map(([k, label]) => ({label, text: String(obj[k])}))
}
