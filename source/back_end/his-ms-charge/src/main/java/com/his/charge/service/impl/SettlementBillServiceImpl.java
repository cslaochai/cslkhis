package com.his.charge.service.impl;

import com.his.spi.vo.BillFeeTypeSumVO;
import com.his.spi.vo.BizSettlementBillVO;
import com.his.spi.vo.PendingBillItemVO;
import com.his.spi.vo.PendingBillVO;
import com.his.spi.vo.PatientBriefVO;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.charge.config.InsuranceProperties;
import com.his.charge.dto.BillPageQueryDTO;
import com.his.charge.dto.BillSettleUpsertDTO;
import com.his.charge.dto.BillVoidDTO;
import com.his.charge.dto.PendingEncounterPageQueryDTO;
import com.his.charge.entity.*;
import com.his.charge.mapper.BizPaymentTxnMapper;
import com.his.charge.mapper.BizSettlementBillItemMapper;
import com.his.charge.mapper.BizSettlementBillMapper;
import com.his.charge.service.*;
import com.his.charge.vo.*;
import com.his.charge.service.DrgSimService;
import com.his.spi.vo.PendingBillItemVO;
import com.his.spi.vo.PendingBillVO;
import com.his.common.base.PageResult;
import com.his.common.enums.*;
import com.his.common.exception.BusinessException;
import com.his.common.util.NumUtil;
import com.his.common.util.TextUtil;
import com.his.spi.service.PatientFacadeService;
import com.his.spi.service.OpdLogStatusFacadeService;
import com.his.spi.vo.PatientBriefVO;
import com.his.spi.service.InpatientFacadeService;
import com.his.spi.vo.AdmissionBriefVO;
import com.his.charge.service.InsurancePolicyService;
import com.his.spi.service.RedisSequenceService;
import com.his.common.utils.UserUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 结算账单实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SettlementBillServiceImpl extends ServiceImpl<BizSettlementBillMapper, BizSettlementBill>
        implements SettlementBillService {

    private static final int AMOUNT_SCALE = 2;
    private static final int QTY_SCALE = 2;

    private static final int W_BILL_NO = 32;
    private static final int W_PATIENT_NO = 32;
    private static final int W_PATIENT_NAME = 50;
    private static final int W_ENCOUNTER_NO = 32;
    private static final int W_DEPT_NAME = 100;
    private static final int W_ITEM_CODE = 32;
    private static final int W_ITEM_NAME = 200;
    private static final int W_SPEC = 100;
    private static final int W_UNIT = 20;
    private static final int W_INSURANCE_TYPE = 32;
    private static final int W_BILL_BY_NAME = 64;
    private static final int W_VOID_REASON = 200;
    private static final int W_CLOSE_REASON = 200;
    private static final int W_REMARK = 500;

    private final FeeRecordService feeRecordService;

    private final InsuranceSettlementService insuranceSettlementService;

    private final SourceAdvanceService sourceAdvanceService;

    private final BizSettlementBillItemMapper bizSettlementBillItemMapper;

    private final BizPaymentTxnMapper bizPaymentTxnMapper;

    private final PatientFacadeService patientFacadeService;
    private final InpatientFacadeService inpatientFacadeService;

    private final InsurancePolicyService insurancePolicyService;

    private final RedisSequenceService redisSequenceService;

    private final InsuranceChannelService insuranceChannelService;

    private final InsuranceProperties insuranceProperties;

    private final DrgSimService drgSimService;

    /** 就诊状态冗余列：账单收齐/退回/作废后按账单刷新（「未缴费」↔「待签到」靠它翻面） */
    private final OpdLogStatusFacadeService opdLogStatusFacadeService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BizSettlementBill settle(BillSettleUpsertDTO settleUpsertDTO) {
        Draft draft = draft(settleUpsertDTO);
        List<BizFeeRecord> rows = draft.rows();
        List<BizSettlementBillItem> items = draft.items();
        PatientInsurance insurance = draft.insurance();
        BigDecimal discount = draft.discount();
        BigDecimal total = draft.total();
        BizFeeRecord first = rows.get(0);

        BizSettlementBill bill = new BizSettlementBill();
        bill.setBillNo(TextUtil.cut(redisSequenceService.generateBillNo(), W_BILL_NO));
        bill.setPatientId(first.getPatientId());
        bill.setPatientNo(TextUtil.cut(first.getPatientNo(), W_PATIENT_NO));
        bill.setPatientName(TextUtil.cut(first.getPatientName(), W_PATIENT_NAME));
        bill.setEncounterType(first.getEncounterType());
        bill.setEncounterId(first.getEncounterId());
        bill.setEncounterNo(TextUtil.cut(first.getEncounterNo(), W_ENCOUNTER_NO));
        bill.setBillType(resolveBillType(settleUpsertDTO.getBillType()).getCode());
        bill.setFeeCount(items.size());
        bill.setTotalAmount(total);
        bill.setDiscountAmount(discount);
        bill.setSettlementMode(insurance.mode().getCode());
        bill.setInsuranceType(TextUtil.cut(insurance.type(), W_INSURANCE_TYPE));
        bill.setPoolAmount(draft.pool());
        bill.setAccountAmount(draft.account());
        bill.setSelfAmount(draft.self());
        bill.setPayableAmount(draft.payable());
        bill.setPaidAmount(BigDecimal.ZERO);
        bill.setRefundAmount(BigDecimal.ZERO);
        // 医保全额报销时个人应缴为 0：没有一分钱要收，出账即结清，close_reason 说清为什么"没流水却已支付"
        if (draft.payable().signum() == 0) {
            bill.setBillStatus(BillStatusEnum.PAID.getCode());
            bill.setPayTime(LocalDateTime.now());
            bill.setCloseReason(TextUtil.cut("医保全额报销，个人无应缴", W_CLOSE_REASON));
        } else if (BillTypeEnum.DISCHARGE.getCode().equals(bill.getBillType()) && draft.payable().signum() > 0) {
            // 出院结算且有欠费：设为 6-挂账/欠费，联动住院欠费管控策略欠费追缴流程
            bill.setBillStatus(6);
        } else {
            bill.setBillStatus(BillStatusEnum.UNPAID.getCode());
        }
        bill.setBillDate(LocalDate.now());
        bill.setBillTime(LocalDateTime.now());
        bill.setBillById(UserUtils.getCurrentUser().getEmployeeId());
        bill.setBillByName(TextUtil.cut(UserUtils.getCurrentUser().getRealName(), W_BILL_BY_NAME));
        // 出账时按自费降级（参保核验未过/平台不可用等）：remark 追加医保降级标记，补结算（supplement）只认带标记的单
        String remarkBase = settleUpsertDTO.getRemark();
        if (insurance.downgradeReason() != null) {
            String marker = InsuranceRealTimeSettleService.DEGRADE_MARKER + insurance.downgradeReason();
            remarkBase = remarkBase == null || remarkBase.isEmpty() ? marker : remarkBase + "；" + marker;
        }
        bill.setRemark(TextUtil.cut(remarkBase, W_REMARK));
        this.save(bill);

        for (BizSettlementBillItem item : items) {
            item.setBillId(bill.getId());
            item.setBillNo(bill.getBillNo());
            bizSettlementBillItemMapper.insert(item);
        }
        // 锁定放最后：任何一个环节异常都会整笔回滚，不会留下"账单生成了、费用还没锁"的空账单
        List<Long> feeIds = new ArrayList<>();
        for (BizFeeRecord row : rows) {
            feeIds.add(row.getId());
        }
        feeRecordService.lockToBill(feeIds, bill.getId());

        // 医保清单是账单的产物：有统筹记账才出（全自费/全丙类没有要报给医保的钱）。
        insuranceSettlementService.generateFromBill(bill, items, insurance.coverageRatio());

        // 应缴为 0 的账单不会有收款流水，也就永远不会有人替它跑 refreshFromTxns：
        // 结清与来源推进必须在这里一次做完，否则全额报销的处方永远停在「已锁定 + 未缴费」、药房发不了药
        if (BillStatusEnum.PAID.getCode().equals(bill.getBillStatus())) {
            feeRecordService.markSettledByBill(bill.getId());
            sourceAdvanceService.advanceByBill(bill);
        }

        // DRG 分组自动触发：仅住院出院结算（encounter_type=2 + bill_type=DISCHARGE）才跑。
        // 分组是可选增强，任何异常（首页未建、主诊断为空、规则引擎报错）都不能让结算回滚 ——
        // 用 try-catch 包一层，分组链路自身也会对「首页不存在/主诊断为空」静默返回 null。
        if (bill.getEncounterType() != null && bill.getEncounterType() == 2
                && BillTypeEnum.DISCHARGE.getCode().equals(bill.getBillType())) {
            try {
                drgSimService.simulateByEncounter(bill.getEncounterId(), null);
                log.info("[DRG分组] 出院结算账单 {} 患者 {} 自动分组完成（版本默认）", bill.getBillNo(), bill.getPatientName());
            } catch (Exception e) {
                log.error("[DRG分组] 出院结算账单 {} 患者 {} 自动分组异常，不阻断结算：{}",
                        bill.getBillNo(), bill.getPatientName(), e.getMessage(), e);
            }
        }

        log.info("[结算] 账单 {} 患者 {} 行 {} 应收 ¥{} 优惠 ¥{} 统筹 ¥{} 应缴 ¥{}",
                bill.getBillNo(), bill.getPatientName(), items.size(), total.toPlainString(),
                discount.toPlainString(), draft.pool().toPlainString(), draft.payable().toPlainString());
        return bill;
    }

    @Override
    public BillPreviewVO previewSettlement(BillSettleUpsertDTO settleUpsertDTO) {
        Draft draft = draft(settleUpsertDTO);
        BillPreviewVO vo = new BillPreviewVO();
        vo.setEncounterType(settleUpsertDTO.getEncounterType());
        vo.setEncounterId(settleUpsertDTO.getEncounterId());
        vo.setFeeCount(draft.rows().size());
        vo.setTotalAmount(draft.total());
        vo.setDiscountAmount(draft.discount());
        vo.setPoolAmount(draft.pool());
        vo.setAccountAmount(draft.account());
        vo.setSelfAmount(draft.self());
        vo.setPayableAmount(draft.payable());
        vo.setSettlementMode(draft.insurance().mode().getCode());
        vo.setSettlementModeText(draft.insurance().mode().getDesc());
        vo.setInsuranceType(draft.insurance().type());
        vo.setCoverageRatio(draft.insurance().coverageRatio());
        List<BizSettlementBillItem> items = draft.items();
        vo.setItems(items);
        vo.setPatientId(items.isEmpty() ? null : items.get(0).getPatientId());
        return vo;
    }

    /**
     * 出账前的全部计算：取行 → 校验 → 逐行 split → 摊优惠 → 合计。
     *
     * <p>{@link #settle} 与 {@link #previewSettlement} 共用这一份，所以"试算说该收多少"
     * 与"出账开出多少"必然是同一个数 —— 住院结算原先逐单调旧试算再汇总，
     * 出账时又算一遍，两边一漂移就是小票和结算单对不上。
     */
    private Draft draft(BillSettleUpsertDTO upsertDTO) {
        if (EncounterTypeEnum.fromCode(upsertDTO.getEncounterType()) == null || upsertDTO.getEncounterId() == null) {
            throw new BusinessException("缺少就诊标识，无法结算");
        }
        List<BizFeeRecord> rows = pickRows(upsertDTO);
        BigDecimal total = BigDecimal.ZERO;
        for (BizFeeRecord row : rows) {
            total = total.add(NumUtil.orZero(row.getAmount()));
        }
        total = NumUtil.scale(total, AMOUNT_SCALE);
        if (total.signum() < 0) {
            throw new BusinessException("本次选中费用的净额为负（" + total.toPlainString() + "），红冲行请随其原行一起结算");
        }
        if (total.signum() == 0) {
            // 净额为 0 的账单不产生任何资金事实，落一张空账单只会让日结多一条对不上的记录
            throw new BusinessException("本次结算金额为 0，无需出账（免收请改为不记账，而不是记一笔 0 元）");
        }

        BigDecimal discount = NumUtil.scale(upsertDTO.getDiscountAmount() == null ? BigDecimal.ZERO : upsertDTO.getDiscountAmount(), AMOUNT_SCALE);
        if (discount.signum() < 0) {
            throw new BusinessException("优惠金额不能为负");
        }
        if (discount.compareTo(total) >= 0) {
            throw new BusinessException("优惠不能大于或等于应收合计（全额免单请走「不记账 + 结清说明」，不要出账单）");
        }

        BizFeeRecord first = rows.get(0);
        PatientInsurance insurance = resolveInsurance(first.getPatientId(), first.getEncounterId(),
                upsertDTO.getSettlementMode(), first.getEncounterType());
        List<BizSettlementBillItem> items = buildItems(first, rows, discount, insurance);

        BigDecimal pool = sum(items, BizSettlementBillItem::getPoolAmount);
        BigDecimal account = sum(items, BizSettlementBillItem::getAccountAmount);
        BigDecimal self = sum(items, BizSettlementBillItem::getSelfAmount);
        BigDecimal payable = NumUtil.scale(total.subtract(discount).subtract(pool).subtract(account), AMOUNT_SCALE);
        return new Draft(rows, items, insurance, total, discount, pool, account, self, payable);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void voidBill(BillVoidDTO dto) {
        if (dto.getBillId() == null) {
            throw new BusinessException("缺少账单");
        }
        if (!TextUtil.hasText(dto.getReason())) {
            throw new BusinessException("缺少作废原因");
        }
        BizSettlementBill bill = this.getById(dto.getBillId());
        if (bill == null) {
            throw new BusinessException("账单不存在");
        }
        if (BillStatusEnum.VOIDED.getCode().equals(bill.getBillStatus())) {
            return;
        }
        if (NumUtil.orZero(bill.getPaidAmount()).subtract(NumUtil.orZero(bill.getRefundAmount())).signum() > 0) {
            throw new BusinessException("该账单已有收款，作废会把已收的钱凭空抹掉，请走退费");
        }
        List<BizSettlementBillItem> items = bizSettlementBillItemMapper.selectByBill(bill.getId());
        List<Long> feeIds = new ArrayList<>();
        for (BizSettlementBillItem item : items) {
            feeIds.add(item.getFeeRecordId());
        }

        bill.setBillStatus(BillStatusEnum.VOIDED.getCode());
        bill.setVoidById(UserUtils.getCurrentUser().getEmployeeId());
        bill.setVoidByName(TextUtil.cut(UserUtils.getCurrentUser().getRealName(), W_BILL_BY_NAME));
        bill.setVoidTime(LocalDateTime.now());
        bill.setVoidReason(TextUtil.cut(dto.getReason(), W_VOID_REASON));
        this.updateById(bill);

        if (!feeIds.isEmpty()) {
            feeRecordService.releaseFromBill(feeIds);
        }
        // 账单作废必须给医保清单一个出口：已报盘的发 4102 撤回，没报盘的直接置已作废，
        // 否则清单会留在「待结算」列表里，等着被人报一张账单已经不存在的 4101
        insuranceSettlementService.voidByBill(bill.getId(), dto.getReason());
        // 账单作废 = 这笔挂号没有欠账了，门诊日志状态要立刻重算
        opdLogStatusFacadeService.refreshByBill(bill.getId());
        log.info("[取消结算] 账单 {} 作废，解锁记账行 {} 条，原因：{}", bill.getBillNo(), feeIds.size(), dto.getReason());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void linkRedoChain(Long newBillId, Long origBillId) {
        if (newBillId == null || origBillId == null) {
            throw new BusinessException("缺少账单ID");
        }
        BizSettlementBill newBill = this.getById(newBillId);
        if (newBill == null) {
            throw new BusinessException("新账单不存在");
        }
        BizSettlementBill origBill = this.getById(origBillId);
        if (origBill == null) {
            throw new BusinessException("原账单不存在");
        }
        newBill.setOrigBillId(origBillId);
        this.updateById(newBill);
        log.info("[红冲链] 新账单 {} 指向原账单 {}", newBill.getBillNo(), origBill.getBillNo());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BizSettlementBill refreshFromTxns(Long billId) {
        BizSettlementBill bill = this.getById(billId);
        if (bill == null) {
            throw new BusinessException("账单不存在");
        }
        BigDecimal charged = NumUtil.scale(NumUtil.orZero(bizPaymentTxnMapper.sumChargedByBill(billId)), AMOUNT_SCALE);
        BigDecimal refunded = NumUtil.scale(NumUtil.orZero(bizPaymentTxnMapper.sumRefundedByBill(billId)), AMOUNT_SCALE);
        BigDecimal net = NumUtil.scale(charged.subtract(refunded), AMOUNT_SCALE);
        BigDecimal payable = NumUtil.scale(NumUtil.orZero(bill.getPayableAmount()), AMOUNT_SCALE);

        bill.setPaidAmount(charged);
        bill.setRefundAmount(refunded);
        if (!BillStatusEnum.VOIDED.getCode().equals(bill.getBillStatus())) {
            if (net.compareTo(payable) >= 0) {
                boolean justPaid = !BillStatusEnum.PAID.getCode().equals(bill.getBillStatus());
                if (justPaid) {
                    bill.setPayTime(LocalDateTime.now());
                }
                bill.setBillStatus(BillStatusEnum.PAID.getCode());
                // 钱真正收齐了，记账行才从「2-已锁定」提为「3-已结算」：
                // 这一步不在这里做，账单付清了费用行还挂着锁定，退费门禁（只认已结算）就把能退的钱挡在外面
                int settled = feeRecordService.markSettledByBill(billId);
                if (settled > 0) {
                    log.info("[结算] 账单 {} 付清，记账行提为已结算 {} 条", bill.getBillNo(), settled);
                }
                // 来源单据只在「转为已支付」这一刻推进一次：部分收款时处方不能先变成已缴费，
                // 否则发药窗口按方发药会把还没收够钱的药发出去
                if (justPaid) {
                    sourceAdvanceService.advanceByBill(bill);
                }
            } else if (net.signum() > 0) {
                bill.setBillStatus(BillStatusEnum.PARTIAL_PAID.getCode());
            } else if (refunded.signum() > 0) {
                // 收过的钱全退回去了：这张账单没有欠账，但也不能算"已支付"
                bill.setBillStatus(BillStatusEnum.REFUNDED.getCode());
            } else {
                bill.setBillStatus(BillStatusEnum.UNPAID.getCode());
            }
        }
        this.updateById(bill);
        // 账单状态变了（付清/部分/全退/未付），门诊日志的「未缴费」↔「待签到」跟着翻面
        opdLogStatusFacadeService.refreshByBill(bill.getId());
        return bill;
    }

    /**
     * 退费后重算账单金额。
     *
     * <p>账单行是出账那一刻的快照，红冲只动记账行、不动快照；所以退完必须按<b>剩余有效金额</b>
     * 把单头的应收/优惠/统筹/个账/应缴重算一遍，否则账单还是「1500 应收、1000 实收、欠 500」，
     * 而明细里已经退掉的 750 根本不在应收里了 —— 欠费追缴、日结、医保补结算全都会算错。
     * 这就是出院结算后退费必须走「红冲费用 → 重新结算」的原因，重算等价于重新结算的结果。
     *
     * <p>逐行按「剩余金额 / 原金额」的占比折算行级优惠与医保三段分摊，个付用减法兜尾差，
     * 保证 total = discount + pool + account + self 恒等，不出现分位漂移。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public BizSettlementBill recalcAfterRefund(Long billId) {
        BizSettlementBill bill = getByIdForUpdate(billId);
        List<BizSettlementBillItem> items = bizSettlementBillItemMapper.selectByBill(billId);
        if (CollectionUtils.isEmpty(items)) {
            return bill;
        }
        List<Long> feeIds = items.stream().map(BizSettlementBillItem::getFeeRecordId).filter(Objects::nonNull)
                .collect(Collectors.toList());
        Map<Long, BizFeeRecord> feeById = feeRecordService.listByIds(feeIds).stream()
                .collect(Collectors.toMap(BizFeeRecord::getId, Function.identity(), (a, b) -> a));

        BigDecimal total = BigDecimal.ZERO;
        BigDecimal discount = BigDecimal.ZERO;
        BigDecimal pool = BigDecimal.ZERO;
        BigDecimal account = BigDecimal.ZERO;
        BigDecimal self = BigDecimal.ZERO;
        int alive = 0;
        for (BizSettlementBillItem item : items) {
            BigDecimal amount = NumUtil.scale(NumUtil.orZero(item.getAmount()), AMOUNT_SCALE);
            BizFeeRecord fee = feeById.get(item.getFeeRecordId());
            BigDecimal refunded = NumUtil.scale(NumUtil.orZero(fee == null ? null : fee.getRefundedAmount()), AMOUNT_SCALE);
            BigDecimal left = amount.subtract(refunded);
            if (left.signum() <= 0) {
                continue;
            }
            alive++;
            BigDecimal ratio = amount.signum() == 0 ? BigDecimal.ZERO
                    : left.divide(amount, 6, RoundingMode.HALF_UP);
            BigDecimal lineDiscount = NumUtil.scale(NumUtil.orZero(item.getDiscountAmount()).multiply(ratio), AMOUNT_SCALE);
            BigDecimal linePool = NumUtil.scale(NumUtil.orZero(item.getPoolAmount()).multiply(ratio), AMOUNT_SCALE);
            BigDecimal lineAccount = NumUtil.scale(NumUtil.orZero(item.getAccountAmount()).multiply(ratio), AMOUNT_SCALE);
            BigDecimal lineSelf = left.subtract(lineDiscount).subtract(linePool).subtract(lineAccount);
            if (lineSelf.signum() < 0) {
                lineSelf = BigDecimal.ZERO;
            }
            total = total.add(left);
            discount = discount.add(lineDiscount);
            pool = pool.add(linePool);
            account = account.add(lineAccount);
            self = self.add(lineSelf);
        }
        bill.setFeeCount(alive);
        bill.setTotalAmount(NumUtil.scale(total, AMOUNT_SCALE));
        bill.setDiscountAmount(NumUtil.scale(discount, AMOUNT_SCALE));
        bill.setPoolAmount(NumUtil.scale(pool, AMOUNT_SCALE));
        bill.setAccountAmount(NumUtil.scale(account, AMOUNT_SCALE));
        bill.setSelfAmount(NumUtil.scale(self, AMOUNT_SCALE));
        // 应缴 = 患者负担合计（个账 + 现金），个账部分早已作为收款流水记账（paid_amount 含它），
        // 这里再减 account 会让「欠费 = payable - paid」把个账扣两次（门诊 9 元单实测只剩 1.8 可收）
        bill.setPayableAmount(NumUtil.scale(total.subtract(discount).subtract(pool), AMOUNT_SCALE));
        this.updateById(bill);
        log.info("[退费重算] 账单 {} 剩余应收 ¥{}（统筹 ¥{} 个账 ¥{} 个付 ¥{} 应缴 ¥{}，行 {} 条）",
                bill.getBillNo(), bill.getTotalAmount(), bill.getPoolAmount(), bill.getAccountAmount(),
                bill.getSelfAmount(), bill.getPayableAmount(), alive);
        return bill;
    }

    @Override
    public BizSettlementBill getByIdForUpdate(Long billId) {
        BizSettlementBill bill = baseMapper.selectByIdForUpdate(billId);
        if (bill == null) {
            throw new BusinessException("账单不存在");
        }
        return bill;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BizSettlementBillVO settleVO(BillSettleUpsertDTO settleUpsertDTO) {
        return toVO(settle(settleUpsertDTO));
    }

    @Override
    public PendingFeeVO pendingFees(Integer encounterType, Long encounterId) {
        if (EncounterTypeEnum.fromCode(encounterType) == null || encounterId == null) {
            throw new BusinessException("缺少就诊标识");
        }
        List<BizFeeRecord> rows = feeRecordService.listPending(encounterType, encounterId);
        List<BizFeeRecordVO> fees = new ArrayList<>(rows.size());
        BigDecimal total = BigDecimal.ZERO;
        for (BizFeeRecord row : rows) {
            BizFeeRecordVO vo = new BizFeeRecordVO();
            BeanUtils.copyProperties(row, vo);
            fees.add(vo);
            total = total.add(NumUtil.orZero(row.getAmount()));
        }
        PendingFeeVO result = new PendingFeeVO();
        result.setFees(fees);
        result.setTotalAmount(total);
        result.setUnpaidBillAmount(unpaidAmount(encounterType, encounterId));
        return result;
    }

    @Override
    public BigDecimal unpaidAmount(Integer encounterType, Long encounterId) {
        if (encounterType == null || encounterId == null) {
            return BigDecimal.ZERO;
        }
        return NumUtil.scale(NumUtil.orZero(baseMapper.sumUnpaidGap(encounterType, encounterId)), AMOUNT_SCALE);
    }

    @Override
    public List<BizSettlementBill> listByEncounter(Integer encounterType, Long encounterId) {
        return this.list(new LambdaQueryWrapper<BizSettlementBill>()
                .eq(BizSettlementBill::getEncounterType, encounterType)
                .eq(BizSettlementBill::getEncounterId, encounterId)
                .orderByDesc(BizSettlementBill::getId));
    }

    @Override
    public BizSettlementBill latestDischargeBill(Long admissionId) {
        if (admissionId == null) {
            return null;
        }
        BizSettlementBill latest = null;
        for (BizSettlementBill bill : listByEncounter(EncounterTypeEnum.INPATIENT.getCode(), admissionId)) {
            // 中途结算与门诊账单都不算出院结算；作废的那张是"这次结算撤销了、要重结"，也不算
            if (!BillTypeEnum.DISCHARGE.getCode().equals(bill.getBillType())
                    || BillStatusEnum.VOIDED.getCode().equals(bill.getBillStatus())) {
                continue;
            }
            if (latest == null || bill.getId() > latest.getId()) {
                latest = bill;
            }
        }
        return latest;
    }

    @Override
    public PageResult<BizSettlementBillVO> selectPage(BillPageQueryDTO query) {
        Page<BizSettlementBill> page = this.page(new Page<>(query.getPageNum(), query.getPageSize()),
                buildWrapper(query));
        List<BizSettlementBillVO> records = new ArrayList<>();
        for (BizSettlementBill bill : page.getRecords()) {
            records.add(toVO(bill));
        }
        // 费用构成：整页账单一次性按费用类别聚合，避免逐单查（N+1）
        List<Long> billIds = records.stream().map(BizSettlementBillVO::getId)
                .filter(java.util.Objects::nonNull).toList();
        if (!billIds.isEmpty()) {
            Map<Long, List<BillFeeTypeSumVO>> byBill = bizSettlementBillItemMapper.sumByBillIds(billIds).stream()
                    .collect(java.util.stream.Collectors.groupingBy(BillFeeTypeSumVO::getBillId));
            for (BizSettlementBillVO vo : records) {
                vo.setFeeComposition(byBill.getOrDefault(vo.getId(), java.util.Collections.emptyList()));
            }
        }
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    @Override
    public PageResult<PendingEncounterVO> pendingEncounterPage(PendingEncounterPageQueryDTO query) {
        if (EncounterTypeEnum.fromCode(query.getEncounterType()) == null) {
            throw new BusinessException("就诊类型取值不合法");
        }
        IPage<PendingEncounterVO> page = baseMapper.selectPendingEncounterPage(
                new Page<>(query.getPageNum(), query.getPageSize()), query);
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), page.getRecords());
    }

    @Override
    public List<PendingBillVO> pendingBillViews(Long patientId) {
        if (patientId == null) {
            return List.of();
        }
        List<BizSettlementBill> bills = this.list(new LambdaQueryWrapper<BizSettlementBill>()
                .eq(BizSettlementBill::getPatientId, patientId)
                .in(BizSettlementBill::getBillStatus,
                        BillStatusEnum.UNPAID.getCode(), BillStatusEnum.PARTIAL_PAID.getCode())
                .orderByDesc(BizSettlementBill::getId));
        List<PendingBillVO> result = new ArrayList<>(bills.size());
        for (BizSettlementBill bill : bills) {
            PendingBillVO vo = new PendingBillVO();
            vo.setId(bill.getId());
            vo.setBillNo(bill.getBillNo());
            vo.setEncounterNo(bill.getEncounterNo());
            vo.setPayableAmount(bill.getPayableAmount());
            vo.setBillTime(bill.getBillTime());
            vo.setBillStatus(bill.getBillStatus());
            List<BizSettlementBillItem> items = bizSettlementBillItemMapper.selectByBill(bill.getId());
            vo.setDetails(toPendingBillItems(items));
            vo.setPoolAmount(sumColumn(items, BizSettlementBillItem::getPoolAmount));
            vo.setAccountAmount(sumColumn(items, BizSettlementBillItem::getAccountAmount));
            vo.setSelfAmount(sumColumn(items, BizSettlementBillItem::getSelfAmount));
            result.add(vo);
        }
        return result;
    }

    /**
     * 摊行 → 患者端明细行。医保拆分三列原样透出：患者端「自付为什么这么多」靠它自证。
     */
    private List<PendingBillItemVO> toPendingBillItems(List<BizSettlementBillItem> items) {
        List<PendingBillItemVO> details = new ArrayList<>(items.size());
        for (BizSettlementBillItem it : items) {
            PendingBillItemVO d = new PendingBillItemVO();
            d.setItemName(it.getItemName());
            d.setAmount(it.getAmount());
            d.setDeptName(it.getDeptName());
            d.setSpecification(it.getSpecification());
            d.setUnit(it.getUnit());
            d.setPrice(it.getPrice());
            d.setQuantity(it.getQuantity());
            d.setPoolAmount(it.getPoolAmount());
            d.setAccountAmount(it.getAccountAmount());
            d.setSelfAmount(it.getSelfAmount());
            d.setCatalogType(it.getCatalogType());
            details.add(d);
        }
        return details;
    }

    /**
     * 明细行某金额列求和（null 当 0）。患者端账单头的「医保报多少/自付多少」用它汇总。
     */
    private BigDecimal sumColumn(List<BizSettlementBillItem> items,
                                 Function<BizSettlementBillItem, BigDecimal> getter) {
        return items.stream()
                .map(getter)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Override
    public List<BizSettlementBillItemVO> listItemsByPatient(Long patientId) {
        if (patientId == null) {
            return List.of();
        }
        List<BizSettlementBillItem> rows = bizSettlementBillItemMapper.selectList(new LambdaQueryWrapper<BizSettlementBillItem>()
                .eq(BizSettlementBillItem::getPatientId, patientId)
                .orderByDesc(BizSettlementBillItem::getId));
        List<BizSettlementBillItemVO> vos = new ArrayList<>(rows.size());
        for (BizSettlementBillItem row : rows) {
            BizSettlementBillItemVO vo = new BizSettlementBillItemVO();
            BeanUtils.copyProperties(row, vo);
            vos.add(vo);
        }
        return vos;
    }

    @Override
    public BizSettlementBillDetailVO getDetailById(Long billId) {
        BizSettlementBill bill = this.getById(billId);
        if (bill == null) {
            throw new BusinessException("账单不存在");
        }
        BizSettlementBillDetailVO vo = new BizSettlementBillDetailVO();
        BeanUtils.copyProperties(bill, vo);
        vo.setUnpaidAmount(unpaidOf(bill));
        List<BizSettlementBillItem> items = bizSettlementBillItemMapper.selectByBill(billId);
        List<BizPaymentTxn> txns = bizPaymentTxnMapper.selectByBill(billId);
        vo.setItems(items);
        vo.setTxns(txns);
        return vo;
    }

    /**
     * 退费候选：账单下某一类（{@code refundType}）还能退的记账行，按出账顺序返回。
     *
     * <p>口径与 {@code PaymentServiceImpl.refund} 逐字一致，否则窗口说"能退"、收费处点执行才发现退不动：
     * 候选 = 本账单名下的正数行 - 已 4-已红冲的行 - 剩余净额 ≤ 0 的行，再按退费类型的项目类型圈范围。
     * 剩余净额/剩余数量都要减掉名下<b>还没退场</b>的红冲负行（部分退过的行只剩一半可退）。
     *
     * <p>{@code quantity} 是<b>剩余可退数量</b>而不是原数量：数量级部分退（5 盒退 2 盒）靠它兜底。
     */
    @Override
    public List<RefundableLineVO> refundableLines(Long billId, Integer refundType) {
        RefundTypeEnum type = RefundTypeEnum.fromCode(refundType);
        if (type == null) {
            throw new BusinessException("不支持的退费类型：" + refundType);
        }
        if (billId == null) {
            throw new BusinessException("缺少结算账单");
        }
        List<BizFeeRecord> rows = feeRecordService.listByBill(billId);
        if (CollectionUtils.isEmpty(rows)) {
            return new ArrayList<>();
        }
        // 负行的 bill_id 是 NULL（红冲发生在应收层、不挂账单），listByBill 看不到它们：
        // "部分退过的行还剩多少"必须按原行 ID 反查负行来算，否则 5 盒退 2 盒后仍显示可退 5 盒
        Map<Long, BigDecimal> reversedByOrig = new HashMap<>();
        Map<Long, BigDecimal> reversedQtyByOrig = new HashMap<>();
        for (BizFeeRecord neg : feeRecordService.listReversalsByOrigIds(
                rows.stream().map(BizFeeRecord::getId).collect(Collectors.toList()))) {
            reversedByOrig.merge(neg.getOrigFeeId(), NumUtil.orZero(neg.getAmount()), BigDecimal::add);
            reversedQtyByOrig.merge(neg.getOrigFeeId(), NumUtil.orZero(neg.getQuantity()), BigDecimal::add);
        }
        List<RefundableLineVO> result = new ArrayList<>();
        for (BizFeeRecord row : rows) {
            if (row.getOrigFeeId() != null
                    || NumUtil.orZero(row.getAmount()).signum() <= 0
                    || FeeStatusEnum.REVERSED.getCode().equals(row.getFeeStatus())
                    || !type.covers(row.getItemType())) {
                continue;
            }
            BigDecimal remaining = NumUtil.scale(NumUtil.orZero(row.getAmount()).add(NumUtil.orZero(reversedByOrig.get(row.getId()))), AMOUNT_SCALE);
            if (remaining.signum() <= 0) {
                continue;
            }
            RefundableLineVO line = new RefundableLineVO();
            line.setFeeRecordId(row.getId());
            line.setItemType(row.getItemType());
            PaymentItemTypeEnum itemType = PaymentItemTypeEnum.fromCode(row.getItemType());
            line.setItemTypeText(itemType == null ? String.valueOf(row.getItemType()) : itemType.getDesc());
            line.setItemCode(row.getItemCode());
            line.setItemName(row.getItemName());
            line.setSpecification(row.getSpecification());
            line.setUnit(row.getUnit());
            line.setPrice(row.getPrice());
            // 负行数量为负，原数量 + Σ负行数量 = 真实剩余可退数量（部分退过的行不能还按原数量让人填）
            line.setQuantity(NumUtil.scale(NumUtil.orZero(row.getQuantity()).add(NumUtil.orZero(reversedQtyByOrig.get(row.getId()))), QTY_SCALE));
            line.setAmount(remaining);
            line.setSourceType(row.getSourceType());
            line.setSourceNo(row.getSourceNo());
            result.add(line);
        }
        return result;
    }

    /**
     * 取本次结算的记账行：给了ID按ID取（并校验确实属于该就诊、确实是待结算），
     * 没给则取该就诊全部待结算行（收费台「全部结算」）。
     */
    private List<BizFeeRecord> pickRows(BillSettleUpsertDTO dto) {
        List<BizFeeRecord> rows;
        if (CollectionUtils.isEmpty(dto.getFeeIds())) {
            rows = feeRecordService.listPending(dto.getEncounterType(), dto.getEncounterId());
        } else {
            rows = new ArrayList<>();
            for (BizFeeRecord row : feeRecordService.listByIds(dto.getFeeIds())) {
                if (!dto.getEncounterType().equals(row.getEncounterType())
                        || !dto.getEncounterId().equals(row.getEncounterId())) {
                    throw new BusinessException("记账行 " + row.getFeeNo() + " 不属于本次就诊");
                }
                rows.add(row);
            }
        }
        if (rows.isEmpty()) {
            throw new BusinessException("该就诊下没有待结算的费用");
        }
        Long patientId = rows.get(0).getPatientId();
        for (BizFeeRecord row : rows) {
            if (!java.util.Objects.equals(patientId, row.getPatientId())) {
                // 一张账单只能有一个付款人，跨患者合并结算在现金清点上是拆不开的
                throw new BusinessException("选中的费用不属于同一患者，不能合并结算");
            }
        }
        return rows;
    }

    /**
     * 账单行快照 + 逐行 split 占位。
     *
     * <p>出账时 pool/account/self 全部置 0 占位：真实 splits 由收款时调医保平台
     * 2206/2207 返回后回写（见 InsuranceRealTimeSettleController）。
     * 院内不再按规则表估算统筹——那是假数，跟医保平台实际分解结果对不上。
     */
    private List<BizSettlementBillItem> buildItems(BizFeeRecord first, List<BizFeeRecord> rows,
                                                   BigDecimal discount, PatientInsurance insurance) {
        List<BizSettlementBillItem> items = new ArrayList<>();
        for (BizFeeRecord row : rows) {
            BizSettlementBillItem item = new BizSettlementBillItem();
            item.setFeeRecordId(row.getId());
            item.setPatientId(row.getPatientId());
            item.setEncounterType(row.getEncounterType());
            item.setEncounterId(row.getEncounterId());
            item.setDeptId(row.getDeptId());
            item.setDeptName(TextUtil.cut(row.getDeptName(), W_DEPT_NAME));
            item.setItemType(row.getItemType());
            item.setItemCode(TextUtil.cut(row.getItemCode(), W_ITEM_CODE));
            item.setItemName(TextUtil.cut(row.getItemName(), W_ITEM_NAME));
            item.setSpecification(TextUtil.cut(row.getSpecification(), W_SPEC));
            item.setUnit(TextUtil.cut(row.getUnit(), W_UNIT));
            item.setPrice(NumUtil.orZero(row.getPrice()));
            item.setQuantity(NumUtil.orZero(row.getQuantity()));
            item.setCatalogType(row.getCatalogType() == null ? FeeCatalogTypeEnum.SELF_PAY.getCode() : row.getCatalogType());
            BigDecimal amount = NumUtil.scale(NumUtil.orZero(row.getAmount()), AMOUNT_SCALE);
            item.setAmount(amount);
            item.setDiscountAmount(BigDecimal.ZERO);

            // 出账时 splits 全部占位 0：收款时调 2206/2207 拿真实值后回写。
            // 自费患者（未参保/停保/未带社保卡）一路都是 0，直接收全额，跟以前行为一致。
            item.setPoolAmount(BigDecimal.ZERO);
            item.setAccountAmount(BigDecimal.ZERO);
            item.setSelfAmount(amount);
            items.add(item);
        }
        allocateDiscount(items, discount);
        return items;
    }

    /**
     * 优惠按正数行的金额比例分摊，最后一行倒挤，保证 Σ行优惠 == 账单优惠。
     *
     * <p>只摊在正数行上：负行是冲减，给它摊优惠等于把退款又打折一次。
     */
    private void allocateDiscount(List<BizSettlementBillItem> items, BigDecimal discount) {
        if (discount == null || discount.signum() == 0) {
            return;
        }
        BigDecimal positiveTotal = BigDecimal.ZERO;
        for (BizSettlementBillItem item : items) {
            if (item.getAmount().signum() > 0) {
                positiveTotal = positiveTotal.add(item.getAmount());
            }
        }
        if (positiveTotal.signum() <= 0) {
            throw new BusinessException("优惠无法分摊：本次结算没有正向应收行");
        }
        BigDecimal left = discount;
        List<BizSettlementBillItem> positives = new ArrayList<>();
        for (BizSettlementBillItem item : items) {
            if (item.getAmount().signum() > 0) {
                positives.add(item);
            }
        }
        for (int i = 0; i < positives.size(); i++) {
            BizSettlementBillItem item = positives.get(i);
            BigDecimal share = i == positives.size() - 1
                    ? left
                    : NumUtil.scale(item.getAmount().multiply(discount).divide(positiveTotal, AMOUNT_SCALE, RoundingMode.HALF_UP), AMOUNT_SCALE);
            if (share.compareTo(left) > 0) {
                share = left;
            }
            if (share.compareTo(item.getSelfAmount()) > 0) {
                share = item.getSelfAmount();
            }
            item.setDiscountAmount(share);
            item.setSelfAmount(NumUtil.scale(item.getAmount().subtract(item.getPoolAmount()).subtract(share), AMOUNT_SCALE));
            left = NumUtil.scale(left.subtract(share), AMOUNT_SCALE);
        }
    }

    /**
     * 结算方式与医保口径：结算方式必须由调用方显式给出，不再按患者有无医保号静默推断。
     *
     * <p><b>参保只在付款这一刻查一次</b>：调医保平台查得到参保且状态正常 → 走统筹减免；
     * 查不到（未参保/停保/平台不通）→ 静默按自费原价出账，不拦单、不提示。
     *
     * <p>为什么不拦：参保状态在挂号那一刻根本无从得知（患者可能卡号填错、可能刚参保、
     * 医保专线可能正在抖）。在挂号侧拦，代价是患者挂了号却缴不了费；而医保是否成立
     * 本来就只有付款时才知道该问谁。真正需要卡住的是「平台说查无此人却仍按医保报」，
     * 那是数据问题，不是流程问题。
     */
    /** 就诊类型 → 国标医疗类别：1-门诊 11；2-住院 21 */
    private String treatyMedType(Integer encounterType) {
        // 收费域 encounter：1-门诊 2-住院（≠ 门诊的 visit_type 初诊/复诊）
        return encounterType != null && encounterType == 2
                ? InsuranceMedTypeEnum.INPATIENT.getCode()
                : InsuranceMedTypeEnum.OUTPATIENT.getCode();
    }

    private PatientInsurance resolveInsurance(Long patientId, Long encounterId, Integer settlementMode, Integer encounterType) {
        SettlementModeEnum mode = SettlementModeEnum.fromCode(settlementMode);
        if (mode == null) {
            throw new BusinessException("缺少结算方式");
        }
        if (mode != SettlementModeEnum.INSURANCE) {
            return new PatientInsurance(SettlementModeEnum.SELF_PAY, null, BigDecimal.ZERO, BigDecimal.ZERO,  null);
        }
        // 医保联网结算总开关：关闭时不支持医保结算，不查医保，直接按自费原价走
        if (!insuranceProperties.isEnabled()) {
            log.info("[结算] 医保联网结算未启用，本单按自费原价：patientId={}", patientId);
            return new PatientInsurance(SettlementModeEnum.SELF_PAY, null, BigDecimal.ZERO, BigDecimal.ZERO,  "医保联网结算未启用");
        }
        PatientBriefVO patient = patientId == null ? null : patientFacadeService.findPatient(patientId);
        boolean hasInsurance = patient != null && TextUtil.hasText(patient.getMedicalInsuranceNo());
        if (!hasInsurance) {
            // 主档没有医保号就没有可查的凭据，等同于查无参保：按原价，不拦单
            log.info("[结算] 患者无医保号，本单按自费原价：patientId={}", patientId);
            return new PatientInsurance(SettlementModeEnum.SELF_PAY, null, BigDecimal.ZERO, BigDecimal.ZERO,  "患者主档无医保号（补结算可按身份证再核）");
        }
        InsuranceChannelService.InsuredStatus insured = insuranceChannelService.checkInsured(
                patient.getMedicalInsuranceNo(), patient.getIdCard(), patient.getPatientName());
        if (!insured.isFound()) {
            // 未参保登记 / 身份不符 / 平台不可用：都是「这单按原价收」，不抛异常挡住收费
            log.info("[结算] 参保核验未通过（{}），本单按自费原价：insuranceNo={} patientId={}",
                    insured.getErrMsg(), patient.getMedicalInsuranceNo(), patientId);
            return new PatientInsurance(SettlementModeEnum.SELF_PAY, null, BigDecimal.ZERO, BigDecimal.ZERO,  "参保核验未通过：" + insured.getErrMsg());
        }
        if (!insured.isActive()) {
            log.info("[结算] 参保状态为停保（{}），本单按自费原价：patientId={}",
                    insured.getErrMsg(), patientId);
            return new PatientInsurance(SettlementModeEnum.SELF_PAY, null, BigDecimal.ZERO, BigDecimal.ZERO,  "参保状态停保：" + insured.getErrMsg());
        }
        // 2001 待遇检查：结算这一刻再判一次「这次能不能报」。住院期间停保、异地备案失效、
        // 慢特病认定过期都会在这里露出，比 1101 只看「人在不在保」更贴近真实医保口径。
        InsuranceChannelService.TreatyStatus treaty = insuranceChannelService.checkTreaty(
                patient.getMedicalInsuranceNo(), patient.getIdCard(), treatyMedType(encounterType), null);
        if (!treaty.isPlatformUnavailable() && !treaty.isEntitled()) {
            log.info("[结算] 待遇检查不享受（{}），本单按自费原价：patientId={} medType={}",
                    treaty.getReason(), patientId, treaty.getMedType());
            return new PatientInsurance(SettlementModeEnum.SELF_PAY, null, BigDecimal.ZERO, BigDecimal.ZERO,
                    "待遇检查不通过：" + treaty.getReason());
        }
        if (treaty.isPlatformUnavailable()) {
            // 待遇结论未知不能当成「能报」，按自费收但把原因带上，便于事后追平台故障
            log.warn("[结算] 待遇检查未完成（{}），本单按自费原价：patientId={}", treaty.getReason(), patientId);
            return new PatientInsurance(SettlementModeEnum.SELF_PAY, null, BigDecimal.ZERO, BigDecimal.ZERO,
                    "待遇检查未完成：" + treaty.getReason());
        }
        // 住院联网结算必须有 2401 就医登记号：入院时登记未成功的，结算前先补办登记；
        // 补不成则按自费出院、事后回参保地手工报销。没有号 2301 明细/2303/2304 都关联不上本次就诊。
        if (encounterType != null && encounterType == 2) {
            AdmissionBriefVO admission = encounterId == null ? null : inpatientFacadeService.findAdmission(encounterId);
            if (admission == null || !TextUtil.hasText(admission.getMdtrtId())) {
                log.info("[结算] 住院单无医保就医登记号，本单按自费原价：patientId={} admissionId={}", patientId, encounterId);
                return new PatientInsurance(SettlementModeEnum.SELF_PAY, null, BigDecimal.ZERO, BigDecimal.ZERO,
                        "未完成医保入院登记（无就医登记号），请先补登记或按自费结算");
            }
        }
        String insuranceType = patient.getMedicalInsuranceType();
        MedicalInsuranceTypeEnum typeEnum = MedicalInsuranceTypeEnum.fromCode(insuranceType);
        Integer settlementType = typeEnum == null ? null : typeEnum.getSettlementType();
        BigDecimal coverage = BigDecimal.ZERO;
        BigDecimal selfPay = BigDecimal.ZERO;
        if (settlementType != null && settlementType > 1) {
            coverage = NumUtil.orZero(insurancePolicyService.getCoverageRatio(settlementType, insuranceType));
            if (coverage.signum() > 0) {
                selfPay = NumUtil.orZero(insurancePolicyService.getSelfPayRatio(settlementType, insuranceType));
            }
        }
        return new PatientInsurance(SettlementModeEnum.INSURANCE, insuranceType, coverage, selfPay, null);
    }

    private BillTypeEnum resolveBillType(Integer billType) {
        BillTypeEnum type = BillTypeEnum.fromCode(billType);
        if (type == null) {
            throw new BusinessException("缺少账单类型");
        }
        return type;
    }

    private LambdaQueryWrapper<BizSettlementBill> buildWrapper(BillPageQueryDTO query) {
        String keyword = query.getKeyword();
        return new LambdaQueryWrapper<BizSettlementBill>()
                .eq(query.getEncounterType() != null, BizSettlementBill::getEncounterType, query.getEncounterType())
                .eq(query.getEncounterId() != null, BizSettlementBill::getEncounterId, query.getEncounterId())
                .eq(query.getPatientId() != null, BizSettlementBill::getPatientId, query.getPatientId())
                .in(Boolean.TRUE.equals(query.getUnpaidOnly()),
                        BizSettlementBill::getBillStatus,
                        BillStatusEnum.UNPAID.getCode(), BillStatusEnum.PARTIAL_PAID.getCode())
                .in(query.getBillStatusList() != null && !query.getBillStatusList().isEmpty(),
                        BizSettlementBill::getBillStatus, query.getBillStatusList())
                .eq(query.getBillStatus() != null && (query.getBillStatusList() == null || query.getBillStatusList().isEmpty()),
                        BizSettlementBill::getBillStatus, query.getBillStatus())
                .eq(query.getBillType() != null, BizSettlementBill::getBillType, query.getBillType())
                .eq(query.getSettlementMode() != null, BizSettlementBill::getSettlementMode, query.getSettlementMode())
                .eq(query.getBillById() != null, BizSettlementBill::getBillById, query.getBillById())
                .ge(query.getBeginDate() != null, BizSettlementBill::getBillDate, query.getBeginDate())
                .le(query.getEndDate() != null, BizSettlementBill::getBillDate, query.getEndDate())
                .and(TextUtil.hasText(keyword), w -> w.like(BizSettlementBill::getBillNo, keyword)
                        .or().like(BizSettlementBill::getPatientName, keyword)
                        .or().like(BizSettlementBill::getEncounterNo, keyword))
                .orderByDesc(BizSettlementBill::getBillTime)
                .orderByDesc(BizSettlementBill::getId);
    }

    private BizSettlementBillVO toVO(BizSettlementBill bill) {
        BizSettlementBillVO vo = new BizSettlementBillVO();
        BeanUtils.copyProperties(bill, vo);
        vo.setUnpaidAmount(unpaidOf(bill));
        return vo;
    }

    /**
     * 尚需缴纳（净额口径）：unpaid = 应缴 − (已收 − 已退)。
     *
     * <p>三种状态没有"欠钱"这个概念，公式算出来只会说谎（全退的账单会显示"尚欠 ¥30"）：
     * 3-已支付收齐了、5-已退费钱全回去了、4-已作废的账单连应收都随着记账行解锁消失了 → 一律 0。
     */
    private BigDecimal unpaidOf(BizSettlementBill bill) {
        if (BillStatusEnum.PAID.getCode().equals(bill.getBillStatus())
                || BillStatusEnum.REFUNDED.getCode().equals(bill.getBillStatus())
                || BillStatusEnum.VOIDED.getCode().equals(bill.getBillStatus())) {
            return NumUtil.scale(BigDecimal.ZERO, AMOUNT_SCALE);
        }
        BigDecimal net = NumUtil.orZero(bill.getPaidAmount()).subtract(NumUtil.orZero(bill.getRefundAmount()));
        return NumUtil.scale(NumUtil.orZero(bill.getPayableAmount()).subtract(net), AMOUNT_SCALE);
    }

    private BigDecimal sum(List<BizSettlementBillItem> items,
                           java.util.function.Function<BizSettlementBillItem, BigDecimal> getter) {
        BigDecimal total = BigDecimal.ZERO;
        for (BizSettlementBillItem item : items) {
            total = total.add(NumUtil.orZero(getter.apply(item)));
        }
        return NumUtil.scale(total, AMOUNT_SCALE);
    }

    /**
     * 出账草稿：记账行 + 账单行快照 + 各类合计（不落库）。
     */
    private record Draft(List<BizFeeRecord> rows, List<BizSettlementBillItem> items, PatientInsurance insurance,
                         BigDecimal total, BigDecimal discount, BigDecimal pool, BigDecimal account,
                         BigDecimal self, BigDecimal payable) {
    }

    /**
     * 医保口径快照：结算方式 + 险种 + 报销比例 + 乙类先行自付比例（百分比数值，70 表示 70%）
     */
    private record PatientInsurance(SettlementModeEnum mode, String type,
                                    BigDecimal coverageRatio, BigDecimal selfPayRatio,
                                    String downgradeReason) {

        boolean covered() {
            return mode == SettlementModeEnum.INSURANCE;
        }
    }
}
