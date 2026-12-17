package com.his.common.enums;

import com.his.common.util.TextUtil;

/**
 * 病历形式质控规则清单。
 */
public enum QcRuleEnum {

    // 完整性

    C01("C01", "主诉缺失或仅有占位内容", QcDimensionEnum.COMPLETENESS, QcSeverityEnum.FATAL,
            QcScopeEnum.OUTPATIENT_AND_ENTRY, "主诉", false,
            "按「症状 + 持续时间」补写主诉，不要只写「主诉」或「无」",
            "《病历书写基本规范》第三条：主诉指促使患者就诊的主要症状（或体征）及持续时间"),

    C02("C02", "现病史缺失或仅有占位内容", QcDimensionEnum.COMPLETENESS, QcSeverityEnum.FATAL,
            QcScopeEnum.OUTPATIENT_AND_ENTRY, "现病史", false,
            "补写发病情况、症状演变、伴随症状、诊疗经过与一般情况",
            "《病历书写基本规范》第四条：现病史是病历的核心内容，不得以「无」代替"),

    C03("C03", "既往史缺失或仅有占位内容", QcDimensionEnum.COMPLETENESS, QcSeverityEnum.MAJOR,
            QcScopeEnum.OUTPATIENT_AND_ENTRY, "既往史", true,
            "补写既往疾病史、手术外伤史、输血史、传染病史；确无者写「无」",
            "《病历书写基本规范》第五条：既往史须逐项记录，写「无」视为已记录"),

    C04("C04", "过敏史缺失或仅有占位内容", QcDimensionEnum.COMPLETENESS, QcSeverityEnum.FATAL,
            QcScopeEnum.OUTPATIENT_AND_ENTRY, "过敏史", true,
            "逐条写明过敏药物/食物及反应；确无者必须显式写「无过敏史」",
            "用药安全前置项：biz_inpatient_record.allergy_history 表注释明确要求不得留空代替「否认」"),

    C05("C05", "诊断缺失或仅有占位内容", QcDimensionEnum.COMPLETENESS, QcSeverityEnum.FATAL,
            QcScopeEnum.OUTPATIENT_AND_ENTRY, "诊断", false,
            "写出本次就诊的完整诊断；不能只写「待查」而不给出方向",
            "《病历书写基本规范》第十四条"),

    C06("C06", "有诊断名称但缺 ICD 编码", QcDimensionEnum.COMPLETENESS, QcSeverityEnum.MAJOR,
            QcScopeEnum.OUTPATIENT_AND_ENTRY, "诊断编码", false,
            "通过 ICD 编码推荐或人工补录诊断编码，否则病案首页与 DRG 无法入组",
            "医保结算清单与 DRG/DIP 分组均以编码为依据，只有名称无法入组"),

    C07("C07", "诊疗计划缺失或仅有占位内容", QcDimensionEnum.COMPLETENESS, QcSeverityEnum.MAJOR,
            QcScopeEnum.OUTPATIENT_AND_ENTRY, "诊疗计划", false,
            "写明检查计划、治疗用药、复诊安排；「遵医嘱」不是诊疗计划",
            "《病历书写基本规范》第十四条：须有诊疗计划或处理意见"),

    C08("C08", "未记录书写医生", QcDimensionEnum.COMPLETENESS, QcSeverityEnum.MAJOR,
            QcScopeEnum.ALL, "书写医生", false,
            "补记书写医生；无签名病历不得归档",
            "三级医院评审要求病历须有医师签名，无签名病历属缺陷病历"),

    C09("C09", "记录类文书缺正文", QcDimensionEnum.COMPLETENESS, QcSeverityEnum.FATAL,
            QcScopeEnum.INPATIENT_NOTE, "正文", false,
            "补写该文书的正文内容；病程记录须记录病情变化与诊疗措施",
            "《病历书写基本规范》第八条及第三章：病程记录等不得为空文书"),

    // 规范性

    F01("F01", "主诉缺少症状持续时间", QcDimensionEnum.REGULARITY, QcSeverityEnum.MAJOR,
            QcScopeEnum.OUTPATIENT_AND_ENTRY, "主诉", false,
            "主诉须写为「症状 + 持续时间」，如「咳嗽发热4天」",
            "《病历书写基本规范》第三条：主诉必须包含持续时间"),

    F02("F02", "主诉含诊断性结论用语", QcDimensionEnum.REGULARITY, QcSeverityEnum.MAJOR,
            QcScopeEnum.OUTPATIENT_AND_ENTRY, "主诉", false,
            "主诉只写症状与体征，不写诊断结论；把「考虑肺炎」移到诊断栏",
            "主诉不得使用诊断用语，避免先入为主影响诊断思路"),

    F03("F03", "主诉有效长度不足", QcDimensionEnum.REGULARITY, QcSeverityEnum.MINOR,
            QcScopeEnum.OUTPATIENT_AND_ENTRY, "主诉", false,
            "主诉过于笼统（如「头疼」「不适」），补充具体症状部位、性质与持续时间",
            "主诉需能支撑诊断推理，过短无法体现就诊原因"),

    F04("F04", "文书标题未填写", QcDimensionEnum.REGULARITY, QcSeverityEnum.MINOR,
            QcScopeEnum.INPATIENT, "文书标题", false,
            "补写文书标题，如「2016-05-12 主任医师查房记录」",
            "biz_inpatient_record.record_title 表注释：默认取类型文案，可自定"),

    F05("F05", "门诊病历未记录就诊科室或就诊日期", QcDimensionEnum.REGULARITY, QcSeverityEnum.MINOR,
            QcScopeEnum.OUTPATIENT, "就诊信息", false,
            "补记就诊科室与就诊日期，否则无法归集到科室质控统计",
            "门诊病历须载明就诊科室与就诊时间，用于科室质控与统计"),

    // 时限性（住院）

    F06("F06", "入院记录未在 24 小时内完成", QcDimensionEnum.REGULARITY, QcSeverityEnum.MAJOR,
            QcScopeEnum.INPATIENT, "入院记录完成时限", false,
            "入院记录须在入院后 24 小时内完成；超时须在病程记录中说明原因并尽快补记",
            "《病历书写基本规范》第十一条：入院记录应在患者入院后 24 小时内完成"),

    F07("F07", "首次病程记录未在 8 小时内完成", QcDimensionEnum.REGULARITY, QcSeverityEnum.MAJOR,
            QcScopeEnum.INPATIENT, "首次病程完成时限", false,
            "首次病程记录须在入院后 8 小时内完成，内容含病例特点、拟诊讨论与诊疗计划",
            "《病历书写基本规范》第十二条：首次病程记录应在患者入院后 8 小时内完成"),

    F08("F08", "出院记录未在出院后 24 小时内完成", QcDimensionEnum.REGULARITY, QcSeverityEnum.MAJOR,
            QcScopeEnum.INPATIENT, "出院记录完成时限", false,
            "出院记录须在出院后 24 小时内完成，写明入院情况、诊疗经过、出院诊断与出院医嘱",
            "《病历书写基本规范》第十三条：出院记录应在患者出院后 24 小时内完成"),

    F09("F09", "文书提交滞后超过 48 小时", QcDimensionEnum.REGULARITY, QcSeverityEnum.MINOR,
            QcScopeEnum.INPATIENT, "文书提交时限", false,
            "文书完成后应及时提交；长时间挂草稿会绕过上级审核与归档",
            "《电子病历应用管理规范（试行）》要求电子病历在规定时限内完成并提交，不得长期滞留草稿态"),

    // 病案首页

    F10("F10", "病案首页主诊断未填写", QcDimensionEnum.COMPLETENESS, QcSeverityEnum.FATAL,
            QcScopeEnum.INPATIENT, "首页主诊断", false,
            "在病案首页补填主要诊断；主诊断缺失时 DRG/DIP 无法入组，属否决项",
            "《住院病案首页数据填写质量规范（暂行）》：主要诊断是首页核心必填项，直接决定分组入组"),

    F11("F11", "病案首页主诊断缺 ICD 编码", QcDimensionEnum.COMPLETENESS, QcSeverityEnum.MAJOR,
            QcScopeEnum.INPATIENT, "首页主诊断编码", false,
            "为主诊断选择 ICD-10 编码；只有名称的首页不能用于结算清单与分组",
            "医保结算清单与 DRG/DIP 分组均以 ICD 编码为入组依据"),

    F12("F12", "病案首页入院途径未填写", QcDimensionEnum.COMPLETENESS, QcSeverityEnum.MAJOR,
            QcScopeEnum.INPATIENT, "入院途径", false,
            "补填入院途径（急诊/门诊/转院/其他）；入院登记时未选途径的须在首页补齐",
            "《住院病案首页数据填写质量规范（暂行）》：入院途径为必填项"),

    F13("F13", "已出院但病案首页离院方式未填写", QcDimensionEnum.COMPLETENESS, QcSeverityEnum.MAJOR,
            QcScopeEnum.INPATIENT, "离院方式", false,
            "出院时须填写离院方式（医嘱离院/转院/死亡/自动离院等），未填的首页不得归档",
            "《住院病案首页数据填写质量规范（暂行）》：离院方式为必填项，且与死亡标志存在逻辑关联"),

    F14("F14", "已提交病历未完成电子签名", QcDimensionEnum.REGULARITY, QcSeverityEnum.MAJOR,
            QcScopeEnum.INPATIENT, "电子签名", false,
            "由书写医师完成电子签名后再提交；未签名的电子病历不具备法律效力，不得归档",
            "《电子病历应用管理规范（试行）》：电子病历须经可靠电子签名确认，未签名病历不得作为归档病案"),

    // 逻辑性

    L01("L01", "性别与诊断矛盾", QcDimensionEnum.LOGIC, QcSeverityEnum.FATAL,
            QcScopeEnum.ALL, "性别", false,
            "核对患者性别与诊断；若为录入错误请更正性别或诊断",
            "诊断必须与患者性别一致，是病案质控的经典单否项"),

    L02("L02", "生命体征数值超出医学取值范围", QcDimensionEnum.LOGIC, QcSeverityEnum.FATAL,
            QcScopeEnum.ALL, "生命体征", false,
            "核对体温/脉搏/呼吸/血压记录值，超出可存活范围必为录入错误",
            "体温 34.0~43.0℃、脉搏 20~250 次/分、呼吸 5~60 次/分、收缩压 40~300mmHg"),

    L03("L03", "血压数值矛盾", QcDimensionEnum.LOGIC, QcSeverityEnum.FATAL,
            QcScopeEnum.ALL, "血压", false,
            "核对血压记录顺序，收缩压必须大于舒张压",
            "收缩压 ≤ 舒张压属于不可能的生理状态，必为录入错误"),

    L04("L04", "记录时间晚于提交时间", QcDimensionEnum.LOGIC, QcSeverityEnum.MAJOR,
            QcScopeEnum.INPATIENT, "记录时间", false,
            "核对文书记录时间与提交时间，记录时间不应晚于提交时间",
            "时间序矛盾说明该文书声称记录的内容在提交时尚未发生"),

    L05("L05", "文书已归档但未记录提交时间", QcDimensionEnum.LOGIC, QcSeverityEnum.FATAL,
            QcScopeEnum.INPATIENT, "提交时间", false,
            "补记提交时间或退回文书状态，归档必须经过提交",
            "归档是提交的后续状态，未经提交即归档说明状态机被绕过"),

    L06("L06", "归档时间早于提交时间", QcDimensionEnum.LOGIC, QcSeverityEnum.MAJOR,
            QcScopeEnum.INPATIENT, "归档时间", false,
            "核对归档与提交时间；归档不可能发生在提交之前",
            "时间序矛盾，说明两个时间戳至少有一个不可信"),

    L07("L07", "年龄与诊断矛盾", QcDimensionEnum.LOGIC, QcSeverityEnum.FATAL,
            QcScopeEnum.ALL, "年龄", false,
            "核对患者年龄与诊断；新生儿期、婴幼儿期、老年期诊断有明确适用范围，跨范围多为选错诊断或年龄录入错误",
            "诊断的适用年龄区间由规则库（biz_qc_rule_term.age_min/age_max）配置，患者年龄落在区间外即命中；年龄按岁取整判定，14 岁整仍在「0~14 岁」内"),

    L08("L08", "互斥诊断同时出现", QcDimensionEnum.LOGIC, QcSeverityEnum.FATAL,
            QcScopeEnum.ALL, "诊断", false,
            "核对诊断列表；互相排斥的两条诊断不可能同时成立于一次就诊，删掉非本次的那条",
            "互斥诊断对配置在规则库（biz_qc_rule_term.target_term 为对方诊断），如糖尿病与低血糖、高血压与低血压"),

    L09("L09", "同一病历重复录入诊断", QcDimensionEnum.LOGIC, QcSeverityEnum.MINOR,
            QcScopeEnum.ALL, "诊断", false,
            "删除重复的那条诊断；名称完全相同的诊断只保留一条",
            "重复诊断会让病案首页其他诊断、DRG 并发症统计重复计数"),

    L10("L10", "主要诊断不能作为主诊", QcDimensionEnum.LOGIC, QcSeverityEnum.FATAL,
            QcScopeEnum.INPATIENT, "首页主诊断", false,
            "改用明确的疾病诊断作主要诊断；症状、体征、Z 码（非疾病状态）不能作为住院主要诊断",
            "《住院病案首页数据填写质量规范（暂行）》：主要诊断原则上应选择本次住院对健康危害最大、消耗医疗资源最多的疾病，症状性（R00-R99）与 Z 码不作为主诊"),

    L11("L11", "科室与患者性别矛盾", QcDimensionEnum.LOGIC, QcSeverityEnum.FATAL,
            QcScopeEnum.OUTPATIENT_AND_ENTRY, "就诊科室", false,
            "核对就诊科室与患者性别；男性不应在妇科/产科就诊，女性不应在男科就诊",
            "科室适配规则由规则库（term_type=DEPT）配置，term_gender 表示该科室适用的患者性别"),

    L12("L12", "患者年龄与就诊科室不符", QcDimensionEnum.LOGIC, QcSeverityEnum.MINOR,
            QcScopeEnum.OUTPATIENT_AND_ENTRY, "就诊科室", false,
            "核对患者年龄与就诊科室；成人在儿科长期随访属正常，此条只提示不阻断",
            "儿科/新生儿科有明确年龄范围，超出范围多为选错科室，但存在成人先心病、血液病等长期随访情形，故只给提示"),

    L13("L13", "过敏史与处方用药矛盾", QcDimensionEnum.LOGIC, QcSeverityEnum.FATAL,
            QcScopeEnum.ALL, "过敏史", false,
            "更换为不过敏的药品，或核对过敏史是否记错；同类用药属明确医疗风险",
            "过敏史是用药安全前置项：过敏原与处方药品同类时结诊即拦，成对关系配在规则库（term 过敏原 / target_term 药品关键词）；住院侧比的是出院用药指导"),

    L14("L14", "检查项目与患者性别矛盾", QcDimensionEnum.LOGIC, QcSeverityEnum.FATAL,
            QcScopeEnum.OUTPATIENT, "检查项目", false,
            "删除异性专属检查项目或改开对应性别的项目",
            "项目适配规则由规则库配置（term 项目名关键词，term_gender 为该项目的适用性别），男性开子宫附件、女性开前列腺视为选错项目"),

    L15("L15", "既往史与患者性别矛盾", QcDimensionEnum.LOGIC, QcSeverityEnum.MAJOR,
            QcScopeEnum.OUTPATIENT_AND_ENTRY, "既往史", true,
            "核对既往史与患者性别；男性不应有妊娠、分娩、月经、子宫手术史",
            "既往史与性别矛盾多为套用模板未改（男性病历保留妇科史模板），属病案质控常见缺陷");

    private final String code;

    private final String name;

    private final QcDimensionEnum dimension;

    private final QcSeverityEnum severity;

    private final QcScopeEnum scope;

    private final String fieldName;

    /**
     * 该字段是否属于「史」类 —— 允许写「无」，只禁止留空或留模板残渣。
     * 这是引擎选择占位判定的开关，不是展示字段。
     */
    private final boolean historyField;

    private final String suggestion;

    private final String basis;

    QcRuleEnum(String code, String name, QcDimensionEnum dimension, QcSeverityEnum severity, QcScopeEnum scope,
               String fieldName, boolean historyField, String suggestion, String basis) {
        this.code = code;
        this.name = name;
        this.dimension = dimension;
        this.severity = severity;
        this.scope = scope;
        this.fieldName = fieldName;
        this.historyField = historyField;
        this.suggestion = suggestion;
        this.basis = basis;
    }

    /**
     * 按编码取规则，取不到即返 null（调用方负责报错，不做静默兜底）
     */
    public static QcRuleEnum fromCode(String code) {
        if (!TextUtil.hasText(code)) {
            return null;
        }
        for (QcRuleEnum rule : values()) {
            if (rule.code.equalsIgnoreCase(code.trim())) {
                return rule;
            }
        }
        return null;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public QcDimensionEnum getDimension() {
        return dimension;
    }

    public QcSeverityEnum getSeverity() {
        return severity;
    }

    public QcScopeEnum getScope() {
        return scope;
    }

    public String getFieldName() {
        return fieldName;
    }

    public boolean isHistoryField() {
        return historyField;
    }

    public String getSuggestion() {
        return suggestion;
    }

    public String getBasis() {
        return basis;
    }
}
