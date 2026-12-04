package com.his.outpatient.service.impl;

import com.his.outpatient.dto.DayEndSettleDTO;
import com.his.outpatient.mapper.DayEndSettleMapper;
import com.his.outpatient.service.DayEndSettleService;
import com.his.outpatient.vo.DayEndSettleResultVO;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.common.entity.CurrentUser;
import com.his.common.utils.UserUtils;
import com.his.common.enums.BillStatusEnum;
import com.his.common.util.NumUtil;
import com.his.spi.service.ChargeFacadeService;
import com.his.spi.vo.BillBriefVO;
import com.his.spi.vo.CancelCommandVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 日终结转实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DayEndSettleServiceImpl implements DayEndSettleService {

    private static final String SYSTEM_OPERATOR = "system:dayEndSettle";

    private final DayEndSettleMapper dayEndSettleMapper;
    private final ChargeFacadeService chargeFacadeService;

    /**
     * 留痕文案；重复跑不会叠加（UPDATE 里判断过 remark 已含「日终结转」就原样保留）
     */
    private static String marker(LocalDate d) {
        return "【日终结转 " + d + " 自动收尾】";
    }

    private static String currentOperator() {
        CurrentUser user = UserUtils.getCurrentUser();
        if (user == null || user.getEmployeeId() == null) {
            return SYSTEM_OPERATOR;
        }
        return !TextUtil.hasText(user.getRealName())
                ? String.valueOf(user.getEmployeeId())
                : user.getRealName() + "(" + user.getEmployeeId() + ")";
    }

    private static DayEndSettleResultVO build(LocalDate from, LocalDate to, long noShow, long unvisited,
                                              long queueExpired, boolean dryRun, String message, boolean emptyRange) {
        DayEndSettleResultVO vo = new DayEndSettleResultVO();
        vo.setFromDate(from);
        vo.setToDate(to);
        vo.setDays(emptyRange || from == null || to == null ? 0 : (int) ChronoUnit.DAYS.between(from, to) + 1);
        vo.setNoShowCount(noShow);
        vo.setUnvisitedCount(unvisited);
        vo.setQueueExpiredCount(queueExpired);
        vo.setDryRun(dryRun);
        vo.setMessage(message);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DayEndSettleResultVO settle(DayEndSettleDTO settleDTO) {
        boolean dryRun = Boolean.TRUE.equals(settleDTO.getDryRun());
        if (settleDTO.getSettleDate() != null) {
            LocalDate target = settleDTO.getSettleDate();
            return doSettle(target, target, dryRun);
        }
        return settlePending(dryRun);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DayEndSettleResultVO settlePending(boolean dryRun) {
        LocalDate yesterday = LocalDate.now().minusDays(1);
        LocalDate earliest = dayEndSettleMapper.selectEarliestUnsettledDate();
        if (earliest == null) {
            return build(earliest, yesterday, 0, 0, 0, dryRun, "没有需要收尾的遗留记录", true);
        }
        // 安全阀：空库/脏数据（例如 1970 年的行）不能把一次请求拖成几万天的循环
        LocalDate limit = yesterday.minusDays(MAX_BACKFILL_DAYS - 1L);
        LocalDate from = earliest.isBefore(limit) ? limit : earliest;
        return doSettle(from, yesterday, dryRun);
    }

    private DayEndSettleResultVO doSettle(LocalDate from, LocalDate to, boolean dryRun) {
        LocalDate today = LocalDate.now();
        if (to.isAfter(today.minusDays(1))) {
            throw new BusinessException("日终结转只能结转已经过去的就诊日（不能结转今天，今天的门诊可能还在进行）");
        }
        if (from.isAfter(to)) {
            return build(from, to, 0, 0, 0, dryRun, "结转区间为空", true);
        }
        String operator = currentOperator();
        long noShow = 0;
        long unvisited = 0;
        long queueExpired = 0;
        long queueAligned = 0;
        long stuck = 0;
        int closedBills = 0;
        int days = (int) ChronoUnit.DAYS.between(from, to) + 1;
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            noShow += dayEndSettleMapper.countNoShow(d);
            unvisited += dayEndSettleMapper.countUnvisited(d);
            queueExpired += dayEndSettleMapper.countOpenQueue(d);
            queueAligned += dayEndSettleMapper.countQueueRegistMismatch(d);
            stuck += dayEndSettleMapper.countStuckConsulting(d);
            if (!dryRun) {
                dayEndSettleMapper.alignQueueToRegistTerminal(d, operator);
                dayEndSettleMapper.markNoShow(d, marker(d), operator);
                dayEndSettleMapper.markUnvisited(d, marker(d), operator);
                dayEndSettleMapper.expireQueue(d, operator);
                closedBills += closeUnpaidBills(d, operator);
            }
        }
        if (!dryRun && (noShow > 0 || unvisited > 0 || queueExpired > 0 || queueAligned > 0)) {
            log.info("[日终结转] {} ~ {}：爽约 {} 未就诊 {}（其中已接诊未结诊 {}）队列失效 {} 队列对齐 {} 作废待支付账单 {}（操作人 {}）",
                    from, to, noShow, unvisited, stuck, queueExpired, queueAligned, closedBills, operator);
        }
        String msg = dryRun
                ? String.format("试算：爽约 %d、未就诊 %d（含已接诊未结诊 %d）、队列失效 %d、队列对齐 %d（未落库）",
                noShow, unvisited, stuck, queueExpired, queueAligned)
                : String.format("结转完成：爽约 %d、未就诊 %d（含已接诊未结诊 %d）、队列失效 %d、队列对齐 %d",
                noShow, unvisited, stuck, queueExpired, queueAligned);
        DayEndSettleResultVO vo = build(from, to, noShow, unvisited, queueExpired, dryRun, msg, false);
        vo.setQueueAlignedCount(queueAligned);
        vo.setStuckConsultingCount(stuck);
        return vo;
    }

    /**
     * 收尾挂号的待支付账单联动作废：爽约/未就诊 = 诊疗未发生，一分未收的待支付账单不再挂应收。
     *
     * <p>口径：只作废「1-待支付 且净已收为 0」的账单；部分支付/已支付/挂账已有实收，
     * 留给收费处退费申请，结转不自动退钱。走退号联动同一 SPI 端口，加入结转事务。
     *
     * @return 本次作废的账单张数
     */
    private int closeUnpaidBills(LocalDate visitDate, String operator) {
        List<Long> billIdList = dayEndSettleMapper.listClosedRegistBillIds(visitDate);
        if (billIdList == null || billIdList.isEmpty()) {
            return 0;
        }
        Set<Long> billIds = new LinkedHashSet<>(billIdList);
        Map<Long, BillBriefVO> billMap = chargeFacadeService.mapBillsByIds(billIds);
        int closed = 0;
        for (Long billId : billIds) {
            BillBriefVO bill = billMap.get(billId);
            if (bill == null) {
                continue;
            }
            boolean unpaid = BillStatusEnum.UNPAID.getCode().equals(bill.getBillStatus())
                    && NumUtil.orZero(bill.getPaidAmount()).signum() <= 0;
            if (!unpaid) {
                continue;
            }
            CancelCommandVO command = new CancelCommandVO();
            command.setBillId(billId);
            command.setReason("日终结转爽约/未就诊收尾：待支付账单作废");
            command.setOperator(operator);
            if (chargeFacadeService.cancelRegistCharge(command)) {
                closed++;
            }
        }
        return closed;
    }
}
