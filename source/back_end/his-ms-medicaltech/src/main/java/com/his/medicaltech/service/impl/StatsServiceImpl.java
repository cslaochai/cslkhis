package com.his.medicaltech.service.impl;

import com.his.common.exception.BusinessException;
import com.his.common.util.DateFormats;
import com.his.common.util.NumUtil;
import com.his.common.util.TextUtil;
import com.his.medicaltech.mapper.StatsMapper;
import com.his.medicaltech.service.StatsService;
import com.his.medicaltech.vo.StatsOverviewVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * 报表统计服务：全部聚合下推 SQL，服务层只做窗口兜底与比率现算。
 */
@Service
@RequiredArgsConstructor
public class StatsServiceImpl implements StatsService {

    private static final int DEFAULT_WINDOW_DAYS = 30;
    private static final int MAX_WINDOW_DAYS = 366;
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final StatsMapper statsMapper;

    /**
     * 分子/分母 → 百分比（1位小数），分母为 0 出 0
     */
    private static BigDecimal rate(Number numerator, Number denominator) {
        BigDecimal d = new BigDecimal(String.valueOf(denominator));
        if (d.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        return new BigDecimal(String.valueOf(numerator))
                .multiply(HUNDRED).divide(d, 1, RoundingMode.HALF_UP);
    }

    private static LocalDate parseDate(String text) {
        if (!TextUtil.hasText(text)) {
            return null;
        }
        try {
            return LocalDate.parse(text.trim(), DateFormats.DATE);
        } catch (Exception ex) {
            throw new BusinessException("日期格式应为 yyyy-MM-dd: " + text);
        }
    }

    private static long z(Long v) {
        return v == null ? 0L : v;
    }

    @Override
    public StatsOverviewVO overview(String startDate, String endDate, Long deptId) {
        LocalDate end = parseDate(endDate);
        if (end == null) {
            end = LocalDate.now();
        }
        LocalDate start = parseDate(startDate);
        if (start == null) {
            start = end.minusDays(DEFAULT_WINDOW_DAYS - 1L);
        }
        if (start.isAfter(end)) {
            throw new BusinessException("开始日期不能晚于结束日期");
        }
        if (start.isBefore(end.minusDays(MAX_WINDOW_DAYS - 1L))) {
            throw new BusinessException("统计窗口最长支持 " + MAX_WINDOW_DAYS + " 天");
        }
        String s = start.format(DateFormats.DATE);
        String e = end.format(DateFormats.DATE);

        StatsOverviewVO vo = new StatsOverviewVO();
        vo.setStartDate(s);
        vo.setEndDate(e);

        fillOutpatient(vo, s, e, deptId);
        fillInpatient(vo, s, e, deptId);
        fillRevenue(vo, s, e, deptId);
        fillPharmacy(vo, s, e, deptId);
        return vo;
    }

    private void fillOutpatient(StatsOverviewVO vo, String s, String e, Long deptId) {
        vo.setOpVisitTotal(z(statsMapper.countVisit(s, e, deptId)));
        vo.setOpRegistTotal(z(statsMapper.countRegistTotal(s, e, deptId)));
        vo.setOpRefundCount(z(statsMapper.countCancel(s, e, deptId)));
        vo.setOpFirstVisitCount(z(statsMapper.countFirstVisit(s, e, deptId)));
        vo.setOpRevisitCount(z(statsMapper.countRevisit(s, e, deptId)));
        vo.setOpInsuranceCount(z(statsMapper.countInsurance(s, e, deptId)));
        vo.setOpTrend(statsMapper.opTrend(s, e, deptId));
        // 单科室口径下科室间排名榜无意义，前端不渲染，后端不再跑聚合
        if (deptId == null) {
            vo.setOpDeptTop(statsMapper.opDeptTop(s, e, deptId));
        }
        vo.setOpTypeDist(statsMapper.opTypeDist(s, e, deptId));
        vo.setOpSourceDist(statsMapper.opSourceDist(s, e, deptId));
        vo.setOpAgeDist(statsMapper.opAgeDist(s, e, deptId));
    }

    private void fillInpatient(StatsOverviewVO vo, String s, String e, Long deptId) {
        vo.setIpAdmitCount(z(statsMapper.countAdmit(s, e, deptId)));
        long discharges = z(statsMapper.countDischarge(s, e, deptId));
        vo.setIpDischargeCount(discharges);
        BigDecimal bedDays = NumUtil.orZero(statsMapper.sumBedDays(s, e, deptId));
        vo.setIpBedDays(bedDays.setScale(0, RoundingMode.HALF_UP).longValue());
        vo.setIpAvgLosDays(discharges > 0
                ? bedDays.divide(BigDecimal.valueOf(discharges), 1, RoundingMode.HALF_UP)
                : BigDecimal.ZERO);
        vo.setIpInCur(z(statsMapper.countInHospitalAt(s, e, deptId)));

        StatsOverviewVO.BedStat bed = statsMapper.bedStat();
        if (bed != null) {
            long occupied = bed.getOccupied() == null ? 0L : bed.getOccupied();
            long total = bed.getTotal() == null ? 0L : bed.getTotal();
            vo.setBedOccupied(occupied);
            vo.setBedTotal(total);
            vo.setBedUseRate(rate(occupied, total));
        }

        vo.setIpTrend(statsMapper.ipTrend(s, e, deptId));
        // 单科室口径下科室间排名榜无意义，前端不渲染，后端不再跑聚合
        if (deptId == null) {
            vo.setIpDeptDist(statsMapper.ipDischargeDeptTop(s, e, deptId));
        }
        vo.setIpSettle(statsMapper.ipSettle(s, e));
        vo.setIpInsuranceDist(statsMapper.ipInsuranceDist(s, e));
    }

    private void fillRevenue(StatsOverviewVO vo, String s, String e, Long deptId) {
        BigDecimal total = NumUtil.orZero(statsMapper.sumRevenue(s, e, deptId));
        BigDecimal drug = NumUtil.orZero(statsMapper.sumDrugRevenue(s, e, deptId));
        vo.setRevTotal(total);
        vo.setRevDrug(drug);
        vo.setDrugRatio(rate(drug, total));
        vo.setRevMaterial(NumUtil.orZero(statsMapper.sumMaterialRevenue(s, e, deptId)));
        vo.setRevOutpatient(NumUtil.orZero(statsMapper.sumOutpatientRevenue(s, e, deptId)));
        vo.setRevInpatient(NumUtil.orZero(statsMapper.sumInpatientRevenue(s, e, deptId)));
        vo.setRevTrend(statsMapper.revTrend(s, e, deptId));
        vo.setRevTypeDist(statsMapper.revTypeDist(s, e, deptId));
        // 单科室口径下科室间排名榜无意义，前端不渲染，后端不再跑聚合
        if (deptId == null) {
            vo.setRevDeptTop(statsMapper.revDeptTop(s, e, deptId));
        }
        // 支付流水不挂科室列，维持全院口径
        vo.setRevPayDist(statsMapper.revPayDist(s, e));
        vo.setRevRefundAmount(NumUtil.orZero(statsMapper.sumRefundAmount(s, e)));
        vo.setRevRefundCount(z(statsMapper.countRefundBill(s, e)));
    }

    private void fillPharmacy(StatsOverviewVO vo, String s, String e, Long deptId) {
        vo.setPhPrescCount(z(statsMapper.countPresc(s, e, deptId)));
        vo.setPhPrescOutpatient(z(statsMapper.countPrescBySource(s, e, 1, deptId)));
        vo.setPhPrescEmergency(z(statsMapper.countPrescBySource(s, e, 2, deptId)));
        vo.setPhPrescInpatient(z(statsMapper.countPrescBySource(s, e, 3, deptId)));
        vo.setPhPrescTypeDist(statsMapper.phPrescTypeDist(s, e, deptId));
        vo.setPhAuditReturnCount(z(statsMapper.sumPrescReturnCount(s, e, deptId)));
        vo.setPhDrugTop(statsMapper.phDrugTop(s, e, deptId));
        // 发药记录不挂科室列，维持全院口径
        vo.setPhDispTrend(statsMapper.phDispTrend(s, e));
        StatsOverviewVO.ReturnStat ret = statsMapper.phReturnStat(s, e);
        if (ret != null) {
            vo.setPhReturnCount(ret.getCnt() == null ? 0L : ret.getCnt());
            vo.setPhReturnAmount(NumUtil.orZero(ret.getAmt()));
        }
    }
}
