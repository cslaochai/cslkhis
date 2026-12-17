package com.his.charge.spi;


import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.his.charge.dto.BillSettleUpsertDTO;
import com.his.spi.dto.BillPayDTO;
import com.his.spi.dto.FeeBookDTO;
import com.his.spi.service.ChargeFacadeService;
import com.his.spi.vo.BillBriefVO;
import com.his.spi.vo.BillItemVO;
import com.his.spi.vo.BizSettlementBillVO;
import com.his.spi.vo.CancelCommandVO;
import com.his.spi.vo.FeeRecordVO;
import com.his.spi.vo.FeeTypeSumVO;
import com.his.spi.vo.InsuranceBriefVO;
import com.his.spi.vo.InsuredVerifyVO;
import com.his.spi.vo.PendingBillVO;
import com.his.spi.vo.PolicyPriceVO;
import com.his.spi.vo.RegistChargeCommandVO;
import com.his.spi.vo.SettlementStateVO;
import com.his.charge.entity.BizFeeRecord;
import com.his.charge.entity.BizInsuranceSettlement;
import com.his.charge.entity.BizSettlementBill;
import com.his.charge.entity.BizSettlementBillItem;
import com.his.common.enums.InpatientSettleStatusEnum;
import com.his.common.exception.BusinessException;
import com.his.common.support.TitleTierMapping;
import com.his.charge.mapper.BizInsuranceSettlementMapper;
import com.his.charge.mapper.BizSettlementBillItemMapper;
import com.his.charge.mapper.BizSettlementBillMapper;
import com.his.charge.service.FeeRecordService;
import com.his.charge.service.InpatientAccountService;
import com.his.charge.service.InsuranceChannelService;
import com.his.charge.service.InsurancePolicyService;
import com.his.charge.service.InsuranceRealTimeSettleService;
import com.his.charge.service.PaymentService;
import com.his.charge.service.SettlementBillService;
import com.his.charge.service.ArrearsControlGateService;
import com.his.charge.service.ChargePolicyPriceService;
import com.his.charge.service.YbMappingService;
import com.his.charge.vo.YbMappingMatchVO;
import com.his.spi.vo.ArrearsControlCheckResultVO;
import com.his.common.enums.*;
import com.his.common.util.NumUtil;
import com.his.common.util.TextUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * ChargeApi 在 his-charge 侧的实现（四层模型口径）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChargeFacadeServiceImpl implements ChargeFacadeService {

    private final BizSettlementBillMapper bizSettlementBillMapper;

    private final FeeRecordService feeRecordService;

    private final SettlementBillService settlementBillService;

    private final PaymentService paymentService;


    private final InpatientAccountService inpatientAccountService;

    private final ArrearsControlGateService arrearsControlGateService;

    private final InsurancePolicyService insurancePolicyService;

    private final InsuranceChannelService insuranceChannelService;

    private final BizSettlementBillItemMapper bizSettlementBillItemMapper;

    private final BizInsuranceSettlementMapper bizInsuranceSettlementMapper;

    private final InsuranceRealTimeSettleService insuranceRealTimeSettleService;

    private final ChargePolicyPriceService chargePolicyPriceService;

    private final YbMappingService ybMappingService;

    // ---------- 政策价 ----------

    @Override
    public PolicyPriceVO policyPrice(String policyCode, Integer tierCode) {
        return chargePolicyPriceService.policyPrice(policyCode, tierCode);
    }

    // ---------- 参保核验（登记环节） ----------

    @Override
    public InsuredVerifyVO checkInsured(String insuranceNo, String idCard, String name) {
        InsuranceChannelService.InsuredStatus st = insuranceChannelService.checkInsured(insuranceNo, idCard, name);
        InsuredVerifyVO vo = new InsuredVerifyVO();
        if (st == null) {
            vo.setErrMsg("医保平台未返回参保结果");
            return vo;
        }
        vo.setFound(st.isFound());
        vo.setActive(st.isActive());
        vo.setInsuranceType(st.getInsuranceType());
        vo.setName(st.getName());
        vo.setErrMsg(st.getErrMsg());
        vo.setInsuredArea(st.getInsuredArea());
        vo.setOutArea(st.isOutArea());
        return vo;
    }

    @Override
    public InsuredVerifyVO checkTreaty(String insuranceNo, String idCard, String medType) {
        InsuranceChannelService.TreatyStatus st = insuranceChannelService.checkTreaty(insuranceNo, idCard, medType, null);
        InsuredVerifyVO vo = new InsuredVerifyVO();
        if (st == null) {
            vo.setErrMsg("医保平台未返回待遇检查结果");
            vo.setTreatyMsg("待遇检查未完成：医保平台未返回结果");
            return vo;
        }
        vo.setOutArea(st.isOutArea());
        // 平台不可用时结论未知（entitled 保持 null），调用方按自费处理但不得记成「不享受」
        vo.setEntitled(st.isPlatformUnavailable() ? null : st.isEntitled());
        vo.setErrMsg(st.getReason());
        vo.setTreatyMsg(treatyMessage(st));
        return vo;
    }

    /** 待遇快照：一句话说清「待遇成不成立、异地备案生不生效」，直接写进入院记录/结算留痕 */
    private String treatyMessage(InsuranceChannelService.TreatyStatus st) {
        String label = InsuranceMedTypeEnum.getLabel(st.getMedType(), "本次就医");
        if (st.isPlatformUnavailable()) {
            return "待遇检查未完成（" + label + "）：" + st.getReason();
        }
        if (!st.isEntitled()) {
            return "待遇不享受（" + label + "）：" + st.getReason();
        }
        if (st.isOutArea()) {
            return "异地就医待遇正常（" + label + "）：备案类型 " + dash(st.getFilingType())
                    + "，就医地 " + dash(st.getFilingArea())
                    + "，有效期 " + dash(st.getFilingBegin()) + " 至 " + dash(st.getFilingEnd());
        }
        if (TextUtil.hasText(st.getChronicName())) {
            return "门诊慢特病待遇正常：病种 " + st.getChronicName()
                    + (TextUtil.hasText(st.getChronicEnd()) ? "，有效期至 " + st.getChronicEnd() : "");
        }
        return label + "待遇正常（本地参保）";
    }

    private String dash(String s) {
        return TextUtil.hasText(s) ? s : "-";
    }

    @Override
    public String admInpatient(String insuranceNo, String idCard, String psnName,
                               LocalDateTime admTime, String deptName, String bedNo,
                               String drName, String diagCode) {
        InsuranceChannelService.AdmissionResult r = insuranceChannelService.admInpatient(
                insuranceNo, idCard, psnName, admTime, deptName, bedNo, drName, diagCode);
        if (r == null || !r.isOk()) {
            log.warn("[2401] 入院办理未成功（患者已在院，按待补放行）：{}", r == null ? "无返回" : r.getErrMsg());
            return null;
        }
        return r.getMdtrtId();
    }

    @Override
    public boolean dchgInpatient(String mdtrtId, String idCard, LocalDateTime dchgTime) {
        InsuranceChannelService.AdmissionResult r = insuranceChannelService.dchgInpatient(mdtrtId, idCard, dchgTime);
        if (r == null || !r.isOk()) {
            log.warn("[2402] 出院办理未成功（不阻断出院）：{}", r == null ? "无返回" : r.getErrMsg());
            return false;
        }
        return true;
    }

    // ---------- L1 记账 ----------

    @Override
    public FeeRecordVO bookFee(FeeBookDTO dto) {
        return toFeeVO(feeRecordService.book(dto));
    }

    @Override
    public List<FeeRecordVO> bookBatch(List<FeeBookDTO> list) {
        if (list == null || list.isEmpty()) {
            return List.of();
        }
        return feeRecordService.bookBatch(list).stream().map(ChargeFacadeServiceImpl::toFeeVO).toList();
    }

    @Override
    public FeeRecordVO findBookedBySource(Integer sourceType, Long sourceId, String itemCode) {
        return toFeeVO(feeRecordService.findBookedBySource(sourceType, sourceId, itemCode));
    }

    @Override
    public FeeRecordVO reverse(Long feeId, String reason) {
        return toFeeVO(feeRecordService.reverse(feeId, reason));
    }

    @Override
    public List<FeeTypeSumVO> sumNetGroupByItemType(Integer encounterType, Long encounterId) {
        return feeRecordService.sumNetGroupByItemType(encounterType, encounterId);
    }

    @Override
    public List<FeeTypeSumVO> sumPendingGroupByItemType(Integer encounterType, Long encounterId) {
        return feeRecordService.sumPendingGroupByItemType(encounterType, encounterId);
    }

    // ---------- 账单与收款 ----------

    @Override
    public Map<Long, BillBriefVO> mapBillsByIds(Collection<Long> billIds) {
        Map<Long, BillBriefVO> result = new HashMap<>();
        if (billIds == null || billIds.isEmpty()) {
            return result;
        }
        for (BizSettlementBill bill : bizSettlementBillMapper.selectBatchIds(billIds)) {
            result.put(bill.getId(), toBrief(bill));
        }
        return result;
    }

    @Override
    public BillBriefVO getBill(Long billId) {
        if (billId == null) {
            return null;
        }
        BizSettlementBill bill = bizSettlementBillMapper.selectById(billId);
        return bill == null ? null : toBrief(bill);
    }

    @Override
    public BigDecimal unpaidAmount(Long billId) {
        if (billId == null) {
            return null;
        }
        BizSettlementBill bill = bizSettlementBillMapper.selectById(billId);
        if (bill == null) {
            return null;
        }
        return NumUtil.scale(NumUtil.orZero(bill.getPayableAmount()).subtract(NumUtil.orZero(bill.getPaidAmount())), 2);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void payBill(BillPayDTO dto) {
        paymentService.pay(dto);
    }

    @Override
    public List<PendingBillVO> pendingBills(Long patientId) {
        return settlementBillService.pendingBillViews(patientId);
    }

    @Override
    public List<BillBriefVO> pendingBillsOfEncounter(Integer encounterType, Long encounterId) {
        if (encounterType == null || encounterId == null) {
            return Collections.emptyList();
        }
        List<BillBriefVO> result = new ArrayList<>();
        for (BizSettlementBill bill : settlementBillService.listByEncounter(encounterType, encounterId)) {
            if (!isPendingBillStatus(bill.getBillStatus())) {
                continue;
            }
            BillBriefVO vo = new BillBriefVO();
            vo.setBillId(bill.getId());
            vo.setBillNo(bill.getBillNo());
            vo.setBillStatus(bill.getBillStatus());
            vo.setPayableAmount(bill.getPayableAmount());
            vo.setPaidAmount(bill.getPaidAmount());
            result.add(vo);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BillBriefVO createVisitBill(Integer encounterType, Long encounterId) {
        if (encounterType == null || encounterId == null) {
            return null;
        }
        // 幂等：已有待缴账单直接返回，不重复出账（回诊/重复结诊场景）
        List<BillBriefVO> existing = pendingBillsOfEncounter(encounterType, encounterId);
        if (!existing.isEmpty()) {
            return existing.get(0);
        }
        // 找该就诊全部「1-待结算」L1 行；没有就说明本次无应收（全免/零费用），不出账
        List<BizFeeRecord> pendingRows = feeRecordService.listPending(encounterType, encounterId);
        if (pendingRows == null || pendingRows.isEmpty()) {
            log.info("[结诊出账] 就诊 type={} id={} 无待结算费用行，不生成账单", encounterType, encounterId);
            return null;
        }
        BillSettleUpsertDTO settleUpsertDTO = new BillSettleUpsertDTO();
        settleUpsertDTO.setEncounterType(encounterType);
        settleUpsertDTO.setEncounterId(encounterId);
        // feeIds 留空：settle 内部按 encounterType+encounterId 捞全部待结算行
        settleUpsertDTO.setBillType(BillTypeEnum.OUTPATIENT.getCode());
        // 医生结诊时按自费出待缴账单；患者有医保的，收费台结算时再做医保 split
        settleUpsertDTO.setSettlementMode(1);
        settleUpsertDTO.setRemark("医生结诊自动出账");
        BizSettlementBill bill = settlementBillService.settle(settleUpsertDTO);
        log.info("[结诊出账] 账单 {} 患者 {} 行 {} 应缴 ¥{}",
                bill.getBillNo(), bill.getPatientName(), bill.getFeeCount(),
                bill.getPayableAmount().toPlainString());
        return getBill(bill.getId());
    }

    /**
     * 待缴口径：1-待支付 2-部分支付 6-挂账欠费（与 settle 挂账口径一致）；结清/作废/退费不参与出码。
     */
    private boolean isPendingBillStatus(Integer billStatus) {
        return Objects.equals(billStatus, BillStatusEnum.UNPAID.getCode())
                || Objects.equals(billStatus, BillStatusEnum.PARTIAL_PAID.getCode())
                || Objects.equals(billStatus, 6);
    }

    // ---------- 账单读侧（费用解释 / 报表） ----------

    @Override
    public BizSettlementBillVO getBillDetail(Long billId) {
        if (billId == null) {
            return null;
        }
        BizSettlementBill bill = bizSettlementBillMapper.selectById(billId);
        if (bill == null) {
            return null;
        }
        BizSettlementBillVO vo = new BizSettlementBillVO();
        BeanUtils.copyProperties(bill, vo);
        return vo;
    }

    @Override
    public List<BizSettlementBillVO> listBillsByPatient(Long patientId, int limit) {
        if (patientId == null) {
            return List.of();
        }
        int size = Math.min(Math.max(limit, 1), 100);
        List<BizSettlementBill> bills = bizSettlementBillMapper.selectList(
                new LambdaQueryWrapper<BizSettlementBill>()
                        .eq(BizSettlementBill::getPatientId, patientId)
                        .orderByDesc(BizSettlementBill::getBillTime)
                        .last("LIMIT " + size));
        List<BizSettlementBillVO> result = new ArrayList<>(bills.size());
        for (BizSettlementBill bill : bills) {
            BizSettlementBillVO vo = new BizSettlementBillVO();
            BeanUtils.copyProperties(bill, vo);
            result.add(vo);
        }
        return result;
    }

    @Override
    public List<BillItemVO> listBillItems(Long billId) {
        if (billId == null) {
            return List.of();
        }
        List<BizSettlementBillItem> items = bizSettlementBillItemMapper.selectList(
                new LambdaQueryWrapper<BizSettlementBillItem>()
                        .eq(BizSettlementBillItem::getBillId, billId));
        List<BillItemVO> result = new ArrayList<>(items.size());
        for (BizSettlementBillItem item : items) {
            BillItemVO vo = new BillItemVO();
            BeanUtils.copyProperties(item, vo);
            result.add(vo);
        }
        return result;
    }

    @Override
    public InsuranceBriefVO latestInsurance(Long billId) {
        if (billId == null) {
            return null;
        }
        List<BizInsuranceSettlement> list = bizInsuranceSettlementMapper.selectList(
                new LambdaQueryWrapper<BizInsuranceSettlement>()
                        .eq(BizInsuranceSettlement::getBillId, billId)
                        .orderByDesc(BizInsuranceSettlement::getId)
                        .last("LIMIT 1"));
        if (list == null || list.isEmpty()) {
            return null;
        }
        InsuranceBriefVO vo = new InsuranceBriefVO();
        BeanUtils.copyProperties(list.get(0), vo);
        return vo;
    }

    @Override
    public List<BizSettlementBillVO> paidBills(String startDate, String endDate) {
        // 四层口径：已支付（bill_status=3）的结算账单，按账务归属日 bill_date 聚合
        List<BizSettlementBill> bills = bizSettlementBillMapper.selectList(
                new LambdaQueryWrapper<BizSettlementBill>()
                        .ge(startDate != null, BizSettlementBill::getBillDate, startDate)
                        .le(endDate != null, BizSettlementBill::getBillDate, endDate)
                        .eq(BizSettlementBill::getBillStatus, BillStatusEnum.PAID.getCode()));
        List<BizSettlementBillVO> result = new ArrayList<>(bills.size());
        for (BizSettlementBill bill : bills) {
            BizSettlementBillVO vo = new BizSettlementBillVO();
            BeanUtils.copyProperties(bill, vo);
            result.add(vo);
        }
        return result;
    }

    @Override
    public Set<Long> patientsWithArrears(Collection<Long> patientIds) {
        if (patientIds == null || patientIds.isEmpty()) {
            return Set.of();
        }
        // 欠费口径：名下存在挂账/欠费账单（bill_status=6）即算；1/2 待缴是「先救治后付费」
        // 的常态不打扰，只有挂账欠费才亮标。del_flag=0 由 @TableLogic 自动追加
        List<BizSettlementBill> bills = bizSettlementBillMapper.selectList(
                new LambdaQueryWrapper<BizSettlementBill>()
                        .in(BizSettlementBill::getPatientId, patientIds)
                        .eq(BizSettlementBill::getBillStatus, BillStatusEnum.ARREARS.getCode()));
        Set<Long> result = new HashSet<>();
        for (BizSettlementBill bill : bills) {
            if (bill.getPatientId() != null) {
                result.add(bill.getPatientId());
            }
        }
        return result;
    }

    // ---------- 挂号费联动 ----------

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BillBriefVO createRegistCharge(RegistChargeCommandVO command) {
        if (command == null || command.getRegistId() == null) {
            return null;
        }
        if (command.isWaived()) {
            log.info("[挂号费] 免收，不记账不出账：registNo={} 依据={}",
                    command.getRegistNo(), command.getWaiveReason());
            return null;
        }

        BigDecimal baseFee = NumUtil.orZero(command.getBaseFee());
        BigDecimal surchargeFee = NumUtil.orZero(command.getSurchargeFee());

        // 医保号先做 2201 门诊挂号登记：mdtrt_id 由医保端下发，2204/2206/2207 都靠它关联本次就诊。
        // 登记失败不拦挂号（号已经挂上、患者要往下走），本单降级自费出账并留提示，窗口可事后补登。
        String mdtrtId = null;
        String registWarning = null;
        if (command.getSettlementMode() != null && command.getSettlementMode() == 2) {
            InsuranceChannelService.RegistRequest registReq = new InsuranceChannelService.RegistRequest();
            registReq.setTradeNo("REG-" + command.getRegistNo());
            registReq.setRegistNo(command.getRegistNo());
            registReq.setIdCard(command.getIdCard());
            registReq.setInsuranceNo(command.getInsuranceNo());
            registReq.setPsnName(command.getPatientName());
            registReq.setVisitTime(command.getVisitDate() == null ? LocalDateTime.now()
                    : command.getVisitDate().atStartOfDay());
            registReq.setDeptName(command.getDeptName());
            registReq.setDrName(command.getDoctorName());
            registReq.setMedType("11");
            InsuranceChannelService.RegistResult regist = insuranceChannelService.outpatientRegist(registReq);
            if (regist != null && regist.isOk()) {
                mdtrtId = regist.getMdtrtId();
                log.info("[挂号费] 2201 门诊挂号登记成功 registNo={} mdtrtId={}", command.getRegistNo(), mdtrtId);
            } else {
                registWarning = "医保挂号登记失败（" + TextUtil.cut(regist == null ? "无响应" : regist.getErrMsg(), 120)
                        + "），本单按自费出账，可到收费窗口补医保";
                log.warn("[挂号费] 2201 门诊挂号登记失败，本单降级自费 registNo={} err={}",
                        command.getRegistNo(), regist == null ? "无响应" : regist.getErrMsg());
            }
        }

        List<FeeBookDTO> books = new ArrayList<>(2);
        if (baseFee.signum() > 0) {
            // 诊查费按丙类：湘医保发〔2025〕58号 支付分类=丙类，医保不报、100% 自付，不进职工门诊统筹。
            // 丙类才能表达全自费（规则表 ICR202610180001：self_pay_ratio=100 / pool_ratio=0）
            books.add(buildBook(command, "门诊诊查费(普通门诊)", "ZCF", baseFee,
                    FeeCatalogTypeEnum.CLASS_C.getCode()));
        }
        if (surchargeFee.signum() > 0) {
            SurchargeMeta meta = surchargeMeta(command.getDiagnosisTier());
            books.add(buildBook(command, meta.name, meta.code, surchargeFee,
                    FeeCatalogTypeEnum.CLASS_C.getCode()));
        }
        if (books.isEmpty()) {
            // 诊查费为 0 却按"未免收"进来：零应收，处理方式与免收一致，别硬出空账单
            return null;
        }
        List<BizFeeRecord> rows = feeRecordService.bookBatch(books);
        List<Long> feeIds = new ArrayList<>(rows.size());
        for (BizFeeRecord row : rows) {
            feeIds.add(row.getId());
        }
        BillSettleUpsertDTO settleDTO = new BillSettleUpsertDTO();
        settleDTO.setEncounterType(EncounterTypeEnum.OUTPATIENT.getCode());
        settleDTO.setEncounterId(command.getRegistId());
        settleDTO.setFeeIds(feeIds);
        settleDTO.setBillType(BillTypeEnum.REGISTRATION.getCode());
        // 本单结算方式（1-全自费 2-医保联网）由挂号单透传：医保患者挂号走联网，但诊查费丙类、只扣个账
        // 2201 没登成，说明医保端没有本次门诊就诊：这单不能按联网收，直接按自费（settlement_mode=1）
        settleDTO.setSettlementMode(mdtrtId == null ? 1 : command.getSettlementMode());
        // 部分免收（只免挂号费、诊查费照收）时账单仍要缴，但备注里必须留「免了哪一项、依据哪条策略」
        settleDTO.setRemark(TextUtil.hasText(command.getWaiveReason()) ? command.getWaiveReason() : null);
        BizSettlementBill bill = settlementBillService.settle(settleDTO);
        log.info("[挂号费] 记账出账完成 registNo={} 账单={} 应缴 ¥{}",
                command.getRegistNo(), bill.getBillNo(), bill.getPayableAmount().toPlainString());
        // 2201 取回的就医登记号落到账单头：2206/2207 组报文时从这里取，别再查一遍挂号单
        if (mdtrtId != null) {
            bill.setInsuranceMdtrtId(mdtrtId);
            bizSettlementBillMapper.updateById(bill);
        }

        // 医保患者（settlementMode=2）：挂号时自动调 2207，只扣医保个账，统筹恒 0（诊查费丙类）。
        // 资金类交易不做自动重发：2207 当场扣个账，超时重发有重复扣费风险，只单次上送；
        // 结果未知由 formalSettle 内部先冲正确认，仍失败则账单降级自费（settlementMode=1、splits=0），
        // 患者先全额付，后续医保恢复后操作员在窗口做「医保补结算」（冲正自费账→重走2206+2207→退多收）。
        // 账单不回滚——号要挂上、患者要走完付款流程，不能让他在窗口干等医保恢复。
        String insuranceWarning = registWarning;
        if (bill.getSettlementMode() != null && bill.getSettlementMode() == 2) {
            Exception lastErr = null;
            try {
                insuranceRealTimeSettleService.formalSettle(bill.getId());
                log.info("[挂号费] 医保自动结算成功 billNo={} 统筹 ¥{} 个账 ¥{} 现金自付 ¥{}",
                        bill.getBillNo(), NumUtil.plain(bill.getPoolAmount()),
                        NumUtil.plain(bill.getAccountAmount()), NumUtil.plain(bill.getSelfAmount()));
            } catch (Exception e) {
                lastErr = e;
                log.warn("[挂号费] 医保自动结算失败（不自动重发）billNo={} err={}", bill.getBillNo(), e.getMessage());
            }
            if (lastErr != null) {
                log.error("[挂号费] 医保自动结算失败 billNo={}，降级按自费出账 err={}", bill.getBillNo(), lastErr.getMessage());
                // 降级：账单改回全自费（同事务内改，不回滚记账/账单头）
                BigDecimal net = NumUtil.orZero(bill.getTotalAmount()).subtract(NumUtil.orZero(bill.getDiscountAmount()));
                bill.setSettlementMode(1);
                bill.setPoolAmount(BigDecimal.ZERO);
                bill.setAccountAmount(BigDecimal.ZERO);
                bill.setSelfAmount(net);
                bill.setPayableAmount(net);
                // 降级标记：医保补结算（InsuranceRealTimeSettleService#supplement）只认带此标记的单
                String marker = InsuranceRealTimeSettleService.DEGRADE_MARKER + "医保实时结算失败自动降级（"
                        + TextUtil.cut(lastErr.getMessage(), 120) + "）";
                bill.setRemark(TextUtil.cut(bill.getRemark() == null ? marker : bill.getRemark() + "；" + marker, 490));
                bizSettlementBillMapper.updateById(bill);
                // 行级 splits 同步清零
                List<BizSettlementBillItem> items = bizSettlementBillItemMapper.selectList(
                        new LambdaQueryWrapper<BizSettlementBillItem>().eq(BizSettlementBillItem::getBillId, bill.getId()));
                for (BizSettlementBillItem row : items) {
                    row.setPoolAmount(BigDecimal.ZERO);
                    row.setAccountAmount(BigDecimal.ZERO);
                    row.setSelfAmount(NumUtil.orZero(row.getAmount()).subtract(NumUtil.orZero(row.getDiscountAmount())));
                    bizSettlementBillItemMapper.updateById(row);
                }
                insuranceWarning = "医保实时结算失败，已按自费出账收费，后续可到收费窗口补医保统筹报销";
            }
        }
        // 另一条降级路径：出账时参保核验/平台连通失败，settle() 内已直接按自费出账并打标记——
        // 这条路不走上面的 formalSettle 提交，但操作员同样要被告知"此单可补医保"
        if (insuranceWarning == null && bill.getRemark() != null
                && bill.getRemark().contains(InsuranceRealTimeSettleService.DEGRADE_MARKER)) {
            insuranceWarning = "医保联网核验未通过，已按自费出账收费，后续可到收费窗口补医保统筹报销";
        }

        BillBriefVO vo = toBrief(bill);
        vo.setInsuranceWarning(insuranceWarning);
        // 挂号单侧要落这个号：门诊叫号、明细上传、退号冲正都按它找医保端那条就诊记录
        vo.setMdtrtId(mdtrtId);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelRegistCharge(CancelCommandVO command) {
        if (command == null || command.getBillId() == null) {
            return false;
        }
        boolean closed = paymentService.closeBill(command.getBillId(),
                TextUtil.hasText(command.getReason()) ? command.getReason() : "退号",
                TxnSourceEnum.CANCEL_REGIST.getCode());
        if (closed) {
            log.info("[挂号费] 退号联动整单撤销：billId={} 操作人={}",
                    command.getBillId(), command.getOperator());
        }
        return closed;
    }

    @Override
    public void cancelInsuranceOnRegist(Long billId, String mdtrtId, String idCard, String reason) {
        if (!TextUtil.hasText(mdtrtId)) {
            // 自费号：医保端从未登记过这次就诊，无需撤销
            return;
        }
        String billNo = null;
        if (billId != null) {
            BizSettlementBill bill = bizSettlementBillMapper.selectById(billId);
            billNo = bill == null ? null : bill.getBillNo();
        }
        String suffix = billNo == null ? mdtrtId : billNo;
        String why = TextUtil.hasText(reason) ? reason : "退号";

        // 1) 2208 冲正已扣的个账。没走过 2207 的单，医保端回「原结算流水不存在」，这属于正常放松
        if (billNo != null) {
            InsuranceChannelService.Receipt rev = insuranceChannelService.cancelRealtimeSettle(
                    billNo + "-2207", suffix + "-2208", why);
            boolean benign = rev != null && !rev.isSuccess() && rev.getErrMsg() != null
                    && rev.getErrMsg().contains("不存在");
            if (rev == null || (!rev.isSuccess() && !benign)) {
                // 冲正通道不通 = 医保侧可能仍扣着钱，退号必须停下，否则退现金 + 医保扣款 = 双收
                throw new BusinessException("医保结算冲正失败，暂不能退号："
                        + TextUtil.cut(rev == null ? "无响应" : rev.getErrMsg(), 160));
            }
        }
        // 2) 2205 撤销门诊明细：明细不撤，医保端会留「有费用没结算」的孤儿记录
        InsuranceChannelService.Receipt detailRev = insuranceChannelService.cancelDetail("11", mdtrtId, suffix + "-2205", why);
        if (detailRev == null || !detailRev.isSuccess()) {
            log.warn("[退号] 2205 明细撤销未成功（登记仍撤）mdtrt_id={} err={}", mdtrtId,
                    detailRev == null ? "无响应" : detailRev.getErrMsg());
        }
        // 3) 2202 撤销挂号登记：失败必须抛出，否则医保端一直挂着这次就诊
        InsuranceChannelService.Receipt registRev = insuranceChannelService.cancelRegist(
                mdtrtId, idCard, suffix + "-2202", why);
        if (registRev == null || !registRev.isSuccess()) {
            throw new BusinessException("医保挂号撤销失败，暂不能退号："
                    + TextUtil.cut(registRev == null ? "无响应" : registRev.getErrMsg(), 160));
        }
        log.info("[退号] 医保撤销链完成 billNo={} mdtrt_id={}（2208→2205→2202）", billNo, mdtrtId);
    }

    @Override
    public void uploadOutpatientVisit(String mdtrtId, String idCard, String deptName, String drName, String diagCode) {
        if (!TextUtil.hasText(mdtrtId)) {
            // 自费号：医保端没有登记，2203 无处可传
            return;
        }
        try {
            InsuranceChannelService.Receipt receipt = insuranceChannelService.uploadVisit(
                    mdtrtId, idCard, deptName, drName, diagCode, null, "VISIT-" + mdtrtId);
            if (receipt == null || !receipt.isSuccess()) {
                log.warn("[接诊] 2203 就诊信息上传未成功 mdtrt_id={} err={}", mdtrtId,
                        receipt == null ? "无响应" : receipt.getErrMsg());
            }
        } catch (Exception e) {
            // 医生已经在看病人：报文失败不能让叫号回滚
            log.warn("[接诊] 2203 就诊信息上传异常 mdtrt_id={} err={}", mdtrtId, e.getMessage());
        }
    }

    // ---------- 挂号试算（收费预估） ----------

    @Override
    public void uploadOutpatientVisitByRegist(Long registId, String idCard, String deptName, String drName,
                                              String diagCode, String diagName) {
        if (registId == null) {
            return;
        }
        try {
            // 本次门诊就诊的医保登记号落在挂号账单头上（encounterType=1、encounterId=registId），
            // 2201 失败降级自费的单这里是空的，直接跳过——医保端本来就没有这次就诊。
            BizSettlementBill bill = bizSettlementBillMapper.selectOne(new LambdaQueryWrapper<BizSettlementBill>()
                    .eq(BizSettlementBill::getEncounterType, 1)
                    .eq(BizSettlementBill::getEncounterId, registId)
                    .isNotNull(BizSettlementBill::getInsuranceMdtrtId)
                    .orderByDesc(BizSettlementBill::getId)
                    .last("LIMIT 1"));
            if (bill == null || !TextUtil.hasText(bill.getInsuranceMdtrtId())) {
                return;
            }
            String mdtrtId = bill.getInsuranceMdtrtId();
            // tradeNo 带 -DIAG 后缀：2203 允许对同一次就诊多次上送（信息变更），
            // 用后缀区分「接诊上传」和「病历保存补传」，医保台账上能看出这条是补的
            InsuranceChannelService.Receipt receipt = insuranceChannelService.uploadVisit(
                    mdtrtId, idCard, deptName, drName, diagCode, diagName, "VISIT-" + mdtrtId + "-DIAG");
            if (receipt == null || !receipt.isSuccess()) {
                log.warn("[病历] 2203 就诊信息补传未成功 mdtrt_id={} diag={} err={}", mdtrtId, diagCode,
                        receipt == null ? "无响应" : receipt.getErrMsg());
            }
        } catch (Exception e) {
            // 病历已经存进去了，医保报文失败只留痕，不能让结诊失败
            log.warn("[病历] 2203 就诊信息补传异常 registId={} err={}", registId, e.getMessage());
        }
    }

    @Override
    public BigDecimal getCoverageRatio(Integer settlementType, Integer medicalInsuranceType) {
        // 内部政策服务的险种键为费别名称(String)，端口按费别编码(Integer)入参：
        // 编码归一回标准费别名称后委托原服务，保留「精确匹配 → 按结算方式兜底、无配置返回 0」原逻辑。
        String insuranceTypeName = resolveInsuranceTypeName(medicalInsuranceType);
        return insurancePolicyService.getCoverageRatio(settlementType, insuranceTypeName);
    }

    // ---------- 住院结算状态 ----------

    @Override
    public SettlementStateVO state(Long admissionId) {
        SettlementStateVO state = new SettlementStateVO();
        if (admissionId == null) {
            state.setText("入院ID为空，无法校验结算状态");
            return state;
        }

        BizSettlementBill discharge = settlementBillService.latestDischargeBill(admissionId);
        if (discharge == null) {
            state.setSettled(false);
            state.setArrearsAmount(BigDecimal.ZERO);
            state.setText("尚未办理住院结算");
            return state;
        }

        boolean paidOff = isPaidOff(discharge);
        state.setSettled(true);
        state.setSettlementNo(discharge.getBillNo());
        state.setArrearsAmount(paidOff ? BigDecimal.ZERO : NumUtil.orZero(discharge.getPayableAmount()).subtract(NumUtil.orZero(discharge.getPaidAmount())));
        // settle_status 是旧表字段语义，四层后由账单状态推导：1-已结清 2-欠费
        state.setSettleStatus(paidOff ? InpatientSettleStatusEnum.CLEARED.getCode() : InpatientSettleStatusEnum.ARREARS.getCode());
        state.setText("已结算（" + (paidOff ? "已结清" : "欠费 " + state.getArrearsAmount().toPlainString() + " 元")
                + "，账单号 " + discharge.getBillNo() + "，" + BillStatusEnum.getLabel(discharge.getBillStatus()) + "）");
        return state;
    }

    @Override
    public ArrearsControlCheckResultVO checkNewOrderArrears(Long admissionId, Collection<Integer> orderClasses) {
        if (admissionId == null || orderClasses == null || orderClasses.isEmpty()) {
            return null;
        }
        ArrearsControlGateService.CheckResult check = arrearsControlGateService.checkNewOrder(
                new ArrearsControlGateService.OrderCheck(admissionId, new HashSet<>(orderClasses)));
        if (check == null || check.isAllowed()) {
            return null;
        }
        ArrearsControlCheckResultVO vo = new ArrearsControlCheckResultVO();
        vo.setAllowed(false);
        vo.setReason(check.getReason());
        return vo;
    }

    // ---------- 内部工具 ----------

    /**
     * 费别编码（MedicalInsuranceTypeEnum.settlementType）反查标准费别名称，供内部政策服务精确匹配；
     * 为空或识别不出返回 {@code null}，交由内部服务按结算方式兜底匹配。
     */
    private static String resolveInsuranceTypeName(Integer medicalInsuranceType) {
        if (medicalInsuranceType == null) {
            return null;
        }
        for (MedicalInsuranceTypeEnum e : MedicalInsuranceTypeEnum.values()) {
            if (medicalInsuranceType.equals(e.getSettlementType())) {
                return e.getName();
            }
        }
        return null;
    }

    /**
     * 是否已付清：应缴为 0 也算付清（0 元账单没有收款流水，但确实结清了）。
     */
    private boolean isPaidOff(BizSettlementBill bill) {
        return NumUtil.orZero(bill.getPayableAmount()).subtract(NumUtil.orZero(bill.getPaidAmount())).compareTo(BigDecimal.ZERO) <= 0;
    }

    private FeeBookDTO buildBook(RegistChargeCommandVO command, String itemName, String itemCode,
                                 BigDecimal amount, int catalogType) {
        FeeBookDTO dto = new FeeBookDTO();
        dto.setPatientId(command.getPatientId());
        dto.setPatientNo(command.getPatientNo());
        dto.setPatientName(command.getPatientName());
        dto.setEncounterType(EncounterTypeEnum.OUTPATIENT.getCode());
        dto.setEncounterId(command.getRegistId());
        dto.setEncounterNo(command.getRegistNo());
        dto.setDeptId(command.getDeptId());
        dto.setDeptName(command.getDeptName());
        dto.setDoctorId(command.getDoctorId());
        dto.setDoctorName(command.getDoctorName());
        dto.setItemType(PaymentItemTypeEnum.REGISTRATION_FEE.getCode());
        dto.setItemCode(itemCode);
        dto.setItemName(itemName);
        dto.setUnit("次");
        dto.setPrice(amount);
        dto.setQuantity(BigDecimal.ONE);
        dto.setSourceType(FeeSourceTypeEnum.REGISTRATION.getCode());
        dto.setSourceId(command.getRegistId());
        dto.setSourceNo(command.getRegistNo());
        dto.setCatalogType(catalogType);
        return dto;
    }

    /**
     * 加收项院内码与名称（按职级档位映射）。
     * 普通档(1/null)不加收，本方法只在 surchargeFee > 0 时调用，对应档位 2/3/4。
     * 院内码沿用主项前缀 ZCF + 加收标记 + 档位码；档位文案见 TitleTierMapping.tierLabel，
     * 国家医保编码见价表 PolicyPriceVO.ybCode（运行时由价格表提供，不再写死）。
     */
    private static SurchargeMeta surchargeMeta(Integer tier) {
        if (tier == null || tier == TitleTierMapping.TIER_GENERAL) {
            // 兜底：正常不会走到这里（surchargeFee>0 已拦截普通档），给出可识别的回落值而非 NPE
            return new SurchargeMeta("ZCF_ADD_0", "门诊诊查费加收");
        }
        return new SurchargeMeta("ZCF_ADD_" + tier, "门诊诊查费加收(" + TitleTierMapping.tierLabel(tier) + ")");
    }

    private BillBriefVO toBrief(BizSettlementBill bill) {
        BillBriefVO brief = new BillBriefVO();
        brief.setBillId(bill.getId());
        brief.setBillNo(bill.getBillNo());
        brief.setBillStatus(bill.getBillStatus());
        brief.setPayableAmount(bill.getPayableAmount());
        BigDecimal paid = NumUtil.orZero(bill.getPaidAmount()).subtract(NumUtil.orZero(bill.getRefundAmount()));
        brief.setPaidAmount(paid.signum() < 0 ? BigDecimal.ZERO : paid);
        return brief;
    }

    private static FeeRecordVO toFeeVO(BizFeeRecord row) {
        if (row == null) {
            return null;
        }
        FeeRecordVO vo = new FeeRecordVO();
        vo.setId(row.getId());
        vo.setFeeNo(row.getFeeNo());
        vo.setAmount(row.getAmount());
        return vo;
    }

    /** 加收项载体：院内码 + 展示名称 */
    private static final class SurchargeMeta {
        private final String code;
        private final String name;

        private SurchargeMeta(String code, String name) {
            this.code = code;
            this.name = name;
        }
    }

    // ---------- 医保目录类别（与 2204/2301 明细上传同一口径） ----------

    @Override
    public Integer resolveYbCatalogType(Integer paymentItemType, String itemCode) {
        if (!TextUtil.hasText(itemCode)) {
            return FeeCatalogTypeEnum.SELF_PAY.getCode();
        }
        Map<String, Integer> hit = resolveYbCatalogTypes(paymentItemType, List.of(itemCode));
        return hit.getOrDefault(itemCode, FeeCatalogTypeEnum.SELF_PAY.getCode());
    }

    @Override
    public Map<String, Integer> resolveYbCatalogTypes(Integer paymentItemType, Collection<String> itemCodes) {
        if (itemCodes == null || itemCodes.isEmpty()) {
            return Map.of();
        }
        List<String> codes = itemCodes.stream().filter(TextUtil::hasText).distinct().toList();
        if (codes.isEmpty()) {
            return Map.of();
        }
        Map<String, YbMappingMatchVO> mappings = ybMappingService.matchByItemCodes(codes);
        Integer ybItemType = YbMappingService.mappingItemTypeOf(paymentItemType);
        Map<String, Integer> out = new HashMap<>();
        for (String code : codes) {
            YbMappingMatchVO m = mappings.get(YbMappingService.matchKey(ybItemType, code));
            if (m == null) {
                // 字典外编码（item_type=6-账单项目）兜底反查：与 2204/2301 明细上传同口径
                m = mappings.get(YbMappingService.matchKey(YbMappingItemTypeEnum.LEDGER.getCode(), code));
            }
            if (m == null || !TextUtil.hasText(m.getYbCode())) {
                out.put(code, FeeCatalogTypeEnum.SELF_PAY.getCode());
                continue;
            }
            FeeCatalogTypeEnum level = FeeCatalogTypeEnum.fromCode(m.getInsuranceLevel());
            boolean usable = level != null && level != FeeCatalogTypeEnum.SELF_PAY;
            out.put(code, usable ? level.getCode() : FeeCatalogTypeEnum.SELF_PAY.getCode());
        }
        return out;
    }
}
