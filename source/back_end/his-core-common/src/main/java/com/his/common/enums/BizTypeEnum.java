package com.his.common.enums;

import lombok.Getter;

/**
 * 站内信业务类型（消息通知.业务类型唯一口径）
 */
@Getter
public enum BizTypeEnum {

    /* ---------- 已接通发送方（3）---------- */
    REGIST("regist", "挂号"),
    APPOINTMENT("appointment", "预约"),
    PRESCRIPTION("prescription", "处方"),
    INSPECTION("inspection", "检查报告"),
    REPORT("report", "检验报告"),
    CRITICAL("critical", "危急值"),
    DRUG("drug", "药品"),

    /* ---------- 门诊域 ---------- */
    APPT_REMIND("appt-remind", "预约提醒"),
    REGIST_REFUND("regist-refund", "退号退费"),
    EMERGENCY_WAIT("emg-wait", "急诊候诊超时"),
    // emg-obs：留观超过系统参数的上限档（通行口径 72 小时）→ 催「定去向」（转住院/离院）。
    // emg-ho：有人交班给自己 → 催「接手」，一次性投递（一次交班一条），不参与重发判重阶梯。
    EMERGENCY_OBS("emg-obs", "急诊留观超时限"),
    EMERGENCY_HANDOVER("emg-ho", "急诊交班接收"),
    // emg-reeval：候诊超过应接诊时限仍未接诊 → 催分诊台复评（受众：当班护理；只升不降）。
    // emg-reeval-up：复评时级别上调 → 通知负责医生/当班医生（受众：医生；与到期待办分开计数，
    // 否则同一条急诊先催过护士就会把医生的升级通知吞掉）。
    EMERGENCY_REEVAL("emg-reeval", "急诊分诊复评到期"),
    EMERGENCY_REEVAL_UPGRADE("emg-reeval-up", "急诊分诊级别上调"),

    /* ---------- 住院域 ---------- */
    // op-count：二级及以上手术完成术前核对 → 给指派的洗手护士/巡回护士发器械清点待办
    // （切皮前第一轮，术中三轮）；三轮签齐相符后由清点服务闭环，有差异则保持待处理。
    OPERATION_COUNT("op-count", "手术器械清点"),
    ADMIT("admit", "入院收治通知"),
    INPAT_ORDER("inpat-order", "住院医嘱提醒"),
    CONSULT("consult", "会诊邀请"),
    // 死亡证明已开具但过了上报时限 → 催填表医师上报死因监测（按天幂等，同传染病报卡口径）
    DEATH_CERT("death-cert", "死亡证明上报时限"),
    // notice-review：病危/病重通知由告知医师电子签发后 → 投「上级审签」待办给同科室主治及以上医师
    // （职称 201/301/401，且必须持 ipd:criticalNotice:edit，否则收到也签不了），不含告知医师本人。
    // bizId 是病危通知单 id；上级审签完成 / 家属签收 / 作废时由 CriticalNoticeServiceImpl 闭环。
    // 与 sign（病历待补签）分码：同一张单在收件箱里不能既算补签又算复签，判重键也会互撞。
    NOTICE_REVIEW("notice-review", "病危通知上级审签"),
    // leave-overdue：请假单已登记离院、过了预计返回时间（含登记宽限）仍未做回院登记
    // → 投给患者科室护理岗（护士/护士长）核实。系统只知道「超时未销假」，不知道患者实际在哪，
    // 核实与联系由护士床旁/电话完成；回院登记后由 InpatientLeaveServiceImpl 按同一 bizId 闭环。
    LEAVE_OVERDUE("leave-overdue", "请假逾期未归核实"),

    /* ---------- 药房域 ---------- */
    DISPENSE("dispense", "待发药"),
    DRUG_AUDIT("drugaudit", "处方审核结果"),
    DRUG_STOCK("stock", "缺药库存预警"),

    /* ---------- 消毒供应域 ---------- */
    // cssd-recycle：临床/手术室护士发起器械包回收申请 → 投「去回收」待办给持 asset:cssd:edit 的供应室岗位。
    // bizId 是回收申请批次号（纯数字 yyyyMMdd+6 位流水），同一批多只包共用一条待办；
    // 该批次每只包都完成回收确认后由 CssdServiceImpl 闭环，缺件未收则保持待处理。
    CSSD_RECYCLE("cssd-recycle", "器械包待回收"),
    // cssd-sign：供应室灭菌合格发放 → 投「待签收」待办给包归属科室的在岗人员，谁当班谁签。
    // bizId 取器械包条码的数字段（CSSD20261222004 → 20261222004，11 位，避开雪花 id 的 JS 精度坑）；
    // 签收后由 CssdServiceImpl 按同一 bizId 闭环，包没签就一直挂着——这正是「东西到门口没人接」该被催的地方。
    CSSD_SIGN("cssd-sign", "器械包待签收"),
    // cssd-demand：排台定版 → 按术式目录挂的默认器械包带出需求单 → 投「待配包」待办给供应室。
    // bizId 取需求批次号（demand_group_no）的数字段，同一台手术多只包共用一条；
    // 该批次每只包都配好（status 不再是 0-待配包）后由 CssdDemandServiceImpl 闭环。
    // 与 cssd-recycle/cssd-sign 分码：那两条是「用完往回送」「送到了接一下」，这条是「手术还没开始，包得先备出来」，
    // 三者网关不同（术前需求 / 术后回收 / 到货签收），混成一码收件箱里会互相顶掉。
    CSSD_DEMAND("cssd-demand", "器械包待配包"),

    /* ---------- 病历域 ---------- */
    EMR_ARCHIVE("emr-arch", "病历归档超期"),
    EMR_QC("emr-qc", "病历质控问题"),
    // emr-draft-overdue：门诊病历就诊当日应完成，次日仍为草稿 → 催责任医生补写提交（24h 判重，提交后闭环）。
    EMR_DRAFT_OVERDUE("emr-draft-overdue", "病历草稿超时未提交"),
    // inpat-draft-overdue：住院文书草稿超过规范时限（入院记录24h/首次病程8h/手术记录24h/出院记录24h/转入记录24h）
    // → 催书写医生补写提交（24h 判重，提交后闭环；规范时限无节假日顺延）。
    INPAT_DRAFT_OVERDUE("inpat-draft-overdue", "住院文书草稿超时"),
    // inpat-discharge-missing：出院满 24 小时仍**一份出院记录都没有**（不是草稿超时——那条走 inpat-draft-overdue）
    // → 催主管医师补写并签名，同一轮在病案质控落一张 F08 单。分码的理由：两者收件人相同但处置口径不同
    // （一个是"把草稿交上去"，一个是"这患者压根没写"），混成一码会让收件箱里后一条把前一条顶掉。
    INPAT_DISCHARGE_MISSING("inpat-discharge-missing", "出院记录超时未建"),
    // emr-draft-handover：医生离岗/调离后名下草稿移交上级或质控岗代补 → 待办投给承接人，代补提交后闭环。
    EMR_DRAFT_HANDOVER("emr-draft-handover", "病历草稿移交代补"),
    // emr-correction：已提交/归档病历的更正申请 → 科室初审、医务终审，批准后授权回写并全程留痕。
    EMR_CORRECTION("emr-correction", "病历更正申请"),
    // emr-rework：环节质控（三级质控流转）退回 → 病历转「待整改」，待办投给书写医生，
    // 就地改完提交即闭环。与 emr-qc 分码：emr-qc 是机器质控出的问题清单（通知型，不需要办结），
    // 这一条是必须有人改的待办（task），混成一码会让收件箱看不出哪条要动病历。
    EMR_REWORK("emr-rework", "病历质控退回整改"),
    ARCHIVE_BORROW("arch-borrow", "病案借阅超期"),
    CODE_TASK("code-task", "编码任务退修"),
    INFECTIOUS_REPORT("infectious-report", "传染病报卡时限预警"),
    // chronic-review：慢病档案到期前 30 天 → 催认定医生复审续期（7 天判重，复审后闭环）。
    // 过期即失去长处方资格，所以这条待办不是提醒看看，是「续期或作废」二选一。
    CHRONIC_REVIEW("chronic-review", "慢病档案到期复审"),

    /* ---------- 电子签名域 ---------- */
    SIGN("sign", "签名待办提醒"),
    // sign-cert：证书吊销后的双向待办。业务吊销（医务科）→ 通知信息科重办；
    // 应急吊销（信息科）→ 通知医务科补备案。与 sign 分码，避免 certId 与病历 recordId 撞判重键。
    SIGN_CERT("sign-cert", "证书处置待办"),
    EMP_QUALIFICATION("emp-qual", "资格证书到期预警"),
    // sign-review：人事异动触发的签名资格复核（bizId 是员工ID）→ 医务科决定保留/吊销
    SIGN_REVIEW("sign-review", "签名资格复核"),

    /* ---------- 财务医保域 ---------- */
    SETTLE("settle", "医保结算结果"),
    ARREARS("arrears", "欠费提醒"),
    // drg-ungrouped：出院病案未入组（主诊断未编码 / 编码未命中病组 / 官方歧义组）→ 投给病案编码员，
    // 闭环动作是「补录 ICD 后重跑入组」，重跑出组即由 DrgRegroupTrigger 自动置已处理。
    // 与 code-task 分码：code-task 是编码任务退修（临床发起的退修单），这里是 DRG 自动链路的补编码待办，
    // 混成一条码会让收件箱里两种处置口径互相顶掉。
    DRG_UNGROUPED("drg-ungrouped", "DRG 未入组待补编码"),
    // ins-reconcile：医保报盘 T+1 日对账账不平（本地结算账单 vs 局端 3201/3202）→ 投给持
    // finance:insurance:edit 的经办岗，处置动作是到医保结算页逐笔勾对。与 settle 分码：
    // settle 是单笔结算的结果通知，这里是整账口径的差异；混成一码会让单笔结算消息把日对账顶掉。
    // bizId 取账期日 yyyyMMdd —— 同一账期反复告警归同一条，补平后按同一 bizId 闭环。
    INSURANCE_RECONCILE("ins-reconcile", "医保对账差异"),
    INSURANCE_CHRONIC_APPLY("ins-chronic-apply", "慢特病待遇申请"),

    /* ---------- 系统域 ---------- */
    NOTICE("notice", "系统公告"),
    // duty-coord：发给「当日总值班」的全院协调待办（sql/169）。
    // 触发点三个：①急诊候诊/留观升级阶梯走完仍没人接 ②床位跨科调配 ③双向转诊待确认超时。
    // 收件人是 DutyRosterService.current() 解析出来的那个人，不是科室、不是静态配置。
    DUTY_COORD("duty-coord", "全院协调"),
    // duty-call：临床二/三线听班呼叫（sql/297）。
    // 收件人是当班听班医生（biz_duty_roster 排班上、点位 attend_mode=2），
    // 不是岗位、不是全科室 —— 听班是「叫这一班的那个人」，叫科室等于没叫。
    // 待办型：闭环动作是「到岗应答」，点已读不算到岗。
    DUTY_CALL("duty-call", "听班呼叫"),
    // duty-call-esc：听班呼叫到岗超时 → 升级给上一层级（三线/科主任/总值班）。
    // 与 duty-call 分码：升级是给「更高级别的人」的，原被叫人仍要看到自己那条呼叫，
    // 混成一条码会让收件箱里原被叫人的待办被升级通知顶掉。
    DUTY_CALL_ESC("duty-call-esc", "听班呼叫超时升级"),
    // flow-task：工作流待办催办（手动催办 + 节点超时自动催办）。bizId 是 biz_flow_task.id，
    // 收件人是该节点候选人里解析出的在职员工，不是科室、不是角色编码。
    FLOW_TASK("flow-task", "流程待办催办"),
    // perm-apply：权限申请。bizId 是 sys_perm_apply.id。两个方向共用这一码：
    // ① 提交后提醒审批人（待办型，闭环动作是审批/驳回）
    // ② 到期前 3 天与回收结果提醒申请人（通知型，handle_status=NULL）
    PERM_APPLY("perm-apply", "权限申请");

    private final String type;
    private final String desc;

    BizTypeEnum(String type, String desc) {
        this.type = type;
        this.desc = desc;
    }


    public static BizTypeEnum getByType(String type) {
        if (type == null) {
            return null;
        }
        for (BizTypeEnum e : values()) {
            if (e.getType().equals(type)) {
                return e;
            }
        }
        return null;
    }

    /**
     * 紧急度合法值校验（消息通知.severity 口径，见 sql/70）。
     * 发送方传非法值时由 {@code SysMessageServiceImpl} 兜底为 info，不能让脏码值进排序。
     */
    public static boolean isValidSeverity(String severity) {
        return "info".equals(severity) || "warning".equals(severity) || "urgent".equals(severity);
    }
}
