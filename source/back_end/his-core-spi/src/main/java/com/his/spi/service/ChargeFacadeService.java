package com.his.spi.service;

import com.his.spi.dto.BillPayDTO;
import com.his.spi.dto.FeeBookDTO;
import com.his.spi.vo.BillBriefVO;
import com.his.spi.vo.BillItemVO;
import com.his.spi.vo.BizSettlementBillVO;
import com.his.spi.vo.ArrearsControlCheckResultVO;
import com.his.spi.vo.CancelCommandVO;
import com.his.spi.vo.FeeRecordVO;
import com.his.spi.vo.FeeTypeSumVO;
import com.his.spi.vo.InsuranceBriefVO;
import com.his.spi.vo.InsuredVerifyVO;
import com.his.spi.vo.PendingBillVO;
import com.his.spi.vo.PolicyPriceVO;
import com.his.spi.vo.RegistChargeCommandVO;
import com.his.spi.vo.SettlementStateVO;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 收费域对外提供的端口（依赖倒置，实现落在 his-charge）：
 * 记账/红冲、账单查询与收款、待缴账单、挂号费结算/退号联动、住院结算状态。
 *
 * <p>事务口径：除特别注明外，本端口方法<b>加入调用方事务</b>；
 * 需要"记账失败不拖垮主流程"的调用方自己用 {@code REQUIRES_NEW} 包一层。
 */
public interface ChargeFacadeService {

    // ---------- 政策价（价表权威，代码内不再存价格常量） ----------

    /** 门诊诊查费(普通门诊)：湘医保发〔2025〕58号附件1，四档 9/22/31/70 */
    String POLICY_OPD_CONSULT = "OPD_CONSULT";

    /** 急诊诊查费：国家价格项目 110200003，三档 10/23/33，先救治后付费 */
    String POLICY_EMG_CONSULT = "EMG_CONSULT";

    /**
     * 查政策价目（政策级 + 档位级属性一次拿齐）。
     *
     * <p>价格权威在价表（sys_charge_policy / sys_charge_policy_price），每次实时查库，
     * 价格管理页调价即时生效。
     *
     * @param policyCode 政策编码（{@link #POLICY_OPD_CONSULT} / {@link #POLICY_EMG_CONSULT}）
     * @param tierCode   档位码（1-普通 2-副主任 3-主任 4-知名专家，定义见 TitleTierMapping）
     * @return 价目单；<b>null = 价表缺行或政策/档位被停用</b>，调用方自行降级
     *         （急诊只 log 不记账不拦人；门诊价表缺行记 error 痕并 null 安全降级）
     */
    PolicyPriceVO policyPrice(String policyCode, Integer tierCode);

    // ---------- 医保目录类别 ----------

    /**
     * 按国家医保目录对照解析院内项目的医保目录类别（{@code FeeCatalogTypeEnum} 码值：0-自费 1-甲类 2-乙类 3-丙类）。
     *
     * <p>口径与医保明细上传一致：项目未对照、对照编码为空、或目录没填甲乙类 → <b>0-自费</b>；
     * 宁可少报，也绝不把未对照项目记成甲类让医保端拒付。调用方记账时用它写 L1.catalog_type。
     *
     * @param paymentItemType 收费项目大类（{@code PaymentItemTypeEnum}，如 7-治疗）
     * @param itemCode        院内项目编码（如 TR013）
     * @return 目录类别码，永不为 null
     */
    Integer resolveYbCatalogType(Integer paymentItemType, String itemCode);

    /**
     * 批量版：一次查一批院内项目编码的医保目录类别（开单下拉展示甲乙类/自费用）。
     *
     * @return itemCode → 目录类别码；未对照的编码不在 map 里，调用方按 0-自费兜底
     */
    Map<String, Integer> resolveYbCatalogTypes(Integer paymentItemType, Collection<String> itemCodes);

    // ---------- 参保核验（登记环节） ----------

    /**
     * 参保核验：向医保平台查参保状态，只回答「人在不在保」，不计算费用。
     *
     * <p>与结算时的核验是同一个医保接口，区别只在调用时机：入院登记/挂号登记用它提前把
     * 参保快照落到就诊记录上，后续统计能区分自费与医保；<b>不能拿它做拦截</b>——
     * 查无参保、停保、平台不可用一律由调用方降级放行（登记优先于收费）。
     *
     * @param insuranceNo 医保号/参保卡号（可为空）
     * @param idCard      身份证号（实名金标准，可为空）
     * @param name        患者姓名（用于卡号命中后的姓名比对）
     * @return 核验结果；平台不可用时返回 found=false 或抛出异常，调用方必须自行兜底
     */
    InsuredVerifyVO checkInsured(String insuranceNo, String idCard, String name);

    /**
     * 待遇检查（国标 2001）：核验「这次能不能报」，入院登记与出院结算各调一次。
     *
     * <p>与 {@link #checkInsured} 的分工：1101 只查人在不在保、参保地是哪；
     * 2001 按医疗类别判待遇是否成立（异地人员有无生效备案、慢特病有无认定），并给出原因。
     * 平台不可用时 {@code entitled} 为 null（结论未知），调用方按自费处理但不得记成「不享受」。
     *
     * @param insuranceNo 医保号/参保卡号（可为空）
     * @param idCard      身份证号（实名金标准，可为空）
     * @param medType     医疗类别：11-普通门诊 14-门诊慢特病 21-普通住院
     */
    InsuredVerifyVO checkTreaty(String insuranceNo, String idCard, String medType);

    /**
     * 入院办理（国标 2401）：向医保端建就医登记号 mdtrt_id。
     * 返回 null 表示登记失败（未参保/停保/平台不可用），调用方按「医保登记待补」放行。
     *
     * @param admTime  入院时间
     * @param deptName 入院科室名称
     * @param bedNo    床位号
     * @param drName   主管医师姓名
     * @param diagCode 入院主诊断编码
     */
    String admInpatient(String insuranceNo, String idCard, String psnName, java.time.LocalDateTime admTime,
                        String deptName, String bedNo, String drName, String diagCode);

    /**
     * 出院办理（国标 2402）：把就医登记翻成已出院。返回 false 表示未办成（不影响 HIS 出院流程）。
     */
    boolean dchgInpatient(String mdtrtId, String idCard, java.time.LocalDateTime dchgTime);

    // ---------- L1 记账（应收唯一来源） ----------

    /**
     * 记一笔费用（幂等）：同一来源单据 + 同一项目已记过有效费用时返回既有行，不重复记。
     *
     * @return 记账行投影；不存在"半失败"状态
     */
    FeeRecordVO bookFee(FeeBookDTO dto);

    /**
     * 批量记账（一次开单多个项目）。整批同事务：要么全记上，要么一条都不记。
     */
    List<FeeRecordVO> bookBatch(List<FeeBookDTO> list);

    /**
     * 按来源单据找回记账行：临床侧"退药/作废要冲哪一笔账"的入口。
     *
     * @return 找不到返回 {@code null}（来源单没记过账 —— 调用方自己决定是报错还是留痕）
     */
    FeeRecordVO findBookedBySource(Integer sourceType, Long sourceId, String itemCode);

    /**
     * 整行红冲：写一条等额负行，并把原行与本行一起置 4-已红冲。
     *
     * @return 本次写出的负行
     */
    FeeRecordVO reverse(Long feeId, String reason);

    /**
     * 某次就诊按项目类型聚合的应收净额（不问结算状态）：
     * 引导单与科室报表要的是"这次就诊发生了多少钱、花在哪"。
     */
    List<FeeTypeSumVO> sumNetGroupByItemType(Integer encounterType, Long encounterId);

    /**
     * 某次就诊按项目类型分组的<b>未结算</b>应收净额（fee_status IN 待结算,已锁定）：
     * 患者引导单"还要交多少钱、花在哪"用，排除挂号时已收的诊查费。
     */
    List<FeeTypeSumVO> sumPendingGroupByItemType(Integer encounterType, Long encounterId);

    // ---------- 账单与收款 ----------

    /**
     * 批量查询账单简要信息（挂号看板装配缴费状态用，禁止在循环里单条查）。
     *
     * @param billIds 账单ID集合
     * @return billId -> 简要信息
     */
    Map<Long, BillBriefVO> mapBillsByIds(Collection<Long> billIds);

    /**
     * 查询单张账单简要信息
     *
     * @return 不存在时返回 null
     */
    BillBriefVO getBill(Long billId);

    /**
     * 账单剩余应缴（应缴 − 已缴，两位小数）。
     *
     * @return 账单不存在时返回 {@code null}；无应缴返回 0
     */
    BigDecimal unpaidAmount(Long billId);

    /**
     * 账单收款（与院内收费台同一入口）：金额以账单剩余应缴为准的校验在实现内。
     */
    void payBill(BillPayDTO dto);

    /**
     * 患者某人的待缴账单（账单头 + 摊行明细）。
     */
    List<PendingBillVO> pendingBills(Long patientId);

    /**
     * 某次就诊的待缴账单（未结清的账单：1-待支付 / 2-部分支付 / 6-挂账欠费）。
     * 用于结诊文书（引导单/处方签）出聚合支付码：患者扫码付本次就诊待缴费用。
     *
     * @return 无账单或全部结清时返回空列表
     */
    List<BillBriefVO> pendingBillsOfEncounter(Integer encounterType, Long encounterId);

    /**
     * 批量判断哪些患者名下有「挂账/欠费」账单（bill_status=6，长期未缴挂账态）。
     * 供医生工作站患者列表出欠费标识：真实 HIS 的患者行欠费标（先救治后付费口径下，
     * 诊治期间的 1/2 待缴账单是常态不打扰，只有挂账欠费才亮标）。
     *
     * @param patientIds 患者ID集合（可空；空集合返回空集）
     * @return 名下至少存在一张挂账/欠费账单的患者ID集合
     */
    Set<Long> patientsWithArrears(Collection<Long> patientIds);

    /**
     * 结诊时自动把本次就诊全部「1-待结算」L1 行锁成一张 L2 待缴账单（billType=2 门诊诊间结算）。
     *
     * <p>为什么需要：医生结诊只写 L1 记账行，L2 账单原先是收费员在收费台手工 settle 才生成的。
     * 但结诊文书（引导单/处方签）左上角要出聚合支付码——没有 L2 账单就没码，旧代码因此误判
     * "无待缴账单 = 已结清"，患者明明没缴费却被 PDF 告知已结清。结诊时同步出一张待缴账单，
     * 患者扫左上角码就能直接付，收费台也能看到这张单。
     *
     * <p>幂等：该就诊已有待缴账单时直接返回已有那张，不重复出账。
     *
     * @return 新建或已有的待缴账单；本次就诊无应收（全免/无收费项目）时返回 null
     */
    BillBriefVO createVisitBill(Integer encounterType, Long encounterId);

    // ---------- 账单读侧（费用解释 / 报表） ----------

    /**
     * 账单完整详情（台账出参口径）。
     *
     * @return 不存在时返回 {@code null}
     */
    BizSettlementBillVO getBillDetail(Long billId);

    /**
     * 账单明细行（费用解释等场景按目录类别/项目类型自行聚合）。
     */
    List<BillItemVO> listBillItems(Long billId);

    /**
     * 患者名下结算账单（小程序「费用明细」列表用）：按结算生成时间倒序，只出账单头。
     *
     * <p>为什么单开：{@link #pendingBills(Long)} 只回答「还欠多少」，
     * 患者查历史已缴账单、按就诊逐笔核对时必须能看到全部状态（含已支付/已退费/已作废）。</p>
     *
     * @param patientId 患者ID（空返回空列表）
     * @param limit     最大条数（服务端夹到 1-100）
     */
    List<BizSettlementBillVO> listBillsByPatient(Long patientId, int limit);

    /**
     * 该账单最近一次医保结算简要。
     *
     * @return 未走医保结算时返回 {@code null}
     */
    InsuranceBriefVO latestInsurance(Long billId);

    /**
     * 账务归属日区间内、已支付状态的结算账单（四层口径报表用）。
     *
     * @param startDate 账务归属日起（yyyy-MM-dd，可空）；endDate 账务归属日止（可空）
     */
    List<BizSettlementBillVO> paidBills(String startDate, String endDate);

    // ---------- 挂号费联动 ----------

    /**
     * 挂号费结算：记账（挂号费 + 诊查费）并立即出账。
     *
     * @return 已落库的账单简要信息；<b>免收时返回 null</b>（没有应收，也就没有账单）
     */
    BillBriefVO createRegistCharge(RegistChargeCommandVO command);

    /**
     * 挂号作废时联动处理账单 —— <b>退号不退钱是本系统里最容易漏掉的一环</b>。
     *
     * <p>口径：整单撤销 = 收进来的钱按原收款流水逐路退回 + 本账单的记账行全额红冲 + 账单作废，
     * 三件事必须在<b>同一个事务</b>里。只置挂号状态不处理钱，会留下「已退号 + 账单仍是已支付」
     * 的对账缺口；反过来只退钱不冲应收，收费台上就永远挂着这张收不到的账。
     *
     * @return true=本次确实撤销；false=没有账单或账单早已关闭（幂等跳过）
     */
    boolean cancelRegistCharge(CancelCommandVO command);

    /**
     * 退号时的医保撤销链（在退费之前调用）：2208 冲正已结算个账 → 2205 撤销门诊明细 → 2202 撤销挂号登记。
     *
     * <p>顺序不能乱：登记撤了再冲正会找不到原单；明细不撤，医保端会留下「有费用没结算」的孤儿明细。
     * 通道失败直接抛异常让退号回滚——医保端还挂着这次就诊，纸面退号只会让下一笔交易串号。
     *
     * @param billId   挂号费账单 id（取 insurance_mdtrt_id 与已结算状态）
     * @param mdtrtId  挂号时 2201 下发的就医登记号
     * @param idCard   参保人身份证（2202 报文实名凭据）
     */
    void cancelInsuranceOnRegist(Long billId, String mdtrtId, String idCard, String reason);

    /**
     * 接诊时上传门诊就诊信息（2203）：把诊断、接诊科室、接诊医生报医保端。
     *
     * <p>不传的后果：医保端只有一条「挂了号」的登记，没有诊断，2206 预结算按无诊断兜底，
     * 门诊慢特病等待遇算不出来，稽核也判「就诊信息不完整」。
     *
     * <p>失败只告警不拦接诊（医生已经在看病人），由后台补传兜底。
     *
     * @param mdtrtId  2201 下发的就医登记号，为空表示自费号，直接跳过
     * @param idCard   参保人身份证
     * @param diagCode 诊断编码（ICD-10，可空）
     */
    void uploadOutpatientVisit(String mdtrtId, String idCard, String deptName, String drName, String diagCode);

    /**
     * 病历保存后补传门诊就诊信息（2203，带诊断）：按挂号单找本次就诊的医保登记号再上送。
     *
     * <p>叫号那一刻只有「接诊事实」没有诊断，国标 2203 的诊断是待遇计算和稽核的关键字段，
     * 所以医生写完病历必须再传一次把诊断补齐。文书模块只需要给 registId，
     * 就医登记号由收费侧按账单（encounterId=registId）里的 insurance_mdtrt_id 反查，
     * 免得多一个跨模块查询，也避免文书去碰医保报文细节。
     *
     * <p>失败只告警：病历已经存下来了，不能因为医保报文失败把医生的结诊卡住。
     */
    void uploadOutpatientVisitByRegist(Long registId, String idCard, String deptName, String drName,
                                       String diagCode, String diagName);

    // ---------- 挂号试算（收费预估） ----------

    /**
     * 挂号试算按结算方式 + 医保类型取统筹报销比例（收费预估用，原收费域 InsurancePolicyService 能力）。
     *
     * <p>口径与收费域一致：自费/未配置政策返回 0（全额自付）；命中启用政策返回其统筹比例（如 85.00 表示 85%）。
     *
     * @param settlementType      结算方式（政策档案结算类型：2-城镇职工医保 3-城乡居民医保 4-公费医疗；1/空=自费无政策）
     * @param medicalInsuranceType 医保类型编码（费别键，对应医保类型枚举的结算类型）
     * @return 统筹报销比例；无配置时返回 {@code 0}
     */
    BigDecimal getCoverageRatio(Integer settlementType, Integer medicalInsuranceType);

    // ---------- 住院结算状态 ----------

    /**
     * 查询某次住院的结算状态。
     *
     * @param admissionId 入院ID
     * @return 结算状态；没有任何结算单时返回 {@code settled=false} 的状态对象
     */
    SettlementStateVO state(Long admissionId);

    // ---------- 住院医嘱开立欠费管控（G20） ----------

    /**
     * 新开医嘱前的欠费管控闸门：策略启用且欠费达停费线时拦截新增的择期类医嘱。
     *
     * <p>药品/手术/急救类永不拦截（急救被欠费卡住是医疗事故）；修改/停嘱/取消不拦。
     * 调用方仅对「新增」医嘱调用。
     *
     * @param admissionId  入院ID
     * @param orderClasses 本次医嘱涉及的医嘱类别集合（1-药品 2-检查 3-检验 4-治疗 5-护理
     *                     6-手术 7-输血 8-监护 9-其他 10-临床营养）
     * @return null=策略未启用或无欠费拦截（放行）；非 null 且 {@code allowed=false} 表示被拦截，
     *         {@code reason} 可直接展示给医生
     */
    ArrearsControlCheckResultVO checkNewOrderArrears(Long admissionId, Collection<Integer> orderClasses);
}
