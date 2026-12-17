package com.his.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.his.common.enums.EquipmentCategoryEnum;
import com.his.common.enums.EquipmentStatusEnum;
import com.his.common.enums.MaintainOrderStatusEnum;
import com.his.common.enums.MaintainPlanStatusEnum;
import com.his.common.enums.MaintainResponsibleEnum;
import com.his.common.enums.MaintainTypeEnum;
import com.his.common.enums.TreatmentRecordStatusEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.common.utils.UserUtils;
import com.his.platform.dto.MaintainIdsDTO;
import com.his.platform.dto.MaintainOrderAssignDTO;
import com.his.platform.dto.MaintainOrderFinishDTO;
import com.his.platform.dto.MaintainOrderPageQueryDTO;
import com.his.platform.dto.MaintainPlanGenerateDTO;
import com.his.platform.dto.MaintainPlanPageQueryDTO;
import com.his.platform.entity.BizEquipmentMaintain;
import com.his.platform.entity.BizEquipmentMaintainOrder;
import com.his.platform.entity.BizEquipmentMaintainPlan;
import com.his.platform.entity.SysEquipment;
import com.his.platform.mapper.BizEquipmentMaintainMapper;
import com.his.platform.mapper.BizEquipmentMaintainOrderMapper;
import com.his.platform.mapper.BizEquipmentMaintainPlanMapper;
import com.his.platform.mapper.SysEquipmentMapper;
import com.his.platform.service.EquipmentMaintainPlanService;
import com.his.platform.vo.MaintainOrderVO;
import com.his.platform.vo.MaintainPlanGenerateVO;
import com.his.platform.vo.MaintainPlanVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 设备维保计划与派工单实现。
 *
 * <p>排期口径（对齐三甲设备科 PM）：周期按设备类别定，生命支持/监护急救类 180 天、
 * 影像/手术/检验类 365 天；计划日期 = 最近维保日期 + 周期，落在目标年度内的逐次排一条，
 * 同一设备同月只排一条（月级颗粒度，同月多次合并）。
 *
 * <p>责任方按保修到期日判：保修覆盖计划日期 → 原厂保修；已脱保且有供应商 → 第三方维保；其余自修。
 * 这条判断原来没法做，因为档案里没有保修到期日。
 */
@Service
@RequiredArgsConstructor
public class EquipmentMaintainPlanServiceImpl implements EquipmentMaintainPlanService {

    private static final DateTimeFormatter ORDER_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final SysEquipmentMapper sysEquipmentMapper;
    private final BizEquipmentMaintainPlanMapper planMapper;
    private final BizEquipmentMaintainOrderMapper orderMapper;
    private final BizEquipmentMaintainMapper maintainMapper;

    @Override
    public IPage<MaintainPlanVO> planListPage(MaintainPlanPageQueryDTO q) {
        LocalDate today = LocalDate.now();
        LambdaQueryWrapper<BizEquipmentMaintainPlan> w = new LambdaQueryWrapper<BizEquipmentMaintainPlan>()
                .eq(q.getPlanYear() != null, BizEquipmentMaintainPlan::getPlanYear, q.getPlanYear())
                .eq(q.getPlanMonth() != null, BizEquipmentMaintainPlan::getPlanMonth, q.getPlanMonth())
                .eq(q.getDeptId() != null, BizEquipmentMaintainPlan::getDeptId, q.getDeptId())
                .eq(q.getStatus() != null, BizEquipmentMaintainPlan::getStatus, q.getStatus())
                .lt(Boolean.TRUE.equals(q.getOverdueOnly()), BizEquipmentMaintainPlan::getPlanDate, today)
                .in(Boolean.TRUE.equals(q.getOverdueOnly()), BizEquipmentMaintainPlan::getStatus,
                        MaintainPlanStatusEnum.PENDING.getCode(), MaintainPlanStatusEnum.ASSIGNED.getCode())
                .and(TextUtil.hasText(q.getKeyword()), i -> i
                        .like(BizEquipmentMaintainPlan::getEquipmentName, q.getKeyword())
                        .or().like(BizEquipmentMaintainPlan::getEquipmentCode, q.getKeyword())
                        .or().like(BizEquipmentMaintainPlan::getDeptName, q.getKeyword()))
                .orderByAsc(BizEquipmentMaintainPlan::getPlanDate)
                .orderByAsc(BizEquipmentMaintainPlan::getEquipmentCode);
        return planMapper.selectPage(new Page<>(q.getPageNum(), q.getPageSize()), w)
                .convert(p -> toPlanVo(p, today));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MaintainPlanGenerateVO generate(MaintainPlanGenerateDTO dto) {
        int year = dto.getPlanYear();
        LocalDate first = LocalDate.of(year, 1, 1);
        LocalDate last = LocalDate.of(year, 12, 31);

        List<SysEquipment> equipments = sysEquipmentMapper.selectList(new LambdaQueryWrapper<SysEquipment>()
                .eq(SysEquipment::getStatus, EquipmentStatusEnum.IN_SERVICE.getCode())
                .eq(dto.getDeptId() != null, SysEquipment::getDeptId, dto.getDeptId()));

        MaintainPlanGenerateVO vo = new MaintainPlanGenerateVO();
        vo.setPlanYear(year);
        vo.setEquipmentCount(equipments.size());
        vo.setGenerated(0);
        vo.setSkipped(0);
        vo.setPurged(0);

        if (Boolean.TRUE.equals(dto.getRebuild())) {
            // 只清「待执行」：已派工/已完成是在办的事，重建不许抹掉
            vo.setPurged(planMapper.purgePendingByYear(year));
        }

        String operator = UserUtils.getCurrentUser().getRealName();
        LocalDate today = LocalDate.now();
        // 计划只往前排：排到过去的日期等于生成当天就逾期，真医院 PM 不会这么出计划。
        // 往年补排（year < 今年）仍按该年度 1 月 1 日起，用来复算历史缺口。
        LocalDate floor = first.isAfter(today) ? first : (last.isBefore(today) ? first : today);
        for (SysEquipment e : equipments) {
            int cycle = cycleOf(e);
            // 没有维保记录的设备从购置日起算（新机保修期内由原厂首保）；两者都没有就按设备序号
            // 摊到全年——月度均衡是设备科人力的硬约束，一次堆在年初排不完
            LocalDate base;
            if (e.getLastMaintainDate() != null) {
                base = e.getLastMaintainDate().plusDays(cycle);
            } else if (e.getPurchaseDate() != null) {
                // 同批到货购置日相同，首保会全撞一天：按设备序号后错 0~30 天摊开
                base = e.getPurchaseDate().plusDays(cycle).plusDays(Math.floorMod(safeId(e), 31L));
            } else {
                base = first.plusDays(Math.floorMod(safeId(e), 11L) * 30L);
            }
            LocalDate cursor = base;
            // 上一轮维保太早 / 购置日很早：按周期一路滚到本年度的排期下限
            int guard = 0;
            while (cursor.isBefore(floor) && guard++ < 400) {
                cursor = cursor.plusDays(cycle);
            }
            if (cursor.isAfter(last)) {
                // 本年度排不进来（下次维保落在明年），这一年不排
                vo.setSkipped(vo.getSkipped() + 1);
                continue;
            }
            int perYear = 0;
            while (!cursor.isAfter(last) && perYear < 12) {
                int month = cursor.getMonthValue();
                long exists = planMapper.selectCount(new LambdaQueryWrapper<BizEquipmentMaintainPlan>()
                        .eq(BizEquipmentMaintainPlan::getEquipmentId, e.getId())
                        .eq(BizEquipmentMaintainPlan::getPlanYear, year)
                        .eq(BizEquipmentMaintainPlan::getPlanMonth, month)
                        .eq(BizEquipmentMaintainPlan::getMaintainType, MaintainTypeEnum.MAINTENANCE.getCode()));
                if (exists > 0) {
                    vo.setSkipped(vo.getSkipped() + 1);
                } else {
                    BizEquipmentMaintainPlan p = new BizEquipmentMaintainPlan();
                    p.setPlanYear(year);
                    p.setPlanMonth(month);
                    p.setEquipmentId(e.getId());
                    p.setEquipmentCode(e.getEquipmentCode());
                    p.setEquipmentName(e.getEquipmentName());
                    p.setDeptId(e.getDeptId());
                    p.setDeptName(e.getDeptName());
                    p.setMaintainType(MaintainTypeEnum.MAINTENANCE.getCode());
                    p.setCycleDays(cycle);
                    p.setPlanDate(cursor);
                    p.setResponsible(responsibleOf(e, cursor));
                    p.setBudget(budgetOf(e));
                    p.setStatus(MaintainPlanStatusEnum.PENDING.getCode());
                    p.setCreateBy(operator);
                    planMapper.insert(p);
                    vo.setGenerated(vo.getGenerated() + 1);
                    perYear++;
                }
                cursor = cursor.plusDays(cycle);
            }
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelPlans(MaintainIdsDTO dto) {
        for (Long id : dto.getIds()) {
            BizEquipmentMaintainPlan p = planMapper.selectById(id);
            if (p == null) {
                continue;
            }
            if (!isPlan(p.getStatus(), MaintainPlanStatusEnum.PENDING)) {
                throw new BusinessException("只有待执行的计划可以取消");
            }
            p.setStatus(MaintainPlanStatusEnum.CANCELED.getCode());
            p.setRemark(TextUtil.trim(dto.getRemark()));
            p.setUpdateBy(UserUtils.getCurrentUser().getRealName());
            planMapper.updateById(p);
        }
    }

    @Override
    public IPage<MaintainOrderVO> orderListPage(MaintainOrderPageQueryDTO q) {
        LocalDate today = LocalDate.now();
        LambdaQueryWrapper<BizEquipmentMaintainOrder> w = new LambdaQueryWrapper<BizEquipmentMaintainOrder>()
                .eq(q.getStatus() != null, BizEquipmentMaintainOrder::getStatus, q.getStatus())
                .eq(q.getResponsible() != null, BizEquipmentMaintainOrder::getResponsible, q.getResponsible())
                .eq(q.getDeptId() != null, BizEquipmentMaintainOrder::getDeptId, q.getDeptId())
                .and(q.getPlanYear() != null, i -> i
                        .ge(BizEquipmentMaintainOrder::getPlanDate, LocalDate.of(q.getPlanYear(), 1, 1))
                        .le(BizEquipmentMaintainOrder::getPlanDate, LocalDate.of(q.getPlanYear(), 12, 31)))
                .and(TextUtil.hasText(q.getKeyword()), i -> i
                        .like(BizEquipmentMaintainOrder::getEquipmentName, q.getKeyword())
                        .or().like(BizEquipmentMaintainOrder::getEquipmentCode, q.getKeyword())
                        .or().like(BizEquipmentMaintainOrder::getOrderNo, q.getKeyword()))
                .orderByAsc(BizEquipmentMaintainOrder::getStatus)
                .orderByAsc(BizEquipmentMaintainOrder::getPlanDate)
                .orderByDesc(BizEquipmentMaintainOrder::getId);
        return orderMapper.selectPage(new Page<>(q.getPageNum(), q.getPageSize()), w)
                .convert(o -> toOrderVo(o, today));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int assign(MaintainOrderAssignDTO dto) {
        String operator = UserUtils.getCurrentUser().getRealName();
        String handler = TextUtil.hasText(dto.getHandlerName()) ? dto.getHandlerName().trim() : operator;
        LocalDate today = LocalDate.now();
        // 当天流水从已有单号续号：从 001 重数会撞 uk_pm_order_no，第二次派工就失败
        String prefix = "WB" + today.format(ORDER_DATE);
        long seq = orderMapper.selectCount(new LambdaQueryWrapper<BizEquipmentMaintainOrder>()
                .likeRight(BizEquipmentMaintainOrder::getOrderNo, prefix));
        int created = 0;
        for (Long planId : dto.getPlanIds()) {
            BizEquipmentMaintainPlan p = planMapper.selectById(planId);
            if (p == null) {
                continue;
            }
            if (!isPlan(p.getStatus(), MaintainPlanStatusEnum.PENDING)) {
                throw new BusinessException("计划「" + p.getEquipmentName() + "」不是待执行状态，不能派工");
            }
            BizEquipmentMaintainOrder o = new BizEquipmentMaintainOrder();
            o.setOrderNo(prefix + String.format("%03d", ++seq));
            o.setPlanId(p.getId());
            o.setEquipmentId(p.getEquipmentId());
            o.setEquipmentCode(p.getEquipmentCode());
            o.setEquipmentName(p.getEquipmentName());
            o.setDeptId(p.getDeptId());
            o.setDeptName(p.getDeptName());
            o.setMaintainType(p.getMaintainType());
            o.setResponsible(dto.getResponsible() != null ? dto.getResponsible() : p.getResponsible());
            o.setAssignerName(operator);
            o.setHandlerName(handler);
            o.setPlanDate(p.getPlanDate());
            o.setStatus(MaintainOrderStatusEnum.ASSIGNED.getCode());
            o.setOverdueDays((int) Math.max(0, today.toEpochDay() - p.getPlanDate().toEpochDay()));
            o.setCreateBy(operator);
            orderMapper.insert(o);

            p.setStatus(MaintainPlanStatusEnum.ASSIGNED.getCode());
            p.setOrderId(o.getId());
            p.setUpdateBy(operator);
            planMapper.updateById(p);
            created++;
        }
        return created;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MaintainOrderVO finish(MaintainOrderFinishDTO dto) {
        BizEquipmentMaintainOrder o = orderMapper.selectById(dto.getOrderId());
        if (o == null) {
            throw new BusinessException("派工单不存在");
        }
        if (isOrder(o.getStatus(), MaintainOrderStatusEnum.FINISHED)
                || isOrder(o.getStatus(), MaintainOrderStatusEnum.VOIDED)) {
            throw new BusinessException("该工单已完工或已作废，不能重复登记");
        }
        SysEquipment e = sysEquipmentMapper.selectById(o.getEquipmentId());
        if (e == null) {
            throw new BusinessException("设备档案不存在，工单不能完工");
        }
        String operator = UserUtils.getCurrentUser().getRealName();
        LocalDate finishDate = dto.getFinishDate() == null ? LocalDate.now() : dto.getFinishDate();
        int cycle = cycleOf(e);
        LocalDate nextDate = finishDate.plusDays(cycle);
        int result = dto.getMaintainResult() == null
                ? TreatmentRecordStatusEnum.NORMAL.getCode() : dto.getMaintainResult();
        String handler = TextUtil.hasText(dto.getHandlerName()) ? dto.getHandlerName().trim() : o.getHandlerName();

        BizEquipmentMaintain m = new BizEquipmentMaintain();
        m.setEquipmentId(e.getId());
        m.setEquipmentCode(e.getEquipmentCode());
        m.setEquipmentName(e.getEquipmentName());
        m.setMaintainType(o.getMaintainType());
        m.setMaintainDate(finishDate);
        m.setNextMaintainDate(nextDate);
        m.setCost(dto.getCost());
        m.setHandleResult(TextUtil.trim(dto.getHandleResult()));
        m.setMaintainResult(result);
        m.setHandlerName(handler);
        m.setCreateBy(operator);
        maintainMapper.insert(m);

        e.setLastMaintainDate(finishDate);
        e.setUpdateBy(operator);
        sysEquipmentMapper.updateById(e);

        o.setStatus(MaintainOrderStatusEnum.FINISHED.getCode());
        o.setFinishDate(finishDate);
        o.setMaintainId(m.getId());
        o.setCost(dto.getCost());
        o.setMaintainResult(result);
        o.setHandlerName(handler);
        o.setUpdateBy(operator);
        orderMapper.updateById(o);

        if (o.getPlanId() != null) {
            BizEquipmentMaintainPlan p = planMapper.selectById(o.getPlanId());
            if (p != null) {
                p.setStatus(MaintainPlanStatusEnum.FINISHED.getCode());
                p.setUpdateBy(operator);
                planMapper.updateById(p);
            }
        }
        return toOrderVo(o, LocalDate.now());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void voidOrders(MaintainIdsDTO dto) {
        String operator = UserUtils.getCurrentUser().getRealName();
        for (Long id : dto.getIds()) {
            BizEquipmentMaintainOrder o = orderMapper.selectById(id);
            if (o == null) {
                continue;
            }
            if (!isOrder(o.getStatus(), MaintainOrderStatusEnum.ASSIGNED)) {
                throw new BusinessException("只有已派工未完工的工单可以作废");
            }
            o.setStatus(MaintainOrderStatusEnum.VOIDED.getCode());
            o.setUpdateBy(operator);
            orderMapper.updateById(o);
            if (o.getPlanId() != null) {
                BizEquipmentMaintainPlan p = planMapper.selectById(o.getPlanId());
                if (p != null) {
                    p.setStatus(MaintainPlanStatusEnum.PENDING.getCode());
                    p.setOrderId(null);
                    p.setUpdateBy(operator);
                    planMapper.updateById(p);
                }
            }
        }
    }

    // ---------------- 内部口径 ----------------

    /** 维保周期：档案有值用档案；没值按设备类别（生命支持/监护急救 180 天，其余 365 天） */
    private int cycleOf(SysEquipment e) {
        if (e.getMaintainCycleDays() != null && e.getMaintainCycleDays() > 0) {
            return e.getMaintainCycleDays();
        }
        Integer category = e.getCategory();
        if (EquipmentCategoryEnum.LIFE_SUPPORT.getCode() == (category == null ? -1 : category)
                || EquipmentCategoryEnum.MONITOR_EMERGENCY.getCode() == (category == null ? -1 : category)) {
            return 180;
        }
        return 365;
    }

    /** 主键为空的兜底（排期扰动用），避免 Integer/Long 混算时 NPE */
    private long safeId(SysEquipment e) {
        return e.getId() == null ? 0L : e.getId();
    }

    /** 责任方：保修覆盖计划日期→原厂；已脱保且有供应商→第三方；其余自修 */
    private int responsibleOf(SysEquipment e, LocalDate planDate) {        if (e.getWarrantyEnd() != null && !e.getWarrantyEnd().isBefore(planDate)) {
            return MaintainResponsibleEnum.ORIGINAL.getCode();
        }
        if (e.getSupplierId() != null) {
            return MaintainResponsibleEnum.THIRD_PARTY.getCode();
        }
        return MaintainResponsibleEnum.SELF.getCode();
    }

    /** 预算：有购置价按 1.2%，否则按类别基线（外委校准的影像/检验类不按 0 记） */
    private BigDecimal budgetOf(SysEquipment e) {
        if (e.getPurchasePrice() != null && e.getPurchasePrice().signum() > 0) {
            return e.getPurchasePrice().multiply(new BigDecimal("0.012")).setScale(2, RoundingMode.HALF_UP);
        }
        int base;
        Integer c = e.getCategory();
        int code = c == null ? 7 : c;
        if (code == EquipmentCategoryEnum.LARGE_IMAGING.getCode()) {
            base = 2500;
        } else if (code == EquipmentCategoryEnum.LAB_ANALYSIS.getCode()) {
            base = 1200;
        } else if (code == EquipmentCategoryEnum.OPERATING_ROOM.getCode()) {
            base = 1000;
        } else if (code == EquipmentCategoryEnum.LIFE_SUPPORT.getCode()) {
            base = 800;
        } else if (code == EquipmentCategoryEnum.CSSD.getCode()) {
            base = 300;
        } else if (code == EquipmentCategoryEnum.MONITOR_EMERGENCY.getCode()) {
            base = 260;
        } else if (code == EquipmentCategoryEnum.REHAB.getCode()) {
            base = 200;
        } else {
            base = 120;
        }
        return BigDecimal.valueOf(base);
    }

    private MaintainPlanVO toPlanVo(BizEquipmentMaintainPlan p, LocalDate today) {
        MaintainPlanVO v = new MaintainPlanVO();
        v.setId(p.getId());
        v.setPlanYear(p.getPlanYear());
        v.setPlanMonth(p.getPlanMonth());
        v.setEquipmentId(p.getEquipmentId());
        v.setEquipmentCode(p.getEquipmentCode());
        v.setEquipmentName(p.getEquipmentName());
        v.setDeptId(p.getDeptId());
        v.setDeptName(p.getDeptName());
        v.setMaintainType(p.getMaintainType());
        v.setMaintainTypeText(MaintainTypeEnum.getLabel(p.getMaintainType()));
        v.setCycleDays(p.getCycleDays());
        v.setPlanDate(p.getPlanDate());
        v.setResponsible(p.getResponsible());
        v.setResponsibleText(MaintainResponsibleEnum.getLabel(p.getResponsible()));
        v.setBudget(p.getBudget());
        v.setStatus(p.getStatus());
        v.setStatusText(MaintainPlanStatusEnum.getLabel(p.getStatus()));
        v.setOrderId(p.getOrderId());
        v.setRemark(p.getRemark());
        boolean open = isPlan(p.getStatus(), MaintainPlanStatusEnum.PENDING)
                || isPlan(p.getStatus(), MaintainPlanStatusEnum.ASSIGNED);
        v.setOverdueDays(open && p.getPlanDate() != null && p.getPlanDate().isBefore(today)
                ? (int) (today.toEpochDay() - p.getPlanDate().toEpochDay()) : 0);
        return v;
    }

    private MaintainOrderVO toOrderVo(BizEquipmentMaintainOrder o, LocalDate today) {
        MaintainOrderVO v = new MaintainOrderVO();
        v.setId(o.getId());
        v.setOrderNo(o.getOrderNo());
        v.setPlanId(o.getPlanId());
        v.setEquipmentId(o.getEquipmentId());
        v.setEquipmentCode(o.getEquipmentCode());
        v.setEquipmentName(o.getEquipmentName());
        v.setDeptId(o.getDeptId());
        v.setDeptName(o.getDeptName());
        v.setMaintainType(o.getMaintainType());
        v.setMaintainTypeText(MaintainTypeEnum.getLabel(o.getMaintainType()));
        v.setResponsible(o.getResponsible());
        v.setResponsibleText(MaintainResponsibleEnum.getLabel(o.getResponsible()));
        v.setAssignerName(o.getAssignerName());
        v.setHandlerName(o.getHandlerName());
        v.setPlanDate(o.getPlanDate());
        v.setFinishDate(o.getFinishDate());
        v.setStatus(o.getStatus());
        v.setStatusText(MaintainOrderStatusEnum.getLabel(o.getStatus()));
        v.setMaintainId(o.getMaintainId());
        v.setCost(o.getCost());
        v.setMaintainResult(o.getMaintainResult());
        v.setMaintainResultText(TreatmentRecordStatusEnum.getLabel(o.getMaintainResult()));
        boolean open = isOrder(o.getStatus(), MaintainOrderStatusEnum.TO_ASSIGN)
                || isOrder(o.getStatus(), MaintainOrderStatusEnum.ASSIGNED);
        v.setOverdueDays(open && o.getPlanDate() != null && o.getPlanDate().isBefore(today)
                ? (int) (today.toEpochDay() - o.getPlanDate().toEpochDay()) : 0);
        return v;
    }
    /** 状态比较：Integer 与枚举 int 码值，null 一律视为不匹配 */
    private static boolean isPlan(Integer status, MaintainPlanStatusEnum target) {
        return status != null && status == target.getCode();
    }

    private static boolean isOrder(Integer status, MaintainOrderStatusEnum target) {
        return status != null && status == target.getCode();
    }
}
