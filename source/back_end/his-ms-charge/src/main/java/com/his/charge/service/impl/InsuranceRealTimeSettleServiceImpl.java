package com.his.charge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.his.charge.entity.BizPaymentTxn;
import com.his.charge.entity.BizSettlementBill;
import com.his.charge.entity.BizSettlementBillItem;
import com.his.charge.entity.BizYbPrecheckResult;
import com.his.charge.mapper.BizPaymentTxnMapper;
import com.his.charge.mapper.BizSettlementBillItemMapper;
import com.his.charge.mapper.BizSettlementBillMapper;
import com.his.charge.mapper.BizYbPrecheckResultMapper;
import com.his.charge.service.InsuranceChannelService;
import com.his.charge.service.InsuranceRealTimeSettleService;
import com.his.charge.service.InsuranceSettlementService;
import com.his.charge.service.PaymentService;
import com.his.charge.service.SettlementBillService;
import com.his.charge.service.YbMappingService;
import com.his.charge.vo.YbMappingMatchVO;
import com.his.charge.vo.YbPrecheckHitVO;
import com.his.common.enums.BillStatusEnum;
import com.his.common.enums.FeeCatalogTypeEnum;
import com.his.common.enums.InsuranceMedTypeEnum;
import com.his.common.enums.PayDirectionEnum;
import com.his.common.enums.PayTxnStatusEnum;
import com.his.common.enums.PaymentItemTypeEnum;
import com.his.common.enums.PaymentMethodEnum;
import com.his.common.enums.TxnSourceEnum;
import com.his.common.enums.YbMappingItemTypeEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.NumUtil;
import com.his.common.util.TextUtil;
import com.his.common.utils.UserUtils;
import com.his.spi.service.PatientFacadeService;
import com.his.spi.vo.PatientBriefVO;
import com.his.spi.service.RedisSequenceService;
import com.his.spi.service.InpatientFacadeService;
import com.his.spi.vo.AdmissionBriefVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 门诊医保实时结算实现：2206 预结算、2207 正式结算（扣个账 + 回写账单 splits）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InsuranceRealTimeSettleServiceImpl implements InsuranceRealTimeSettleService {

    private static final int AMOUNT_SCALE = 2;

    private final BizSettlementBillMapper billMapper;
    private final BizSettlementBillItemMapper billItemMapper;
    private final BizPaymentTxnMapper txnMapper;
    private final InsuranceChannelService insuranceChannelService;
    private final SettlementBillService settlementBillService;
    private final PaymentService paymentService;
    private final PatientFacadeService patientFacadeService;
    private final InpatientFacadeService inpatientFacadeService;
    private final RedisSequenceService redisSequenceService;
    private final InsuranceSettlementService insuranceSettlementService;
    private final YbMappingService ybMappingService;
    private final BizYbPrecheckResultMapper precheckResultMapper;

    @Override
    public InsuranceChannelService.SettleSplit preSettle(Long billId) {
        BizSettlementBill bill = requireBill(billId);
        List<BizSettlementBillItem> items = billItemMapper.selectByBill(billId);
        PatientBriefVO patient = patientFacadeService.findPatient(bill.getPatientId());
        InsuranceChannelService.SettleRequest req = buildRequest(bill, items, patient, bill.getBillNo() + tradeSuffix(bill, "2303", "2206"));
        // 5301 慢特病备案查询：门诊结算前先确认待遇类别，有备案的门特患者不能按普通门诊报。
        // 查不到/局端异常都只留痕，不拦结算——待遇判断错了可以补结算，卡住患者不行。
        try {
            InsuranceChannelService.Receipt chronic = insuranceChannelService.queryChronic(
                    req.getIdCard(), req.getInsuranceNo(), req.getPatientName());
            if (chronic != null && TextUtil.hasText(chronic.getWarnMsg())) {
                log.info("[慢特病] 账单 {} {}", bill.getBillNo(), chronic.getWarnMsg());
            }
        } catch (Exception e) {
            log.warn("[慢特病] 5301 查询异常（不阻断结算）billNo={} err={}", bill.getBillNo(), e.getMessage());
        }
        // 先过 3101 事前审核再算钱：局端规则库会回「目录外/超限价」等风险提示，
        // 窗口据此提示患者；审核是建议，命中不拦结算，否则合规告警会卡死急诊收费。
        InsuranceChannelService.Receipt audit = insuranceChannelService.precheck(
                bill.getEncounterType() != null && bill.getEncounterType() == 2 ? "21" : "11",
                req.getMdtrtId(), req.getIdCard(), req.getPatientName(), req.getItems());
        if (audit != null && TextUtil.hasText(audit.getWarnMsg())) {
            log.warn("[事前审核] 账单 {} {}", bill.getBillNo(), audit.getWarnMsg());
        }
        savePrecheckHits(bill, audit);
        InsuranceChannelService.SettleSplit split = insuranceChannelService.preSettle(req);
        if (split == null || split.getInfcode() == null || split.getInfcode() != 0) {
            throw new BusinessException("医保预结算失败：" + TextUtil.cut(split == null ? "无响应" : split.getErrMsg(), 200));
        }
        // 命中明细随预结算回给窗口：逐条列出项目、规则、涉及金额，收费员当面告知患者
        if (audit != null && audit.getHits() != null && !audit.getHits().isEmpty()) {
            split.setPrecheckHits(audit.getHits());
        }
        log.info("[医保预结算] 账单 {} 返回 splits：统筹 ¥{} 个账 ¥{} 自付 ¥{}",
                bill.getBillNo(), NumUtil.plain(split.getInsurancePay()),
                NumUtil.plain(split.getPersonalAccount()), NumUtil.plain(split.getCashPay()));
        return split;
    }

    /**
     * 落库 3101 事前审核命中明细（stage=1）。
     *
     * <p>判重口径：同一账单 + 同一规则 + 同一项目只留一条「未处理」记录。
     * 预结算会被收费员反复点（患者换支付方式、重试），不判重的话一次门诊能堆出几十行同样提示，
     * 事后统计「事前拦了多少」直接失真。已处理（确认/忽略）的旧记录不覆盖，保留处理轨迹。
     */
    private void savePrecheckHits(BizSettlementBill bill, InsuranceChannelService.Receipt audit) {
        if (audit == null || audit.getHits() == null || audit.getHits().isEmpty()) {
            return;
        }
        for (YbPrecheckHitVO hit : audit.getHits()) {
            try {
                Long exist = precheckResultMapper.selectCount(new LambdaQueryWrapper<BizYbPrecheckResult>()
                        .eq(BizYbPrecheckResult::getBillNo, bill.getBillNo())
                        .eq(BizYbPrecheckResult::getStage, 1)
                        .eq(BizYbPrecheckResult::getHandleStatus, 0)
                        .eq(BizYbPrecheckResult::getRuleCode, hit.getRuleCode() == null ? "" : hit.getRuleCode())
                        .eq(BizYbPrecheckResult::getItemCode, hit.getItemCode() == null ? "" : hit.getItemCode()));
                if (exist != null && exist > 0) {
                    continue;
                }
                BizYbPrecheckResult row = new BizYbPrecheckResult();
                row.setTradeNo("");
                row.setStage(1);
                row.setBizNo(bill.getBillNo());
                row.setBillNo(bill.getBillNo());
                row.setEncounterType(bill.getEncounterType());
                row.setPatientId(bill.getPatientId());
                row.setPatientName(bill.getPatientName());
                row.setRuleCode(hit.getRuleCode());
                row.setRuleName(hit.getRuleName());
                row.setItemCode(hit.getItemCode());
                row.setItemName(hit.getItemName());
                row.setPromptText(TextUtil.cut(hit.getPromptText(), 480));
                row.setInvolveAmount(hit.getInvolveAmount() == null ? BigDecimal.ZERO : hit.getInvolveAmount());
                row.setHandleStatus(0);
                row.setHitTime(LocalDateTime.now());
                precheckResultMapper.insert(row);
            } catch (RuntimeException e) {
                // 留痕失败不能拦住收费：提示已经回了窗口，缺一条记录是账务问题不是业务阻塞
                log.warn("[事前审核] 账单 {} 命中明细落库失败：{}", bill.getBillNo(), e.getMessage());
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public InsuranceChannelService.SettleSplit formalSettle(Long billId) {
        BizSettlementBill bill = requireBill(billId);
        // 幂等：已经做过 2207 就不重复扣个账
        BizPaymentTxn existing = txnMapper.selectOne(new LambdaQueryWrapper<BizPaymentTxn>()
                .eq(BizPaymentTxn::getBillId, billId)
                .eq(BizPaymentTxn::getPayMethod, PaymentMethodEnum.INSURANCE_ACCOUNT.getCode())
                .eq(BizPaymentTxn::getTxnStatus, PayTxnStatusEnum.SUCCESS.getCode())
                .eq(BizPaymentTxn::getDirection, PayDirectionEnum.CHARGE.getCode())
                .last("LIMIT 1"));
        if (existing != null) {
            throw new BusinessException("该账单已完成医保个账结算（个账流水号 " + existing.getTxnNo() + "），请勿重复结算");
        }

        // 真实收费窗口的动作顺序是「先试算、后结算」：扣个账之前必过一次 2206 预结算，
        // 让医保端把本次费用算一遍，收费员拿这份 splits 跟患者对账后才点确认。
        // 2206 不扣钱，失败不拦 2207 —— 2207 会给出真实失败原因，这里只留痕，
        // 便于事后核「试算金额」和「实收金额」是否一致。
        try {
            InsuranceChannelService.SettleSplit preview = preSettle(billId);
            log.info("[医保正式结算] 2206 试算完成 billNo={} 统筹 ¥{} 个账 ¥{} 自付 ¥{}",
                    bill.getBillNo(), NumUtil.plain(preview.getInsurancePay()),
                    NumUtil.plain(preview.getPersonalAccount()), NumUtil.plain(preview.getCashPay()));
        } catch (Exception e) {
            log.warn("[医保正式结算] 2206 试算失败（不阻断 2207）billNo={} err={}", bill.getBillNo(), e.getMessage());
        }

        List<BizSettlementBillItem> items = billItemMapper.selectByBill(billId);
        PatientBriefVO patient = patientFacadeService.findPatient(bill.getPatientId());
        // tradeNo 后缀带交易码：门诊 2207、住院 2304，医保侧按 tradeNo 幂等，也便于对账反查
        InsuranceChannelService.SettleRequest req = buildRequest(bill, items, patient, bill.getBillNo() + tradeSuffix(bill, "2304", "2207"));
        InsuranceChannelService.SettleSplit split = insuranceChannelService.formalSettle(req);
        if (split == null || split.getInfcode() == null || split.getInfcode() != 0) {
            // 防双收：超时等不确定失败时请求可能已到医保侧扣了个账，必须先 2208（住院为 2305）冲正确认，
            // 确认「无单/已冲正」才允许调用方降自费；冲正通道也不通则抛「状态未知」禁止降级
            if (split != null && Boolean.TRUE.equals(split.getUncertain())) {
                confirmNotSettledOrThrow(bill.getBillNo(), req.getTradeNo());
            }
            throw new BusinessException("医保正式结算失败：" + TextUtil.cut(split == null ? "无响应" : split.getErrMsg(), 200));
        }
        // 结算成功即把费用明细补传医保端（门诊 2204 / 住院 2301）：真实医保要求先上传明细再结算，
        // 这里 HIS 是「先出账、后医保结算」，明细只能在结算这一刻补报；
        // 失败不阻断结算（医保款已扣、患者已在窗口等），只留告警等夜间补传。
        uploadDetailQuietly(bill, items, patient, req);
        if (NumUtil.orZero(split.getPersonalAccount()).signum() <= 0) {
            // 个账为 0 说明这单不需要刷个账（全统筹或全自付），不落个账流水，只回写 splits
            log.info("[医保正式结算] 账单 {} 个账为 0（{}），只回写 splits 不落个账流水", bill.getBillNo(),
                    NumUtil.plain(split.getCashPay()));
        } else {
            insertAccountTxn(bill, split);
        }
        // 回写账单头 + 行级 splits
        writeBackBill(bill, items, split);
        // 住院是「先出账、后医保结算」：出账时 pool 未定，清单没生成；回执把 pool 定下来后补一张，
        // 否则 4101 报盘没有对象可上传。门诊出账时已有清单，这里直接跳过。
        insuranceSettlementService.ensureSettlementAfterFormalSettle(bill, items);
        // 刷新账单 paid_amount / 状态 / pay_time（跟现金/扫码收款走同一套逻辑）
        settlementBillService.refreshFromTxns(billId);
        log.info("[医保正式结算] 账单 {} 完成：统筹 ¥{} 个账 ¥{} 现金 ¥{} 医保单号 {}",
                bill.getBillNo(), NumUtil.plain(split.getInsurancePay()),
                NumUtil.plain(split.getPersonalAccount()), NumUtil.plain(split.getCashPay()),
                split.getReceiptNo());
        return split;
    }

    /**
     * 账单所属就诊类型的交易码后缀：住院 bill encounterType=2 走 2303/2304，其余按门诊 2206/2207。
     * 后面挂着 "S"（补结算）时保留在交易码之后，避免两条链路 tradeNo 撞车。
     */
    private String tradeSuffix(BizSettlementBill bill, String inpatientCode, String outpatientCode) {
        return "-" + (bill.getEncounterType() != null && bill.getEncounterType() == 2 ? inpatientCode : outpatientCode);
    }

    /**
     * 组 2206/2207 请求：患者身份 + 账单行费用明细。
     */
    private InsuranceChannelService.SettleRequest buildRequest(BizSettlementBill bill,
                                                               List<BizSettlementBillItem> items,
                                                               PatientBriefVO patient, String tradeNo) {
        InsuranceChannelService.SettleRequest req = new InsuranceChannelService.SettleRequest();
        req.setTradeNo(tradeNo);
        req.setBillNo(bill.getBillNo());
        req.setEncounterType(bill.getEncounterType() == null ? null : String.valueOf(bill.getEncounterType()));
        req.setIdCard(patient == null ? null : patient.getIdCard());
        req.setInsuranceNo(patient == null ? null : patient.getMedicalInsuranceNo());
        req.setPatientName(bill.getPatientName());
        // 住院结算（2303/2304）带 2401 下发的登记号；门诊结算带 2201 挂号下发的登记号。
        // 门诊号为空说明挂号时没在医保端登记，本单已按自费出账，不该走到这里。
        if (bill.getEncounterType() != null && bill.getEncounterType() == 2) {
            AdmissionBriefVO admission = inpatientFacadeService.findAdmission(bill.getEncounterId());
            if (admission != null) {
                req.setMdtrtId(admission.getMdtrtId());
            }
        } else {
            req.setMdtrtId(bill.getInsuranceMdtrtId());
        }
        List<InsuranceChannelService.FeeItem> feeItems = toFeeItems(items);
        req.setItems(feeItems);
        return req;
    }

    /**
     * 账单行 → 医保明细项（2204/2301 与 2206/2207 共用一套映射，避免两处口径漂移）。
     *
     * <p>国家医保编码唯一取自对照表 biz_yb_mapping——账单行只带院内编码，医保端不认院内码。
     * 未对照的行按自费报关、编码留空并留一条告警：空码在医保端就是「这行没对上社保目录」，
     * 比塞一个永远查不到的院内码更好排查（后者会被医保端当成合法码拒付，日志里看不出根因）。
     */
    private List<InsuranceChannelService.FeeItem> toFeeItems(List<BizSettlementBillItem> items) {
        Map<String, YbMappingMatchVO> mappings = ybMappingService.matchByItemCodes(
                items.stream().map(BizSettlementBillItem::getItemCode).toList());
        List<InsuranceChannelService.FeeItem> feeItems = new ArrayList<>(items.size());
        List<String> unmapped = new ArrayList<>();
        for (BizSettlementBillItem row : items) {
            InsuranceChannelService.FeeItem fi = new InsuranceChannelService.FeeItem();
            YbMappingMatchVO mapping = mappings.get(
                    YbMappingService.matchKey(YbMappingService.mappingItemTypeOf(row.getItemType()), row.getItemCode()));
            if (mapping == null) {
                // 兜底口径：字典外编码（JZCF 急诊诊查费、BED-STD-3 住院床位费、早期英文码等，
                // 历史上绕过五张院内字典直接记账）在对照页按 6-账单项目 挂国家码，这里补一次反查。
                mapping = mappings.get(
                        YbMappingService.matchKey(YbMappingItemTypeEnum.LEDGER.getCode(), row.getItemCode()));
            }
            if (mapping == null || !TextUtil.hasText(mapping.getYbCode())) {
                fi.setYbCode(StringUtils.EMPTY);
                // 未对照：甲乙类沿用记账行快照（记账时已按收费策略定过）
                fi.setPayClass(payClassOf(row.getCatalogType()));
                unmapped.add(row.getItemCode() + " " + row.getItemName());
            } else {
                fi.setYbCode(mapping.getYbCode());
                // 甲乙类以国家目录为准；目录 insurance_level 是脏值（0/空，表示目录没填甲乙类）时
                // 退回记账行快照——照抄 0 会被 payClassOf 判成「自费」，把甲类项目错报成全额自付。
                FeeCatalogTypeEnum catalogLevel = FeeCatalogTypeEnum.fromCode(mapping.getInsuranceLevel());
                boolean levelUsable = catalogLevel != null && catalogLevel != FeeCatalogTypeEnum.SELF_PAY;
                fi.setPayClass(payClassOf(levelUsable ? mapping.getInsuranceLevel() : row.getCatalogType()));
            }
            fi.setName(row.getItemName());
            fi.setPrice(NumUtil.orZero(row.getPrice()));
            fi.setQty(row.getQuantity() == null ? null : row.getQuantity().intValue());
            feeItems.add(fi);
        }
        if (!unmapped.isEmpty()) {
            log.warn("[明细上传] {} 条院内项目未对照国家医保目录，已按自费报关，请在「医保目录对照」页补对照：{}",
                    unmapped.size(), String.join("; ", unmapped));
        }
        return feeItems;
    }

    /**
     * 账单行项目类型（{@link PaymentItemTypeEnum} 1~9）→ 对照表院内项目类型（{@link YbMappingItemTypeEnum}）。
     *
     * <p>两套口径不同：账单侧按收费大类拆（西药／中成药／饮片各一码、手术单独一码），
     * 对照侧按医保四大目录归口。转换口径收在 {@link YbMappingService#mappingItemTypeOf}，
     * 实时结算与 4101 结算清单共用同一份，别在别处再抄。
     */
    private static Integer mappingItemTypeOf(Integer paymentItemType) {
        return YbMappingService.mappingItemTypeOf(paymentItemType);
    }



    /**
     * 补传费用明细（门诊 2204 / 住院 2301）。
     *
     * <p>只有带医保就医登记号才上传：没有号医保端无处挂账，传过去也是废报文。
     * 异常一律吞掉——明细补传失败是数据质量问题，不能让已经扣完个账的结算回滚。
     */
    private void uploadDetailQuietly(BizSettlementBill bill, List<BizSettlementBillItem> items,
                                     PatientBriefVO patient, InsuranceChannelService.SettleRequest req) {
        String mdtrtId = req.getMdtrtId();
        if (!TextUtil.hasText(mdtrtId) || items.isEmpty()) {
            log.info("[明细上传] 账单 {} 无医保就医登记号，跳过明细上传", bill.getBillNo());
            return;
        }
        String medType = bill.getEncounterType() != null && bill.getEncounterType() == 2 ? "21" : "11";
        try {
            boolean ok = insuranceChannelService.uploadDetail(medType, mdtrtId,
                    patient == null ? null : patient.getIdCard(), toFeeItems(items));
            if (ok) {
                log.info("[明细上传] 账单 {} mdtrt_id={} 上传 {} 条明细成功", bill.getBillNo(), mdtrtId, items.size());
            } else {
                log.warn("[明细上传] 账单 {} mdtrt_id={} 上传失败，已结算不受影响，待夜间补传", bill.getBillNo(), mdtrtId);
            }
        } catch (Exception e) {
            log.warn("[明细上传] 账单 {} 上传异常（不阻断结算）：{}", bill.getBillNo(), e.getMessage());
        }
    }

    /**
     * 目录类别 code → 医保平台要的短名（甲/乙/丙/自费）。
     */
    private String payClassOf(Integer catalogType) {
        FeeCatalogTypeEnum type = FeeCatalogTypeEnum.fromCode(catalogType);
        if (type == null) {
            return "自费";
        }
        return switch (type) {
            case CLASS_A -> "甲";
            case CLASS_B -> "乙";
            case CLASS_C -> "丙";
            case SELF_PAY -> "自费";
        };
    }

    /**
     * 落一笔医保个账收款流水（pay_method=4, direction=1）。
     */
    private void insertAccountTxn(BizSettlementBill bill, InsuranceChannelService.SettleSplit split) {
        BizPaymentTxn txn = new BizPaymentTxn();
        // 个账流水号必须带日期：Redis 序列是按天重置的，裸 "PT"+序号 今天 PT1、明天还是 PT1，
        // 撞 uk_txn_no 直接让医保结算 500（实测踩到）
        txn.setTxnNo("PT" + java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE)
                + String.format("%06d", redisSequenceService.next("PT")));
        txn.setBillId(bill.getId());
        txn.setBillNo(bill.getBillNo());
        txn.setPatientId(bill.getPatientId());
        txn.setPatientNo(bill.getPatientNo());
        txn.setPatientName(bill.getPatientName());
        txn.setEncounterType(bill.getEncounterType());
        txn.setEncounterId(bill.getEncounterId());
        txn.setDirection(PayDirectionEnum.CHARGE.getCode());
        txn.setPayMethod(PaymentMethodEnum.INSURANCE_ACCOUNT.getCode());
        txn.setAmount(NumUtil.orZero(split.getPersonalAccount()));
        txn.setTxnStatus(PayTxnStatusEnum.SUCCESS.getCode());
        txn.setSourceType(TxnSourceEnum.CASHIER.getCode());
        txn.setChannelTxnNo(split.getReceiptNo());
        txn.setReceiptNo(split.getReceiptNo());
        txn.setCashierId(UserUtils.getCurrentUser().getEmployeeId());
        txn.setCashierName(UserUtils.getCurrentUser().getRealName());
        txn.setTxnTime(LocalDateTime.now());
        txn.setTxnDate(LocalDate.now());
        txn.setRemark("医保个账划扣（2207），医保余额扣后 ¥" + NumUtil.plain(split.getAccountBalanceAfter()));
        txnMapper.insert(txn);
    }

    /**
     * 回写账单头 + 行级 splits。
     *
     * <p>行级 splits 按每行净额（amount - discountAmount）占比分摊 mss 返回的整三段，
     * 最后一行倒挤保证 Σ行 = 整单。mss 返回的是整单 splits，没有逐行明细，这是已知的近似。
     */
    private void writeBackBill(BizSettlementBill bill, List<BizSettlementBillItem> items,
                                InsuranceChannelService.SettleSplit split) {
        BigDecimal netTotal = BigDecimal.ZERO;
        for (BizSettlementBillItem row : items) {
            netTotal = netTotal.add(NetAmount.net(row));
        }
        if (netTotal.signum() <= 0) {
            throw new BusinessException("账单净额为 0，无法回写医保 splits");
        }
        BigDecimal total = NumUtil.orZero(bill.getTotalAmount());
        BigDecimal discount = NumUtil.orZero(bill.getDiscountAmount());
        BigDecimal billNet = NumUtil.scale(total.subtract(discount), AMOUNT_SCALE);
        BigDecimal pool = NumUtil.orZero(split.getInsurancePay());
        BigDecimal account = NumUtil.orZero(split.getPersonalAccount());
        // 医保返回的 selfPay 是「个人负担合计（个账 + 现金）」，不是现金段。现金必须取 cashPay，
        // 否则个账会被重复计一次（实锤：9 元丙类诊查费写成 自付 9 + 个账 3.6 = 12.6）。
        BigDecimal cash = NumUtil.orZero(split.getCashPay());
        BigDecimal derived = NumUtil.scale(billNet.subtract(pool).subtract(account), AMOUNT_SCALE);
        if (derived.signum() < 0) {
            derived = BigDecimal.ZERO;
        }
        if (cash.compareTo(derived) != 0) {
            log.warn("[医保回写] 医保现金段 ¥{} 与账单净额倒挤 ¥{} 不一致，按净额倒挤回写 billNo={}",
                    cash.toPlainString(), derived.toPlainString(), bill.getBillNo());
            cash = derived;
        }

        BigDecimal leftPool = pool;
        BigDecimal leftAccount = account;
        BigDecimal leftSelf = cash;
        BigDecimal totalPool = leftPool;
        BigDecimal totalAccount = leftAccount;
        BigDecimal totalSelf = leftSelf;
        for (int i = 0; i < items.size(); i++) {
            BizSettlementBillItem row = items.get(i);
            BigDecimal net = NetAmount.net(row);
            BigDecimal ratio = net.divide(netTotal, 6, RoundingMode.HALF_UP);
            BigDecimal rowPool = i == items.size() - 1 ? leftPool
                    : NumUtil.scale(totalPool.multiply(ratio), AMOUNT_SCALE);
            BigDecimal rowAccount = i == items.size() - 1 ? leftAccount
                    : NumUtil.scale(totalAccount.multiply(ratio), AMOUNT_SCALE);
            BigDecimal rowSelf = i == items.size() - 1 ? leftSelf
                    : NumUtil.scale(totalSelf.multiply(ratio), AMOUNT_SCALE);
            leftPool = leftPool.subtract(rowPool);
            leftAccount = leftAccount.subtract(rowAccount);
            leftSelf = leftSelf.subtract(rowSelf);
            row.setPoolAmount(rowPool);
            row.setAccountAmount(rowAccount);
            row.setSelfAmount(rowSelf);
            billItemMapper.updateById(row);
        }
        // 账单头回写：pool/account/self(现金)。
        // payable = net - pool，**不再减 account**：个账已经以一条成功收款流水落库（insertAccountTxn），
        // paid_amount 由流水现算必然会把它算进去；payable 再减一次个账，就等于在
        // 「尚需缴纳 = payable - paid」里把个账扣两遍——实测 9 元挂号单个账扣 3.6 后仅剩 1.8 可收，
        // 患者实欠 5.4 现金，收费台直接拒收（「收款合计 5.40 超过尚需缴纳的 1.80」）。
        bill.setPoolAmount(pool);
        bill.setAccountAmount(account);
        bill.setSelfAmount(cash);
        bill.setPayableAmount(NumUtil.scale(billNet.subtract(pool), AMOUNT_SCALE));
        billMapper.updateById(bill);
    }

    /**
     * 不确定态冲正确认：发 2208 撤销原 2207。回执成功 = 医保侧有单已冲正（个账已退）；回执「不存在」
     * = 医保侧没扣过；两者都允许调用方安全降自费。冲正通道也不通 → 抛「状态未知」，禁止降级。
     */
    private void confirmNotSettledOrThrow(String billNo, String tradeNo) {
        InsuranceChannelService.Receipt rev = insuranceChannelService.cancelRealtimeSettle(
                tradeNo, tradeNo + "-REV", "HIS 结算超时不确定态自动冲正（账单 " + billNo + "）");
        if (rev.isSuccess()) {
            log.warn("[医保防双收] 不确定态已冲正 billNo={} tradeNo={} 医保单号={}，按失败处理", billNo, tradeNo, rev.getReceiptNo());
            return;
        }
        String msg = rev.getErrMsg() == null ? "" : rev.getErrMsg();
        if (msg.contains("不存在") || msg.contains("查无")) {
            log.info("[医保防双收] 医保侧查无此单（确定未扣账）billNo={} tradeNo={}", billNo, tradeNo);
            return;
        }
        throw new BusinessException("医保侧结算状态未知且自动冲正失败（tradeNo=" + tradeNo + "）："
                + TextUtil.cut(msg, 160)
                + "。为防止医保扣费与自费双收，本单保持待核实，请先在医保端确认该笔交易状态后再操作");
    }

    @Override
    public InsuranceChannelService.SettleSplit supplementCheck(Long billId) {
        BizSettlementBill bill = requireSupplementBill(billId);
        List<BizSettlementBillItem> items = billItemMapper.selectByBill(billId);
        PatientBriefVO patient = patientFacadeService.findPatient(bill.getPatientId());
        // 先过本地参保核验口径（与结算一致）：查无参保/停保直接给出不可补原因
        InsuranceChannelService.InsuredStatus insured = insuranceChannelService.checkInsured(
                patient == null ? null : patient.getMedicalInsuranceNo(),
                patient == null ? null : patient.getIdCard(),
                bill.getPatientName());
        if (!insured.isActive()) {
            InsuranceChannelService.SettleSplit err = new InsuranceChannelService.SettleSplit();
            err.setInfcode(-1);
            err.setErrMsg("参保核验未通过：" + TextUtil.cut(insured.getErrMsg(), 200));
            return err;
        }
        // 补结算和正式结算同一口径：1101 过了还要过 2001，停保/待遇终止/异地未备案的不给补
        InsuranceChannelService.TreatyStatus treaty = insuranceChannelService.checkTreaty(
                patient == null ? null : patient.getMedicalInsuranceNo(),
                patient == null ? null : patient.getIdCard(),
                bill.getEncounterType() != null && bill.getEncounterType() == 2
                        ? InsuranceMedTypeEnum.INPATIENT.getCode()
                        : InsuranceMedTypeEnum.OUTPATIENT.getCode(), null);
        if (treaty != null && !treaty.isEntitled()) {
            InsuranceChannelService.SettleSplit err = new InsuranceChannelService.SettleSplit();
            err.setInfcode(-1);
            err.setErrMsg("待遇检查未通过：" + TextUtil.cut(treaty.getReason(), 200));
            return err;
        }
        InsuranceChannelService.SettleSplit split = insuranceChannelService.preSettle(
                buildRequest(bill, items, patient, bill.getBillNo() + tradeSuffix(bill, "2303", "2206") + "S"));
        if (split == null || split.getInfcode() == null || split.getInfcode() != 0) {
            InsuranceChannelService.SettleSplit err = split == null ? new InsuranceChannelService.SettleSplit() : split;
            err.setInfcode(-1);
            if (!TextUtil.hasText(err.getErrMsg())) {
                err.setErrMsg("医保预结算失败");
            }
            return err;
        }
        return split;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public InsuranceChannelService.SettleSplit supplement(Long billId, String reason) {
        BizSettlementBill bill = requireSupplementBill(billId);
        List<BizSettlementBillItem> items = billItemMapper.selectByBill(billId);
        PatientBriefVO patient = patientFacadeService.findPatient(bill.getPatientId());
        InsuranceChannelService.SettleRequest req = buildRequest(bill, items, patient, bill.getBillNo() + tradeSuffix(bill, "2304", "2207") + "S");
        InsuranceChannelService.SettleSplit split = insuranceChannelService.formalSettle(req);
        if (split == null || split.getInfcode() == null || split.getInfcode() != 0) {
            if (split != null && Boolean.TRUE.equals(split.getUncertain())) {
                confirmNotSettledOrThrow(bill.getBillNo(), req.getTradeNo());
            }
            throw new BusinessException("医保补结算失败：" + TextUtil.cut(split == null ? "无响应" : split.getErrMsg(), 200));
        }
        try {
            if (NumUtil.orZero(split.getPersonalAccount()).signum() > 0) {
                insertAccountTxn(bill, split);
            }
            writeBackBill(bill, items, split);
            // 住院是「先出账、后医保结算」：出账时 pool 未定（降级自费）没生成清单，补结算拿到 2304/2207
            // 回执后按同一口径补一张，否则 4101 报盘没有对象可上传。顺序与 formalSettle 一致：先回写 splits 再补清单。
            insuranceSettlementService.ensureSettlementAfterFormalSettle(bill, items);
            // 患者当初按全自费付了现金，补结算后统筹+个账改由医保出，多付的差额原路退回
            BigDecimal refund = NumUtil.scale(NumUtil.orZero(split.getInsurancePay())
                    .add(NumUtil.orZero(split.getPersonalAccount())), AMOUNT_SCALE);
            if (refund.signum() > 0) {
                paymentService.refundByAmount(bill.getId(), refund, TxnSourceEnum.DIRECT_REFUND.getCode(),
                        "医保补结算差额退款（医保单号 " + split.getReceiptNo() + "）"
                                + (TextUtil.hasText(reason) ? "：" + reason : ""));
            }
            bill.setSettlementMode(2);
            bill.setRemark(appendRemark(bill.getRemark(), "医保补结算（医保单号 " + split.getReceiptNo()
                    + "），降级自费差额 ¥" + NumUtil.plain(refund) + " 已原路退回"));
            billMapper.updateById(bill);
            settlementBillService.refreshFromTxns(bill.getId());
        } catch (Exception e) {
            // 本地落库失败：医保侧 2207 已经扣了账，事务回滚后必须立刻冲正，不留两边不一致
            InsuranceChannelService.Receipt rev = insuranceChannelService.cancelRealtimeSettle(
                    req.getTradeNo(), req.getTradeNo() + "-REV", "HIS 补结算本地落库失败自动冲正：" + e.getMessage());
            log.error("[医保补结算] 本地落库失败，医保侧冲正{} billNo={} tradeNo={}：{}",
                    rev != null && rev.isSuccess() ? "成功" : "失败（需人工核实）",
                    bill.getBillNo(), req.getTradeNo(), e.getMessage(), e);
            throw e;
        }
        log.info("[医保补结算] 账单 {} 完成：统筹 ¥{} 个账 ¥{} 自付 ¥{} 退现金 ¥{} 医保单号 {}",
                bill.getBillNo(), NumUtil.plain(split.getInsurancePay()), NumUtil.plain(split.getPersonalAccount()),
                NumUtil.plain(split.getSelfPay()), NumUtil.plain(NumUtil.orZero(split.getInsurancePay())
                        .add(NumUtil.orZero(split.getPersonalAccount()))), split.getReceiptNo());
        return split;
    }

    /**
     * 补结算前置校验：已付清 + 自费结算方式 + 带医保降级标记 + 没做过医保结算（幂等）。
     */
    private BizSettlementBill requireSupplementBill(Long billId) {
        if (billId == null) {
            throw new BusinessException("缺少账单ID");
        }
        BizSettlementBill bill = billMapper.selectById(billId);
        if (bill == null) {
            throw new BusinessException("结算账单不存在");
        }
        if (BillStatusEnum.VOIDED.getCode().equals(bill.getBillStatus())) {
            throw new BusinessException("账单 " + bill.getBillNo() + " 已作废，不能补结算");
        }
        if (!BillStatusEnum.PAID.getCode().equals(bill.getBillStatus())) {
            throw new BusinessException("账单 " + bill.getBillNo() + " 尚未付清（当前状态 "
                    + bill.getBillStatus() + "），补结算只针对已付清的医保降级账单");
        }
        if (bill.getSettlementMode() == null || bill.getSettlementMode() != 1) {
            throw new BusinessException("账单 " + bill.getBillNo() + " 不是自费结算方式，无需补结算");
        }
        if (bill.getRemark() == null || !bill.getRemark().contains(DEGRADE_MARKER)) {
            throw new BusinessException("账单 " + bill.getBillNo() + " 没有医保降级标记，不是降级自费单，不能补结算");
        }
        BizPaymentTxn existing = txnMapper.selectOne(new LambdaQueryWrapper<BizPaymentTxn>()
                .eq(BizPaymentTxn::getBillId, billId)
                .eq(BizPaymentTxn::getPayMethod, PaymentMethodEnum.INSURANCE_ACCOUNT.getCode())
                .eq(BizPaymentTxn::getTxnStatus, PayTxnStatusEnum.SUCCESS.getCode())
                .eq(BizPaymentTxn::getDirection, PayDirectionEnum.CHARGE.getCode())
                .last("LIMIT 1"));
        if (existing != null) {
            throw new BusinessException("账单 " + bill.getBillNo() + " 已完成医保结算（个账流水号 "
                    + existing.getTxnNo() + "），请勿重复补结算");
        }
        return bill;
    }

    private String appendRemark(String remark, String addition) {
        String line = TextUtil.cut(addition, 200);
        String merged = TextUtil.hasText(remark) ? remark + "；" + line : line;
        return TextUtil.cut(merged, 490);
    }

    private BizSettlementBill requireBill(Long billId) {
        if (billId == null) {
            throw new BusinessException("缺少账单ID");
        }
        BizSettlementBill bill = billMapper.selectById(billId);
        if (bill == null) {
            throw new BusinessException("结算账单不存在");
        }
        BillStatusEnum status = BillStatusEnum.fromCode(bill.getBillStatus());
        if (status == BillStatusEnum.VOIDED) {
            throw new BusinessException("账单 " + bill.getBillNo() + " 已作废，不能做医保结算");
        }
        // 校验：只有医保联网结算方式的账单才调 2206/2207；自费/公费医疗/离休走别的通道
        if (bill.getSettlementMode() == null || bill.getSettlementMode() != 2) {
            throw new BusinessException("账单 " + bill.getBillNo() + " 不是医保结算方式，不能调医保实时结算");
        }
        String type = bill.getInsuranceType();
        if (TextUtil.hasText(type) && type.contains("自费")) {
            throw new BusinessException("账单 " + bill.getBillNo() + " 费别为自费，不能调医保实时结算");
        }
        return bill;
    }

    /** 行净额 = amount - discountAmount（分摊基数）。 */
    private static final class NetAmount {
        static BigDecimal net(BizSettlementBillItem row) {
            return NumUtil.orZero(row.getAmount()).subtract(NumUtil.orZero(row.getDiscountAmount()));
        }
    }
}
