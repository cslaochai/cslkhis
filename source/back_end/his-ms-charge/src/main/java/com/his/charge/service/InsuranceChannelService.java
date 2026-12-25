package com.his.charge.service;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface InsuranceChannelService {

    Receipt send(OutboundMessage message);

    List<RemoteSettlement> queryDayBill(LocalDate billDate);

    /**
     * 参保核验：向医保局端查参保状态（对齐真实 HIS 的联网参保查询，走国标 1101 人员基本信息获取）。
     *
     * <p>只在<b>结算那一刻</b>调用一次 —— 挂号不查、登记不查，避免患者还没走到付费环节
     * 就被参保状态挡住。新增挂号只登记，缴不缴得起、报不报得了，付款时才见分晓。
     *
     * <p>实名核验口径：入参同时带患者主档的身份证/姓名用于防冒名。
     * <ul>
     *   <li>主档有身份证 → 身份证是实名金标准，按身份证查参保（查无即未参保）；</li>
     *   <li>主档无身份证 → 按卡号查参保，命中后比对姓名，不一致判「身份不符」。</li>
     * </ul>
     * mock 通道没有医保平台可查，恒返回「查无参保」。
     *
     * <p>查无参保 / 停保 / 身份不符 / 平台不可用 → found=false 或 active=false，
     * 结算侧据此<b>静默按自费原价收</b>，不拦单（见 SettlementBillServiceImpl#resolveInsurance）。
     */
    InsuredStatus checkInsured(String insuranceNo, String idCard, String name);

    /**
     * 待遇检查（国标 2001 人员待遇享受检查）：核验「这次能不能报」。
     *
     * <p>与 {@link #checkInsured} 的分工：1101 只回答「人在不在保、参保地是哪」，
     * 2001 回答「按这个医疗类别，待遇是否成立」——异地人员有没有生效备案、慢特病有没有认定，
     * 都由它给出结论和原因。入院登记与出院结算各调一次，用于落待遇快照与放行判定。
     *
     * <p>平台不可用与「明确不享受」必须分开：前者是链路故障（{@code platformUnavailable=true}），
     * 后者是医保侧的确定结论（带 reason）。调用方对两者都按自费处理，但台账要能区分。
     *
     * @param insuranceNo 医保号/参保卡号（可为空）
     * @param idCard      身份证号（实名金标准，可为空）
     * @param medType     医疗类别：11-普通门诊 14-门诊慢特病 21-普通住院
     * @param diseCode    病种编码（仅慢特病需要，可为空）
     */
    TreatyStatus checkTreaty(String insuranceNo, String idCard, String medType, String diseCode);

    /**
     * 门诊挂号（国标 2201）：向医保局端登记本次门诊就诊，取回就医登记号 mdtrt_id。
     *
     * <p>为什么必须有这一步：2204 门诊明细、2206 预结算、2207 结算里的 mdtrt_id 是关联本次就诊的键，
     * 由 2201 下发。不发 2201 就只能把门诊报文的 mdtrt_id 留空，医保端稽核时对不上人。
     *
     * <p>失败不阻断挂号：患者号已经挂上，登记失败按自费出账，由窗口事后补登（与住院 2401 同口径）。
     */
    RegistResult outpatientRegist(RegistRequest request);

    /**
     * 挂号撤销（国标 2202）：退号时把医保端那条门诊就医登记撤掉。
     *
     * <p>顺序要求：先 2208 冲正已结算的个账、再 2202 撤登记；登记撤了再冲正会找不到原单。
     * 撤销失败必须让退号失败——登记还在医保端，等于患者名下挂着一次不存在的就诊。
     */
    Receipt cancelRegist(String mdtrtId, String certno, String tradeNo, String reason);

    /**
     * 费用明细撤销：门诊 2205、住院 2302。退费时把已上传的明细从医保端撤掉，
     * 否则医保端明细与结算金额对不上，稽核会判「多记费用」。
     *
     * @param medType 11-门诊（2205） 21-住院（2302）
     */
    Receipt cancelDetail(String medType, String mdtrtId, String tradeNo, String reason);

    /**
     * 门诊就诊信息上传（国标 2203）：医师叫号接诊时把本次就诊的诊断、科室、接诊医生补报医保端。
     *
     * <p>真实业务里 2203 在接诊后、开单收费前上送：医保端要靠它把 mdtrt_id 与诊断绑定，
     * 2206 预结算才按诊断算待遇（有无门诊慢特病、是否限制定点），稽核也按诊断核对费用合理性。
     *
     * <p>失败不阻断接诊：医生已经在看病人了，事后补传即可，只记告警。
     */
    Receipt uploadVisit(String mdtrtId, String certno, String deptName, String drName,
                        String diagCode, String diagName, String tradeNo);

    /**
     * 入院办理（国标 2401）：向医保局端登记本次住院，取回就医登记号 mdtrt_id。
     *
     * <p>mdtrt_id 是后续 2301 明细上传、2303 预结算、2304 结算的关联键，真实 HIS 必须落库。
     * 这里失败不阻断入院（患者已在住院处），由调用方降级为「医保登记待补」。
     */
    AdmissionResult admInpatient(String insuranceNo, String idCard, String psnName,
                                 LocalDateTime admTime, String deptName, String bedNo,
                                 String drName, String diagCode);

    /**
     * 出院办理（国标 2402）：把 mdtrt_id 对应登记翻成已出院。
     */
    AdmissionResult dchgInpatient(String mdtrtId, String idCard, LocalDateTime dchgTime);

    /**
     * 费用明细上传：门诊走 2204、住院走 2301。上送即记账，失败不阻断结算
     * （真实链路允许先结算后补明细，但明细缺失会在医保端稽核出来，故仍要留痕）。
     *
     * @param medType 11-门诊 21-住院
     */
    boolean uploadDetail(String medType, String mdtrtId, String idCard, List<FeeItem> items);

    /**
     * 2206 门诊预结算（HIS 收费窗口实时调，医保平台算 splits，不落库）。
     *
     * <p>在收款弹层「医保个账」档点一下就调，返回统筹/个账/现金 splits 给收费员核对。
     * 与 {@link #checkInsured} 的区别：checkInsured 只查人在不在，这里连费用一起算。
     *
     * <p>预结算是只读试算：不扣款、不锁额度，结果只是参考快照。个账为参保人全局共享，
     * 患者在别家机构同时就医扣账属正常并发，最终金额一律以 {@link #formalSettle} 返回为准。
     */
    SettleSplit preSettle(SettleRequest request);

    /**
     * 2207 门诊正式结算（HIS 收费窗口实时调，医保平台当场扣个账、出医保结算单号）。
     *
     * <p>收费员核对 splits 后点「确认医保结算」调一次；同一 tradeNo 幂等。
     * 成功后 HIS 侧只需再收 {@link SettleSplit#cashPay} 那段现金/扫码。
     */
    SettleSplit formalSettle(SettleRequest request);

    /**
     * 撤销医保侧实时结算（2208 门诊结算撤销）：不确定态确认专用。
     *
     * <p>2207 结算超时等不确定失败后，请求可能已到医保侧扣了个账，HIS 不能无条件按失败降自费
     * （否则医保扣了 + 患者又付现金 = 双收）。发 2208 按 origTradeNo 冲正：
     * <ul>
     *   <li>回执成功 = 医保侧有单已冲正（个账已退回），此后降自费安全；</li>
     *   <li>回执「原上传流水不存在」= 医保侧根本没扣，降自费安全（按 errMsg 识别）；</li>
     *   <li>通道失败 = 医保侧状态仍未知，调用方必须保持不确定、禁止降级。</li>
     * </ul>
     */
    Receipt cancelRealtimeSettle(String origTradeNo, String tradeNo, String reason);

    /**
     * 住院结算撤销（国标 2305）：住院已结算单据整单退费时必须先撤结算，再撤明细（2302）。
     *
     * <p>与门诊 2208 同构，区别只在报文编号与业务口径：住院结算是一段住院期间的总账，
     * 不撤结算就撤明细，医保端会判「结算金额与明细不符」。
     */
    Receipt cancelInpatientSettle(String origTradeNo, String tradeNo, String reason);

    /**
     * 明细审核事前分析（国标 3101）：结算前把待结算明细送医保端规则库过一遍。
     *
     * <p>真实医保把「目录外项目、超限价、限适应症、重复收费」这类规则放在局端，
     * 医院在收费前调 3101 拿风险提示（result=1 表示有命中），窗口据此提示患者或改单。
     *
     * <p>本端只取条数与首条提示，作为 warnMsg 回给调用方；失败不阻断结算——
     * 事前审核是「建议」，医保结算才是资金事实。
     */
    Receipt precheck(String medType, String mdtrtId, String certno, String patientName, List<FeeItem> items);

    /**
     * 人员慢特病备案查询（国标 5301）：门诊结算前先确认这个患者有没有慢特病备案。
     *
     * <p>有备案的门特患者要按门特待遇结算，按普通门诊报会少报、事后还得手工冲正；
     * 查询结果放在回执的 warnMsg 里（"慢特病备案 N 条：病种…"，无备案为空）。
     * 这是待遇判断依据、不是拦截条件：查不到或局端报错都只留痕，不阻断结算。
     */
    Receipt queryChronic(String certno, String insuranceNo, String psnName);

    /**
     * 医药机构费用结算对总账（国标 3201）：按账期日取医保端汇总（笔数 + 总额 + 统筹）。
     *
     * <p>3201 是「总账」、3202 是「明细」，日对账两个都要：先用 3201 确认医保端这一天认多少笔多少钱，
     * 再用 3202 逐笔勾对。只拉明细不比总账，会漏掉「医保端整批少一天」这种系统性问题。
     */
    RemoteDaySum dayBillSum(LocalDate billDate);

    /**
     * 3201 总账回执：一天一行汇总。
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RemoteDaySum implements Serializable {
        private Integer count;
        private BigDecimal totalAmount;
        private BigDecimal insurancePay;
    }

    @Data
    @NoArgsConstructor
    public static class InsuredStatus implements Serializable {
        /**
         * 参保库是否查到此卡号
         */
        private boolean found;
        /**
         * 参保状态是否正常（1-正常参保）
         */
        private boolean active;
        /**
         * 险种（城镇职工医保/城乡居民医保/公费医疗）
         */
        private String insuranceType;
        /**
         * 参保人姓名
         */
        private String name;
        /**
         * 异常说明（未参保/停保/医保平台不可用时的原因）
         */
        private String errMsg;
        /**
         * 参保地（中文名，如 长沙市/株洲市）
         */
        private String insuredArea;
        /**
         * 参保地行政区划（6 位，如 430100）
         */
        private String insuredAdmdvs;
        /**
         * 是否异地参保（参保地不是本市）
         */
        private boolean outArea;

        /**
         * 保留 5 参构造：参保核验的既有调用点只关心「人在不在」，不因新增参保地字段返工。
         */
        public InsuredStatus(boolean found, boolean active, String insuranceType, String name, String errMsg) {
            this.found = found;
            this.active = active;
            this.insuranceType = insuranceType;
            this.name = name;
            this.errMsg = errMsg;
        }
    }

    /**
     * 待遇检查结果（2001）：入院/出院判定用，不直接展示给患者。
     */
    @Data
    @NoArgsConstructor
    public static class TreatyStatus implements Serializable {
        /**
         * 医保侧是否明确给出「享受待遇」结论
         */
        private boolean entitled;
        /**
         * 医疗类别（11/14/21）
         */
        private String medType;
        /**
         * 不享受原因（entitled=false 且非平台故障时有值）
         */
        private String reason;
        /**
         * 平台是否不可用（true 时结论未知，不能据此记「不享受」）
         */
        private boolean platformUnavailable;
        /**
         * 是否异地参保
         */
        private boolean outArea;
        /**
         * 参保地
         */
        private String insuredArea;
        /**
         * 备案类型（异地长期居住/异地转诊等）
         */
        private String filingType;
        /**
         * 就医地
         */
        private String filingArea;
        private String filingBegin;
        private String filingEnd;
        private String chronicCode;
        private String chronicName;
        private String chronicEnd;
    }

    /**
     * 住院登记办理结果（2401/2402）：mdtrt_id 是医保端就医登记号，为空表示登记失败。
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AdmissionResult implements Serializable {
        private boolean ok;
        private String mdtrtId;
        private String errMsg;
    }

    /**
     * 门诊挂号（2201）入参：身份 + 就诊信息，够医保端建一条门诊就医登记。
     */
    @Data
    @NoArgsConstructor
    public static class RegistRequest implements Serializable {
        /**
         * HIS 侧挂号流水号（唯一，医保端按它幂等）
         */
        private String tradeNo;
        private String registNo;
        /**
         * 身份证号：医保实名核验金标准，为空时 2201 必然失败
         */
        private String idCard;
        private String insuranceNo;
        private String psnName;
        /**
         * 就诊时间（挂号对应的就诊日，不是建单时间）
         */
        private LocalDateTime visitTime;
        private String deptName;
        private String drName;
        /**
         * 医疗类别：11-普通门诊 14-门诊慢特病
         */
        private String medType;
    }

    /**
     * 门诊挂号（2201）结果：mdtrtId 是医保端下发的就医登记号，为空表示登记失败。
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RegistResult implements Serializable {
        private boolean ok;
        private String mdtrtId;
        private String psnNo;
        private String errMsg;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OutboundMessage implements Serializable {
        /**
         * 医保接口编号：4101-结算信息上传 4102-结算信息撤销
         */
        private String msgType;
        /**
         * HIS 侧流水号（唯一）
         */
        private String tradeNo;
        /**
         * 报文全文 JSON
         */
        private String payload;
    }

    @Data
    @NoArgsConstructor
    public static class Receipt implements Serializable {
        /**
         * 四参快捷构造：老调用点不关心 warnMsg，保持签名稳定
         */
        public Receipt(boolean success, String receiptNo, String replyPayload, String errMsg) {
            this(success, receiptNo, replyPayload, errMsg, null);
        }

        public Receipt(boolean success, String receiptNo, String replyPayload, String errMsg, String warnMsg) {
            this.success = success;
            this.receiptNo = receiptNo;
            this.replyPayload = replyPayload;
            this.errMsg = errMsg;
            this.warnMsg = warnMsg;
        }

        private boolean success;
        /**
         * 医保端回执编号
         */
        private String receiptNo;
        /**
         * 回执报文全文 JSON
         */
        private String replyPayload;
        /**
         * 失败原因（success=false 时有值）
         */
        private String errMsg;
        /**
         * 提示信息（success=true 时也可能有值）：如 3101 事前审核命中的风险条数
         */
        private String warnMsg;
        /**
         * 3101 事前审核命中明细（逐条）。落库为 biz_yb_precheck_result，
         * 结算前回给前端逐条展示，结算后按 rule_code 与局端扣款对账。
         */
        private java.util.List<com.his.charge.vo.YbPrecheckHitVO> hits;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RemoteSettlement implements Serializable {
        private String tradeNo;
        private String settlementNo;
        private BigDecimal totalAmount;
        private BigDecimal insurancePay;
        private String receiptNo;
        /**
         * 医院账单号（3202 明细回传）：本地账单头与医保侧明细唯一的共同键，逐笔勾对靠它
         */
        private String billNo;
        /**
         * 就诊类型（1-门诊 2-住院）：3202 回执带 settle_type / med_type，
         * 缺失时按 HIS 交易号后缀（-2207 门诊结算 / -2304 住院结算）兜底。
         * 对账必须按它分组——门诊挂号与住院结算混在一起比，门诊未上送的单会整批变成「医保侧多出」。
         */
        private Integer encounterType;
        /**
         * 医保医疗类别码（med_type，原样存局端码值）
         */
        private String medType;
    }

    /**
     * 实时结算请求（2206/2207 共用）。
     * tradeNo 由 HIS 侧生成（账单号+时间戳），2207 幂等键。
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SettleRequest implements Serializable {
        private String tradeNo;
        private String billNo;
        /**
         * 就诊类型：1-门诊 2-住院
         */
        private String encounterType;
        private String idCard;
        private String insuranceNo;
        private String patientName;
        /**
         * 医保就医登记号（2401 下发）；住院结算 2303/2304 关联本次就诊的键，门诊为空
         */
        private String mdtrtId;
        private List<FeeItem> items;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FeeItem implements Serializable {
        private String ybCode;
        private String name;
        /**
         * 目录支付类别：甲 / 乙 / 丙
         */
        private String payClass;
        /**
         * 乙类先行自付比例（0~1）
         */
        private BigDecimal selfRatio;
        private BigDecimal price;
        private Integer qty;
    }

    /**
     * 实时结算返回（2206/2207 共用）。
     * infcode=0 成功；2207 成功时 receiptNo 有值。
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SettleSplit implements Serializable {
        private Integer infcode;
        private String tradeNo;
        /**
         * 医保结算单号（YBZ+yyyyMMdd+序列），2207 成功时回
         */
        private String receiptNo;
        private String insuranceType;
        private String name;
        private BigDecimal total;
        /**
         * 统筹支付（医保基金付）
         */
        private BigDecimal insurancePay;
        /**
         * 个账支付（从参保人个人账户扣）
         */
        private BigDecimal personalAccount;
        /**
         * 现金支付（患者当场掏）
         */
        private BigDecimal cashPay;
        /**
         * 个人自付总额（= 个账 + 现金）
         */
        private BigDecimal selfPay;
        private BigDecimal deductible;
        /**
         * 个账扣后余额
         */
        private BigDecimal accountBalanceAfter;
        private String warnMsg;
        private String errMsg;
        /**
         * 失败是否「不确定」：true = 请求可能已到医保侧并扣账（超时/连接中断），调用方必须先冲正确认再降级；
         * false/null = 确定失败（请求未达或医保明确拒绝），可直接按失败处理。
         */
        private Boolean uncertain;
        /**
         * 3101 事前审核命中明细（逐条）：窗口据此提示患者/医生，不拦结算。
         * 为空表示本次事前审核通过或未执行。
         */
        private java.util.List<com.his.charge.vo.YbPrecheckHitVO> precheckHits;
    }
}
