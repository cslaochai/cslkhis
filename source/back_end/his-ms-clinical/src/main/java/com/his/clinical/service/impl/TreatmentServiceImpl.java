package com.his.clinical.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.spi.dto.FeeBookDTO;
import com.his.common.enums.FeeCatalogTypeEnum;
import com.his.spi.vo.FeeRecordVO;
import com.his.common.base.PageResult;
import com.his.common.constant.DictTypeConst;
import com.his.common.enums.BillingStatusEnum;
import com.his.common.enums.EncounterTypeEnum;
import com.his.common.enums.FeeSourceTypeEnum;
import com.his.common.enums.OpdStationKindEnum;
import com.his.common.enums.PaymentItemTypeEnum;
import com.his.common.exception.BusinessException;
import com.his.common.entity.CurrentUser;
import com.his.common.util.NumUtil;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.clinical.dto.TreatmentDTO;
import com.his.clinical.entity.BizTreatmentApply;
import com.his.clinical.entity.BizTreatmentRecord;
import com.his.clinical.entity.SysTreatmentItem;
import com.his.common.enums.TreatmentApplyPayStatusEnum;
import com.his.common.enums.TreatmentApplySourceEnum;
import com.his.common.enums.TreatmentExecStatusEnum;
import com.his.common.enums.TreatmentRecordStatusEnum;
import com.his.clinical.mapper.BizTreatmentApplyMapper;
import com.his.clinical.mapper.BizTreatmentRecordMapper;
import com.his.clinical.mapper.SysTreatmentItemMapper;
import com.his.clinical.service.TreatmentService;
import com.his.clinical.support.TreatmentChargeInvoker;
import com.his.clinical.vo.RegistSnapshotVO;
import com.his.clinical.vo.TreatmentItemSnapshotVO;
import com.his.clinical.vo.TreatmentVO;
import com.his.spi.service.DeptScopeService;
import com.his.spi.service.DictCacheService;
import com.his.spi.service.ChargeFacadeService;
import com.his.spi.service.RedisSequenceService;
import com.his.spi.service.RegistFacadeService;
import com.his.spi.vo.BizAppointInfoListVO;
import com.his.common.utils.UserUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 门诊治疗室
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TreatmentServiceImpl extends ServiceImpl<BizTreatmentRecordMapper, BizTreatmentRecord> implements TreatmentService {

    private static final int AMOUNT_SCALE = 2;
    private static final String UNIT_TIMES = "次";
    private static final int BACK_DAYS = 31;
    private static final int AHEAD_DAYS = 365;
    /**
     * 代录处置单选「本次就诊」时最多回多少条挂号
     */
    private static final int REGIST_SELECT_LIMIT = 20;


    private final BizTreatmentApplyMapper bizTreatmentApplyMapper;

    private final BizTreatmentRecordMapper bizTreatmentRecordMapper;

    private final SysTreatmentItemMapper sysTreatmentItemMapper;

    private final RedisSequenceService redisSequenceService;

    private final DictCacheService dictCacheService;

    private final TreatmentChargeInvoker chargeInvoker;

    private final DeptScopeService deptScopeService;

    private final ChargeFacadeService chargeFacadeService;

    private final RegistFacadeService registFacadeService;

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static Long toLong(Object o) {
        if (o == null) {
            return null;
        }
        return o instanceof Number n ? n.longValue() : Long.parseLong(String.valueOf(o));
    }

    private static Integer toInt(Object o) {
        if (o == null) {
            return null;
        }
        return o instanceof Number n ? n.intValue() : Integer.parseInt(String.valueOf(o));
    }

    // 写入

    private static BigDecimal toDecimal(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof BigDecimal b) {
            return b;
        }
        if (o instanceof Number n) {
            return BigDecimal.valueOf(n.doubleValue());
        }
        String s = String.valueOf(o);
        return TextUtil.hasText(s) ? new BigDecimal(s) : null;
    }

    public PageResult<TreatmentVO.ApplyVO> listPageApplies(TreatmentDTO.ApplyQuery q) {        // 治疗申请按开单科室收口；执行流水（无科室列）在 execPage 里经申请单收口。
        // 例外：按工位类别（stationKind=7 治疗室）查询时走全院口径 —— 门诊治疗室是公共执行区，
        // 各科门诊患者都来换药/拆线，按护士本科室切会把别科的单整片滤掉（表现为"治疗室永远没单"）。
        boolean stationMode = q.getStationKind() != null;
        List<Long> scope = stationMode ? null : deptScopeService.scopedDeptIds(null);
        List<String> stationCodes = stationMode ? stationItemCodes(q.getStationKind()) : null;
        if (stationMode && stationCodes.isEmpty()) {
            return PageResult.of(0, q.getPageNum(), q.getPageSize(), 0, new ArrayList<>());
        }
        LambdaQueryWrapper<BizTreatmentApply> w = new LambdaQueryWrapper<>();
        String kw = TextUtil.trim(q.getKeyword());
        w.and(TextUtil.hasText(kw), x -> x.like(BizTreatmentApply::getPatientName, kw)
                        .or().like(BizTreatmentApply::getPatientNo, kw)
                        .or().like(BizTreatmentApply::getApplyNo, kw)
                        .or().like(BizTreatmentApply::getItemName, kw))
                .eq(q.getPatientId() != null, BizTreatmentApply::getPatientId, q.getPatientId())
                .eq(q.getRegistId() != null, BizTreatmentApply::getRegistId, q.getRegistId())
                .in(scope != null, BizTreatmentApply::getDeptId, scope)
                .in(stationMode, BizTreatmentApply::getItemCode, stationCodes)
                .eq(q.getApplyStatus() != null, BizTreatmentApply::getApplyStatus, q.getApplyStatus())
                .eq(q.getTreatmentItemId() != null, BizTreatmentApply::getTreatmentItemId, q.getTreatmentItemId())
                .ge(q.getStartDate() != null, BizTreatmentApply::getStartDate, q.getStartDate())
                .le(q.getEndDate() != null, BizTreatmentApply::getStartDate, q.getEndDate())
                .orderByDesc(BizTreatmentApply::getApplyId);
        Page<BizTreatmentApply> page = bizTreatmentApplyMapper.selectPage(new Page<>(q.getPageNum(), q.getPageSize()), w);
        List<TreatmentVO.ApplyVO> records = new ArrayList<>();
        for (BizTreatmentApply a : page.getRecords()) {
            records.add(toApplyVo(a));
        }
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    /**
     * 本人开出的疗程分页（门诊医生站「我开的处置」）。
     * 过滤维度只有「开单医生 = 当前登录员工」+ 页面上的状态/关键字，不做科室收口：
     * 医生跨科会诊开出的单也要能看到；执行护士、计费、打卡状态不在这里改，只读回看不落写接口。
     */
    public PageResult<TreatmentVO.ApplyVO> listPageMyApplies(TreatmentDTO.ApplyQuery q) {
        CurrentUser current = UserUtils.getCurrentUser();
        if (current == null || current.getEmployeeId() == null) {
            return PageResult.of(0, q.getPageNum(), q.getPageSize(), 0, new ArrayList<>());
        }
        LambdaQueryWrapper<BizTreatmentApply> w = new LambdaQueryWrapper<>();
        String kw = TextUtil.trim(q.getKeyword());
        w.eq(BizTreatmentApply::getDoctorId, current.getEmployeeId())
                .and(TextUtil.hasText(kw), x -> x.like(BizTreatmentApply::getPatientName, kw)
                        .or().like(BizTreatmentApply::getPatientNo, kw)
                        .or().like(BizTreatmentApply::getApplyNo, kw)
                        .or().like(BizTreatmentApply::getItemName, kw))
                .eq(q.getPatientId() != null, BizTreatmentApply::getPatientId, q.getPatientId())
                .eq(q.getApplyStatus() != null, BizTreatmentApply::getApplyStatus, q.getApplyStatus())
                .ge(q.getStartDate() != null, BizTreatmentApply::getStartDate, q.getStartDate())
                .le(q.getEndDate() != null, BizTreatmentApply::getStartDate, q.getEndDate())
                .orderByDesc(BizTreatmentApply::getApplyId);
        Page<BizTreatmentApply> page = bizTreatmentApplyMapper.selectPage(new Page<>(q.getPageNum(), q.getPageSize()), w);
        List<TreatmentVO.ApplyVO> records = new ArrayList<>();
        for (BizTreatmentApply a : page.getRecords()) {
            records.add(toApplyVo(a));
        }
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    /**
     * 工位类别 → 项目编码集合（项目归口在字典表 sys_treatment_item.station_kind 上，疗程表只存 item_code）。
     * 空集合时调用方必须把结果集直接判空返回，不能让 {@code in} 退化。
     */
    private List<String> stationItemCodes(Integer stationKind) {
        return sysTreatmentItemMapper.selectList(new LambdaQueryWrapper<SysTreatmentItem>()
                        .select(SysTreatmentItem::getItemCode)
                        .eq(SysTreatmentItem::getStationKind, stationKind))
                .stream().map(SysTreatmentItem::getItemCode).toList();
    }

    public TreatmentVO.ApplyDetailVO getDetail(Long applyId) {
        BizTreatmentApply apply = requireApply(applyId);
        TreatmentVO.ApplyDetailVO detail = new TreatmentVO.ApplyDetailVO();
        detail.setApply(toApplyVo(apply));
        List<BizTreatmentRecord> rows = bizTreatmentRecordMapper.selectList(new LambdaQueryWrapper<BizTreatmentRecord>()
                .eq(BizTreatmentRecord::getApplyId, applyId)
                .orderByAsc(BizTreatmentRecord::getExecSeq));
        Map<Long, BizTreatmentApply> one = new HashMap<>();
        one.put(applyId, apply);
        detail.setExecList(toExecVos(rows, one));
        return detail;
    }

    /**
     * 按次流水分页（治疗台与台账共用一套过滤口径）
     */
    public PageResult<TreatmentVO.ExecVO> listPageExecs(TreatmentDTO.ExecQuery q) {
        Page<BizTreatmentRecord> page = execPage(q, q.getPageNum(), q.getPageSize());
        Map<Long, BizTreatmentApply> applies = applyMap(page.getRecords());
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(),
                toExecVos(page.getRecords(), applies));
    }

    /**
     * 流水状态分布（与分页同一套过滤条件，但<b>不带上被统计的那一维</b>）。
     *
     * <p>否则页面按"已执行"过滤之后，"待执行"那一格必然显示 0，
     * 用户看到的是"没有待做的了"，而实际是"你正在只看已做的"。
     */
    public List<TreatmentVO.StatusCountVO> statusCount(TreatmentDTO.ExecQuery q) {
        List<TreatmentVO.StatusCountVO> out = new ArrayList<>();
        TreatmentDTO.ExecQuery ex = copy(q);
        ex.setExecStatus(null);
        for (int s = 0; s <= 2; s++) {
            TreatmentDTO.ExecQuery one = copy(ex);
            one.setExecStatus(s);
            out.add(countVo("exec-" + s, dictCacheService.getDicDataLabel(DictTypeConst.TREATMENT_EXEC_STATUS, s), execPage(one, 1, 1).getTotal()));
        }
        TreatmentDTO.ExecQuery ch = copy(q);
        ch.setChargeStatus(null);
        for (int s = 0; s <= 3; s++) {
            TreatmentDTO.ExecQuery one = copy(ch);
            one.setChargeStatus(s);
            out.add(countVo("charge-" + s, dictCacheService.getDicDataLabel(DictTypeConst.TREATMENT_CHARGE_STATUS, s), execPage(one, 1, 1).getTotal()));
        }
        return out;
    }

    /**
     * 治疗台统计。{@code stationKind} 给了就按该工位项目归口收口（治疗室页面传 7），
     * 不给沿用原口径（按登录人科室范围）。
     */
    public TreatmentVO.StatsVO stats(Integer stationKind) {
        LocalDate today = LocalDate.now();
        TreatmentVO.StatsVO v = new TreatmentVO.StatsVO();
        List<String> stationCodes = stationKind == null ? null : stationItemCodes(stationKind);
        if (stationCodes != null && stationCodes.isEmpty()) {
            return v;
        }
        LambdaQueryWrapper<BizTreatmentApply> running = new LambdaQueryWrapper<BizTreatmentApply>()
                .eq(BizTreatmentApply::getApplyStatus, TreatmentExecStatusEnum.PENDING.getCode());
        if (stationCodes != null) {
            running.in(BizTreatmentApply::getItemCode, stationCodes);
        }
        v.setRunningApplies(bizTreatmentApplyMapper.selectCount(running));
        Page<BizTreatmentRecord> todayPlan = execPage(queryOf(stationKind, null, today, null), 1, 1);
        v.setTodayPlan(todayPlan.getTotal());
        v.setTodayDone(execPage(queryOf(stationKind, TreatmentExecStatusEnum.DONE.getCode(), today, null), 1, 1).getTotal());
        v.setTodayPending(execPage(queryOf(stationKind, TreatmentExecStatusEnum.PENDING.getCode(), today, null), 1, 1).getTotal());
        TreatmentDTO.ExecQuery overdue = queryOf(stationKind, TreatmentExecStatusEnum.PENDING.getCode(), null, null);
        overdue.setOverdueOnly(true);
        v.setOverduePending(execPage(overdue, 1, 1).getTotal());
        TreatmentDTO.ExecQuery unbilled = queryOf(stationKind, TreatmentExecStatusEnum.DONE.getCode(), null, null);
        unbilled.setUnbilledOnly(true);
        v.setUnbilled(execPage(unbilled, 1, 1).getTotal());
        v.setChargeFail(execPage(queryOf(stationKind, null, null, BillingStatusEnum.FAILED.getCode()), 1, 1).getTotal());
        v.setTodayAmount(sumTodayChargeAmount(today, stationCodes));
        return v;
    }

    // 计费

    /**
     * 治疗项目候选（开单时选项目用，带单价与能解析出来的执行科室）。
     *
     * <p>{@code stationKind} 由调用方显式给：门诊治疗室传 7，只出换药/拆线/导管维护这类
     * 治疗室项目；临床路径模板配置不传，取全量。
     */
    public List<TreatmentVO.ItemSelectListVO> itemSelectList(String keyword, Integer limit, Integer stationKind) {
        List<TreatmentItemSnapshotVO> rows = sysTreatmentItemMapper.selectOptions(TextUtil.trim(keyword),
                Math.min(NumUtil.orDefault(limit, 50), 200), stationKind);
        // 医保目录类别按国家医保目录对照实算：未对照（如拆线）= 自费，开单前让医生看见
        Map<String, Integer> catalogTypes = chargeFacadeService.resolveYbCatalogTypes(PaymentItemTypeEnum.TREATMENT.getCode(),
                rows.stream().map(TreatmentItemSnapshotVO::getItemCode).toList());
        List<TreatmentVO.ItemSelectListVO> out = new ArrayList<>();
        for (TreatmentItemSnapshotVO row : rows) {
            TreatmentVO.ItemSelectListVO v = new TreatmentVO.ItemSelectListVO();
            v.setItemId(row.getItemId());
            v.setItemCode(row.getItemCode());
            v.setItemName(row.getItemName());
            v.setItemType(row.getItemType());
            v.setItemTypeText(dictCacheService.getDicDataLabel(DictTypeConst.TREATMENT_ITEM_TYPE, v.getItemType()));
            Integer catalogType = catalogTypes.getOrDefault(row.getItemCode(), FeeCatalogTypeEnum.SELF_PAY.getCode());
            v.setCatalogType(catalogType);
            v.setCatalogTypeText(FeeCatalogTypeEnum.getLabel(catalogType));
            v.setPrice(row.getPrice());
            v.setDuration(row.getDuration());
            v.setUsageMethod(row.getUsageMethod());
            v.setStationKind(row.getStationKind());
            v.setExecDeptId(row.getExecDeptId());
            v.setExecDeptName(row.getExecDeptName());
            out.add(v);
        }
        return out;
    }

    /**
     * 代录处置单的「本次就诊」下拉：跨模块取挂号事实，走 RegistFacadeService 端口，不碰挂号模块的 mapper。
     */
    public List<TreatmentVO.RegistSelectListVO> registSelectList(Long patientId) {
        List<BizAppointInfoListVO> regs = patientId == null
                ? List.of() : registFacadeService.listRegistsByPatient(patientId, REGIST_SELECT_LIMIT);
        List<TreatmentVO.RegistSelectListVO> out = new ArrayList<>();
        for (BizAppointInfoListVO r : regs) {
            TreatmentVO.RegistSelectListVO v = new TreatmentVO.RegistSelectListVO();
            v.setId(r.getId());
            v.setRegistNo(r.getRegistNo());
            v.setVisitDate(r.getVisitDate());
            v.setDeptName(r.getDeptName());
            v.setDoctorName(r.getDoctorName());
            v.setRegistStatus(r.getRegistStatus());
            out.add(v);
        }
        return out;
    }

    /**
     * 开单 / 改疗程。
     *
     * <p>改疗程只在「一次卡都没打过」时允许（次数、间隔、开始日、项目都可以重排）；
     * 已经开始的疗程只能对未执行的某一次单独改期 —— 已经做掉的那几次是既成事实。
     */
    @Transactional(rollbackFor = Exception.class)
    public TreatmentVO.ApplyDetailVO upsertApply(TreatmentDTO.ApplyUpsertDTO dto) {
        LocalDate start = dto.getStartDate();
        checkDateWindow(start, "疗程开始日期");
        int totalTimes = NumUtil.orDefault(dto.getTotalTimes(), 1);
        if (totalTimes < 1 || totalTimes > 60) {
            throw new BusinessException("疗程总次数应在 1~60 之间，当前：" + totalTimes);
        }
        int interval = NumUtil.orDefault(dto.getIntervalDays(), 1);
        if (interval < 1 || interval > 30) {
            throw new BusinessException("间隔天数应在 1~30 之间，当前：" + interval);
        }

        RegistSnapshotVO regist = bizTreatmentApplyMapper.selectRegistSnapshot(dto.getRegistId());
        if (regist == null || regist.getRegistId() == null) {
            throw new BusinessException("挂号记录不存在：" + dto.getRegistId());
        }
        if (regist.getRefundTime() != null || Integer.valueOf(5).equals(regist.getRegistStatus())) {
            throw new BusinessException("该挂号已退号/已取消，不能在已作废的就诊上开治疗");
        }
        // 开单科室取挂号科室：受限岗位默认只能给本科室就诊开治疗（治疗室项目的例外见下）
        TreatmentItemSnapshotVO item = sysTreatmentItemMapper.selectApplySnapshot(dto.getTreatmentItemId());
        if (item == null || item.getItemId() == null) {
            throw new BusinessException("治疗项目不存在或已删除：" + dto.getTreatmentItemId());
        }
        if (Integer.valueOf(0).equals(item.getStatus())) {
            throw new BusinessException("治疗项目「" + item.getItemName() + "」已停用，请改用其他项目");
        }
        // 治疗室项目是全院公共执行区，护理岗要给各科门诊患者登记/代录，不能再按本科室拦
        if (item.getStationKind() == null
                || item.getStationKind() != OpdStationKindEnum.TREATMENT.getCode()) {
            deptScopeService.assertDeptAccessible(regist.getDeptId());
        }
        // 本页是门诊治疗室：注射/输液/采血/康复各自有工位与计费口，替别的工位开单 = 账记到错的执行地。
        // 只管新开：存量疗程（早期按输液项目开的）允许继续重排收尾，不在半路卡住。
        if (dto.getApplyId() == null && item.getStationKind() != null
                && item.getStationKind() != OpdStationKindEnum.TREATMENT.getCode()) {
            throw new BusinessException("治疗项目「" + item.getItemName() + "」由「"
                    + OpdStationKindEnum.getLabel(item.getStationKind()) + "」执行，门诊治疗室不能开单");
        }
        BigDecimal price = item.getPrice();
        if (price == null || price.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("治疗项目「" + item.getItemName()
                    + "」未在价表定价，不能开单（无价疗程每次打卡都会计费失败，请先补价）");
        }

        Long applyId = dto.getApplyId();
        BizTreatmentApply apply;
        if (applyId == null) {
            apply = new BizTreatmentApply();
            apply.setApplyNo(redisSequenceService.generateTreatmentApplyNo());
            apply.setApplyTime(TimeUtil.nowSeconds());
            apply.setApplyStatus(TreatmentExecStatusEnum.PENDING.getCode());
            apply.setDoneTimes(0);
            // 新单一律「待缴费」：门诊处置是收费前置，缴费由收费成功回写推进（SourceAdvanceServiceImpl）
            apply.setPayStatus(TreatmentApplyPayStatusEnum.UNPAID.getCode());
        } else {
            apply = requireApply(applyId);
            if (Integer.valueOf(TreatmentExecStatusEnum.CANCELLED.getCode()).equals(apply.getApplyStatus())) {
                throw new BusinessException("疗程已取消，不能重新排期");
            }
            if (NumUtil.orDefault(apply.getDoneTimes(), 0) > 0) {
                throw new BusinessException("疗程已完成 " + apply.getDoneTimes() + " 次，不能再整体改次数/改期，"
                        + "请对未执行的那几次单独改期");
            }
            // 已缴费的单不能整体重排：钱已经进了结算账单，改次数会让账实不符；退费是收费窗口的事
            if (Integer.valueOf(TreatmentApplyPayStatusEnum.PAID.getCode()).equals(apply.getPayStatus())) {
                throw new BusinessException("处置单 " + apply.getApplyNo() + " 已缴费，不能整体改次数/改期；"
                        + "未执行次数需退费的，请到收费窗口按原单退费");
            }
            // 未缴费：把上一次排期开出来的、还挂在待结算清单里的记账行冲掉，再物理删流水（不留脏记录）
            reverseScheduleFees(apply, "重排作废旧排期");
            bizTreatmentRecordMapper.delete(new LambdaQueryWrapper<BizTreatmentRecord>()
                    .eq(BizTreatmentRecord::getApplyId, applyId));
        }

        apply.setRegistId(regist.getRegistId());
        apply.setRegistNo(regist.getRegistNo());
        apply.setPatientId(regist.getPatientId());
        apply.setPatientNo(regist.getPatientNo());
        apply.setPatientName(regist.getPatientName());
        apply.setDeptId(regist.getDeptId());
        apply.setDeptName(regist.getDeptName());
        // 开单医生 = 挂号单上的接诊医生：治疗室只做登记与执行，不在医生栏签上护士名
        // （以前取登录人，护士登记后「开单医生」栏里落的是护士，看着就是护理替医生开收费项目）。
        // 登记人本身就是 create_by，谁登记的可回溯，不必挤进 doctor 栏。
        apply.setDoctorId(regist.getDoctorId() != null ? regist.getDoctorId() : 0L);
        apply.setDoctorName(regist.getDoctorName());
        // 来源按"谁点的开单"现算，不信前端传值：登录人就是这张挂号单的接诊医生 → 医生申请，
        // 否则（护士/其他医生代录）→ 治疗室代录。审计必须能看出这张收费单是不是医生本人的意志。
        Long operatorId = UserUtils.getCurrentUser().getEmployeeId();
        apply.setSource(operatorId != null && operatorId.equals(regist.getDoctorId())
                ? TreatmentApplySourceEnum.DOCTOR.getCode() : TreatmentApplySourceEnum.STATION.getCode());
        apply.setTreatmentItemId(item.getItemId());
        apply.setItemCode(item.getItemCode());
        apply.setItemName(item.getItemName());
        apply.setItemType(item.getItemType());
        apply.setExecDeptId(item.getExecDeptId());
        apply.setExecDeptName(item.getExecDeptName());
        apply.setPrice(price.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP));
        apply.setTotalTimes(totalTimes);
        apply.setIntervalDays(interval);
        apply.setStartDate(start);
        if (apply.getDoneTimes() == null) {
            apply.setDoneTimes(0);
        }
        apply.setRemark(TextUtil.cut(dto.getRemark(), 500));
        // 部位与诊断：护士照着部位做，物价分档也要看部位与创面；列宽 100/200，超长先截断再落库
        if (TextUtil.hasText(TextUtil.trim(dto.getBodyPart()))) {
            apply.setBodyPart(TextUtil.cut(TextUtil.trim(dto.getBodyPart()), 100));
        }
        if (dto.getDiagnosis() != null) {
            apply.setDiagnosis(TextUtil.cut(TextUtil.trim(dto.getDiagnosis()), 200));
        }

        if (applyId == null) {
            bizTreatmentApplyMapper.insert(apply);
        } else {
            bizTreatmentApplyMapper.updateById(apply);
        }
        buildSchedule(apply);
        // 开单即记账：先把每一期的 L1 记账行落出来，患者才能在收费窗口看到这张单
        billSchedule(apply);
        log.info("门诊治疗开单成功 applyNo={} 项目={} 共 {} 次 开始 {} 单价 {} 来源={}",
                apply.getApplyNo(), apply.getItemName(), totalTimes, start, apply.getPrice(),
                TreatmentApplySourceEnum.getLabel(apply.getSource()));
        return getDetail(apply.getApplyId());
    }

    // 排期与状态

    /**
     * 改期（单条待执行流水挪到别的日期）
     */
    @Transactional(rollbackFor = Exception.class)
    public TreatmentVO.ExecVO rescheduleExec(TreatmentDTO.ExecReschedule dto) {
        BizTreatmentRecord exec = requireExec(dto.getRecordId());
        BizTreatmentApply apply = requireApply(exec.getApplyId());
        if (!Integer.valueOf(TreatmentExecStatusEnum.PENDING.getCode()).equals(exec.getExecStatus())) {
            throw new BusinessException("第 " + exec.getExecSeq() + " 次已" + execStatusText(exec.getExecStatus()) + "，不能改期");
        }
        if (Integer.valueOf(TreatmentExecStatusEnum.CANCELLED.getCode()).equals(apply.getApplyStatus())) {
            throw new BusinessException("疗程已取消，不能再改期");
        }
        checkDateWindow(dto.getPlanDate(), "计划执行日期");
        LocalDate old = exec.getPlanDate();
        exec.setPlanDate(dto.getPlanDate());
        exec.setRemark(TextUtil.cut("改期 " + (old == null ? "—" : old) + " → " + dto.getPlanDate()
                + "：" + TextUtil.trim(dto.getReason()), 500));
        bizTreatmentRecordMapper.updateById(exec);
        return toExecVo(exec, apply);
    }

    /**
     * 打卡：把这一行从「待执行」推到「已执行」，随后按次计费。
     *
     * <p>计费失败<b>不</b>回滚打卡（见类注释第 2 条）：计费经 {@link TreatmentChargeInvoker} 走
     * REQUIRES_NEW 独立事务，异常在这一层被挡住并留痕；同事务直调会让记账把整个事务标成
     * rollback-only，try-catch 也救不回来（提交时抛 UnexpectedRollbackException，打卡一起丢）。
     */
    @Transactional(rollbackFor = Exception.class)
    public TreatmentVO.ExecVO executeExec(TreatmentDTO.ExecExecute dto) {
        BizTreatmentRecord exec = requireExec(dto.getRecordId());
        BizTreatmentApply apply = requireApply(exec.getApplyId());
        String blocked = blockReason(exec, apply);
        if (blocked != null) {
            throw new BusinessException(blocked);
        }
        LocalDateTime now = TimeUtil.nowSeconds();
        exec.setExecStatus(TreatmentExecStatusEnum.DONE.getCode());
        exec.setExecuteTime(now);
        exec.setRecordStatus(Integer.valueOf(0).equals(dto.getRecordStatus()) ? 0 : 1);
        exec.setResult(TextUtil.cut(TextUtil.hasText(dto.getResult()) ? dto.getResult()
                : ("第 " + exec.getExecSeq() + " 次治疗完成，过程顺利"), 1000));
        exec.setRemark(TextUtil.cut(dto.getRemark(), 500));
        Long employeeId = UserUtils.getCurrentUser().getEmployeeId();
        exec.setNurseId(employeeId);
        exec.setExecutorName(TextUtil.cut(UserUtils.getCurrentUser().getRealName(), 50));
        bizTreatmentRecordMapper.updateById(exec);

        // 钱在开单时已经记过账，打卡只做核销；没记上的（价表缺失/记账异常）留给人点「补记」
        String chargeNote;
        if (Integer.valueOf(BillingStatusEnum.BILLED.getCode()).equals(exec.getChargeStatus())) {
            chargeNote = "第 " + exec.getExecSeq() + " 次已执行（费用开单时已记账，单号 " + exec.getFeeNo() + "）";
        } else {
            chargeNote = "第 " + exec.getExecSeq() + " 次已执行，但费用未记上（"
                    + BillingStatusEnum.getLabel(exec.getChargeStatus()) + "），请点「补记」";
        }
        refreshApplyProgress(apply, now);

        TreatmentVO.ExecVO vo = toExecVo(exec, apply);
        vo.setChargeNotice(chargeNote);
        return vo;
    }

    /**
     * 补记：给"开单时没记上账"或"执行时漏记"的那一次重试记账
     */
    @Transactional(rollbackFor = Exception.class)
    public TreatmentVO.ExecVO retryCharge(Long recordId) {
        BizTreatmentRecord exec = requireExec(recordId);
        BizTreatmentApply apply = requireApply(exec.getApplyId());
        if (Integer.valueOf(TreatmentExecStatusEnum.CANCELLED.getCode()).equals(exec.getExecStatus())) {
            throw new BusinessException("第 " + exec.getExecSeq() + " 次已取消，没有可补记的账");
        }
        if (Integer.valueOf(BillingStatusEnum.BILLED.getCode()).equals(exec.getChargeStatus())) {
            throw new BusinessException("第 " + exec.getExecSeq() + " 次已记账（记账单号 " + exec.getFeeNo() + "），不能重复补记");
        }
        String note = billOnce(exec, apply);
        TreatmentVO.ExecVO vo = toExecVo(exec, apply);
        vo.setChargeNotice(note);
        return vo;
    }

    // 组装 VO

    /**
     * 取消疗程：未执行的次数一并取消；已执行且已计费的行不退费（退费走收费窗口）
     */
    @Transactional(rollbackFor = Exception.class)
    public int cancelApply(TreatmentDTO.ApplyCancel dto) {
        BizTreatmentApply apply = requireApply(dto.getApplyId());
        if (Integer.valueOf(TreatmentExecStatusEnum.CANCELLED.getCode()).equals(apply.getApplyStatus())) {
            throw new BusinessException("疗程已是取消状态，无需重复取消");
        }
        // 已缴费的单不能在这里作废：钱已经收了，未执行次数必须先由收费窗口退费，账面才不会分叉
        if (Integer.valueOf(TreatmentApplyPayStatusEnum.PAID.getCode()).equals(apply.getPayStatus())) {
            throw new BusinessException("处置单 " + apply.getApplyNo() + " 已缴费，请先到收费窗口办理退费，再取消未执行的次数");
        }
        String reason = TextUtil.cut(TextUtil.trim(dto.getReason()), 500);
        List<BizTreatmentRecord> pending = bizTreatmentRecordMapper.selectList(new LambdaQueryWrapper<BizTreatmentRecord>()
                .eq(BizTreatmentRecord::getApplyId, apply.getApplyId())
                .eq(BizTreatmentRecord::getExecStatus, TreatmentExecStatusEnum.PENDING.getCode()));
        for (BizTreatmentRecord r : pending) {
            r.setExecStatus(TreatmentExecStatusEnum.CANCELLED.getCode());
            r.setRemark(TextUtil.cut("疗程取消：" + reason, 500));
            // 未缴费的单走到这里，账都还挂在待结算清单里，取消就一并冲掉（上面已挡掉已缴费的情形）
            if (Integer.valueOf(BillingStatusEnum.BILLED.getCode()).equals(r.getChargeStatus())
                    && r.getFeeRecordId() != null) {
                try {
                    chargeInvoker.reverse(r.getFeeRecordId(), "处置单取消：" + reason);
                    r.setChargeStatus(BillingStatusEnum.REVERSED.getCode());
                    r.setChargeFailReason("");
                } catch (Exception e) {
                    log.warn("取消处置单时红冲失败 recordId={} feeId={}（多为已结算，需收费窗口退费）",
                            r.getRecordId(), r.getFeeRecordId(), e);
                    r.setChargeFailReason(TextUtil.cut("取消时红冲失败：" + e.getMessage(),
                            BizTreatmentRecord.REASON_MAX));
                }
            }
            bizTreatmentRecordMapper.updateById(r);
        }
        apply.setApplyStatus(TreatmentExecStatusEnum.CANCELLED.getCode());
        apply.setRemark(TextUtil.cut((apply.getRemark() == null ? "" : apply.getRemark() + " | ") + "取消：" + reason, 500));
        bizTreatmentApplyMapper.updateById(apply);
        log.info("门诊治疗疗程已取消 applyNo={} 连带取消未执行 {} 次", apply.getApplyNo(), pending.size());
        return pending.size();
    }

    /**
     * 删除申请单：只有"一次都没执行过"的疗程可以删
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteApply(Long applyId) {
        BizTreatmentApply apply = requireApply(applyId);
        long done = bizTreatmentRecordMapper.selectCount(new LambdaQueryWrapper<BizTreatmentRecord>()
                .eq(BizTreatmentRecord::getApplyId, applyId)
                .eq(BizTreatmentRecord::getExecStatus, TreatmentExecStatusEnum.DONE.getCode()));
        if (done > 0) {
            throw new BusinessException("该疗程已执行 " + done + " 次，执行流水是收费凭据的来源，不能删除（只能取消未执行的部分）");
        }
        if (Integer.valueOf(TreatmentApplyPayStatusEnum.PAID.getCode()).equals(apply.getPayStatus())) {
            throw new BusinessException("处置单 " + apply.getApplyNo() + " 已缴费，不能删除；"
                    + "未执行次数请到收费窗口退费，或在治疗台逐次改期");
        }
        // 开单时已经记过账（待结算），删单前必须把账冲掉，否则收费窗口挂着一张没来源的白条
        reverseScheduleFees(apply, "删除处置单作废账单");
        bizTreatmentRecordMapper.delete(new LambdaQueryWrapper<BizTreatmentRecord>().eq(BizTreatmentRecord::getApplyId, applyId));
        bizTreatmentApplyMapper.deleteById(applyId);
    }

    /**
     * 一次打卡计费一次，把结果写回流水行。
     *
     * @return 给人看的一句话（成功/失败/未计费原因），页面当场提示
     */
    private String billOnce(BizTreatmentRecord exec, BizTreatmentApply apply) {
        BigDecimal price = apply.getPrice();
        if (price == null) {
            markCharge(exec, BillingStatusEnum.FAILED.getCode(), null, null, null, "开单时未取到单价快照，未计费");
            return "已打卡，但项目没有单价快照：本次未计费（请补价后点「补记」）";
        }
        BigDecimal amount = price.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        FeeBookDTO dto = new FeeBookDTO();
        dto.setPatientId(apply.getPatientId());
        dto.setPatientNo(apply.getPatientNo());
        dto.setPatientName(apply.getPatientName());
        dto.setEncounterType(EncounterTypeEnum.OUTPATIENT.getCode());
        dto.setEncounterId(apply.getRegistId());
        dto.setEncounterNo(apply.getRegistNo());
        // ★ 科室用开单快照：按项目类型反查只会去问住院医嘱，门诊治疗单号在那张表里恒查不到
        dto.setDeptId(apply.getDeptId());
        dto.setDeptName(apply.getDeptName());
        dto.setItemType(PaymentItemTypeEnum.TREATMENT.getCode());
        dto.setItemCode(apply.getItemCode());
        dto.setItemName(apply.getItemName());
        dto.setUnit(UNIT_TIMES);
        dto.setQuantity(BigDecimal.ONE);
        dto.setPrice(price);
        dto.setSourceType(FeeSourceTypeEnum.TREATMENT_APPLY.getCode());
        // 幂等锚点 = 执行流水行ID（一次打卡一行）；用申请单ID会把第 2 次以后的真账抹掉
        dto.setSourceId(exec.getRecordId());
        dto.setSourceNo(TextUtil.hasText(apply.getApplyNo())
                ? apply.getApplyNo() : ("EXEC-" + exec.getRecordId()));
        // 医保目录类别按国家医保目录对照实算（未对照=自费 0）；不按项目大类拍脑袋写甲类
        dto.setCatalogType(chargeFacadeService.resolveYbCatalogType(dto.getItemType(), apply.getItemCode()));
        // 备注带上部位：收费窗口看到的是一条「换药(中) · 左小腿」，患者问起来才对得上
        String part = TextUtil.hasText(apply.getBodyPart()) ? " · " + apply.getBodyPart() : "";
        dto.setRemark(TextUtil.cut("门诊处置：" + apply.getItemName() + part + "，第 " + exec.getExecSeq() + " 次", 200));
        try {
            FeeRecordVO booked = chargeInvoker.book(dto);
            if (booked == null) {
                markCharge(exec, BillingStatusEnum.FAILED.getCode(), null, null, null, "记账入参缺定位信息（挂号/患者快照），本次未计费");
                return "记账入参不全：本次未计费（见流水上的失败原因）";
            }
            markCharge(exec, BillingStatusEnum.BILLED.getCode(), booked.getFeeNo(), booked.getId(), amount, null);
            return "已计费 " + amount + " 元（记账行 " + booked.getFeeNo() + "）";
        } catch (Exception e) {
            // 记账失败不能否认"这次治疗做了"：留痕 + 给人补记的机会，而不是把打卡一起回滚
            log.error("门诊治疗按次计费失败 recordId={} applyNo={}", exec.getRecordId(), apply.getApplyNo(), e);
            markCharge(exec, BillingStatusEnum.FAILED.getCode(), null, null, null, "计费异常：" + e.getMessage());
            return "记账失败：" + TextUtil.cut(e.getMessage(), 200) + "（可点「补记」重试）";
        }
    }

    /**
     * 开单即记账：把这张处置单下所有未记账的排期行各记一笔 L1 费用。
     *
     * <p>不是"每次打卡收一次"：门诊处置必须收费前置，账单要在患者去收费窗口之前就存在。
     * 幂等锚点仍是 recordId（见 {@link #billOnce}），重排后重跑不会记出双份账。
     */
    private void billSchedule(BizTreatmentApply apply) {
        List<BizTreatmentRecord> rows = bizTreatmentRecordMapper.selectList(new LambdaQueryWrapper<BizTreatmentRecord>()
                .eq(BizTreatmentRecord::getApplyId, apply.getApplyId())
                .eq(BizTreatmentRecord::getExecStatus, TreatmentExecStatusEnum.PENDING.getCode())
                .eq(BizTreatmentRecord::getChargeStatus, BillingStatusEnum.UNBILLED.getCode())
                .orderByAsc(BizTreatmentRecord::getExecSeq));
        for (BizTreatmentRecord row : rows) {
            billOnce(row, apply);
        }
    }

    /**
     * 冲掉"上一次排期"开出来、尚未结算的记账行（重排/改次数前调用）。
     * 已结算的账冲不动，只能让收费窗口退费 —— 那种情况直接拦住重排，不让账实分叉。
     */
    private void reverseScheduleFees(BizTreatmentApply apply, String reason) {
        List<BizTreatmentRecord> rows = bizTreatmentRecordMapper.selectList(new LambdaQueryWrapper<BizTreatmentRecord>()
                .eq(BizTreatmentRecord::getApplyId, apply.getApplyId())
                .eq(BizTreatmentRecord::getChargeStatus, BillingStatusEnum.BILLED.getCode()));
        for (BizTreatmentRecord row : rows) {
            if (row.getFeeRecordId() == null) {
                continue;
            }
            try {
                chargeInvoker.reverse(row.getFeeRecordId(), reason);
            } catch (Exception e) {
                throw new BusinessException("重排失败：第 " + row.getExecSeq() + " 次的记账行无法红冲（"
                        + TextUtil.cut(e.getMessage(), 120) + "），请先到收费窗口处理那张单");
            }
        }
    }

    // 内部工具

    private void markCharge(BizTreatmentRecord exec, int status, String feeNo, Long feeId,
                            BigDecimal amount, String reason) {
        boolean done = status == BillingStatusEnum.BILLED.getCode();
        exec.setChargeStatus(status);
        // fee_no / fee_record_id：存的就是 L1 记账行的 (fee_no, fee_id)：
        // 打卡与记账行一一对应，补记的幂等就靠这对指针 + source_id 唯一键。
        exec.setFeeNo(feeNo);
        exec.setFeeRecordId(feeId);
        exec.setChargeAmount(amount);
        // MP 默认 NOT_NULL 更新策略：null 不会写库，所以"清掉失败原因"必须传空串，
        // 否则补记成功后页面上还挂着上一次的失败原因（看起来像又失败了一次）。
        exec.setChargeFailReason(done ? "" : TextUtil.cut(reason, BizTreatmentRecord.REASON_MAX));
        exec.setChargeTime(done ? TimeUtil.nowSeconds() : null);
        bizTreatmentRecordMapper.updateById(exec);
    }

    private void buildSchedule(BizTreatmentApply apply) {
        LocalDate start = apply.getStartDate() == null ? LocalDate.now() : apply.getStartDate();
        int interval = NumUtil.orDefault(apply.getIntervalDays(), 1);
        int total = NumUtil.orDefault(apply.getTotalTimes(), 1);
        for (int seq = 1; seq <= total; seq++) {
            BizTreatmentRecord r = new BizTreatmentRecord();
            r.setRecordNo(apply.getApplyNo() + "-" + String.format("%02d", seq));
            r.setApplyId(apply.getApplyId());
            r.setTreatmentItemId(apply.getTreatmentItemId());
            r.setExecSeq(seq);
            r.setPlanDate(start.plusDays((long) (seq - 1) * interval));
            r.setExecStatus(TreatmentExecStatusEnum.PENDING.getCode());
            r.setChargeStatus(BillingStatusEnum.UNBILLED.getCode());
            r.setRecordStatus(TreatmentRecordStatusEnum.NORMAL.getCode());
            bizTreatmentRecordMapper.insert(r);
        }
    }

    private void refreshApplyProgress(BizTreatmentApply apply, LocalDateTime execTime) {
        long done = bizTreatmentRecordMapper.selectCount(new LambdaQueryWrapper<BizTreatmentRecord>()
                .eq(BizTreatmentRecord::getApplyId, apply.getApplyId())
                .eq(BizTreatmentRecord::getExecStatus, TreatmentExecStatusEnum.DONE.getCode()));
        apply.setDoneTimes((int) done);
        apply.setExecuteTime(execTime);
        if (!Integer.valueOf(TreatmentExecStatusEnum.CANCELLED.getCode()).equals(apply.getApplyStatus())) {
            apply.setApplyStatus(done > 0 ? TreatmentExecStatusEnum.DONE.getCode() : TreatmentExecStatusEnum.PENDING.getCode());
        }
        bizTreatmentApplyMapper.updateById(apply);
    }

    /**
     * 「这一行现在能不能打卡」的唯一口径：页面按钮显隐与后端写校验共用它。
     *
     * @return {@code null} 表示可以打卡；否则是不能打卡的原因
     */
    private String blockReason(BizTreatmentRecord exec, BizTreatmentApply apply) {
        if (Integer.valueOf(TreatmentExecStatusEnum.CANCELLED.getCode()).equals(apply.getApplyStatus())) {
            return "疗程已取消，不能再打卡";
        }
        if (Integer.valueOf(TreatmentExecStatusEnum.DONE.getCode()).equals(exec.getExecStatus())) {
            return "第 " + exec.getExecSeq() + " 次已于 " + exec.getExecuteTime() + " 打卡，不能重复";
        }
        if (Integer.valueOf(TreatmentExecStatusEnum.CANCELLED.getCode()).equals(exec.getExecStatus())) {
            return "第 " + exec.getExecSeq() + " 次已取消，不能打卡";
        }
        // 门诊处置收费前置：没缴费的单不能做，做了就是欠费治疗（住院才允许后付）
        if (Integer.valueOf(TreatmentApplyPayStatusEnum.UNPAID.getCode()).equals(apply.getPayStatus())
                && apply.getPrice() != null && apply.getPrice().signum() > 0) {
            return "处置单 " + apply.getApplyNo() + " 尚未缴费，请先到收费窗口或自助机缴费后再执行";
        }
        LocalDate plan = exec.getPlanDate();
        if (plan == null) {
            return "第 " + exec.getExecSeq() + " 次没有计划执行日期，请先改期排定日期";
        }
        LocalDate today = LocalDate.now();
        if (plan.isAfter(today)) {
            return "未到执行日期（计划 " + plan + "），不能提前打卡";
        }
        BizTreatmentRecord earlier = bizTreatmentRecordMapper.selectOne(new LambdaQueryWrapper<BizTreatmentRecord>()
                .eq(BizTreatmentRecord::getApplyId, exec.getApplyId())
                .eq(BizTreatmentRecord::getExecStatus, TreatmentExecStatusEnum.PENDING.getCode())
                .lt(BizTreatmentRecord::getExecSeq, exec.getExecSeq())
                .orderByAsc(BizTreatmentRecord::getExecSeq)
                .last("LIMIT 1"));
        if (earlier != null) {
            return "请先完成第 " + earlier.getExecSeq() + " 次（疗程必须按次序执行）";
        }
        return null;
    }

    private TreatmentVO.ApplyVO toApplyVo(BizTreatmentApply a) {
        TreatmentVO.ApplyVO v = new TreatmentVO.ApplyVO();
        BeanUtils.copyProperties(a, v);
        v.setItemTypeText(dictCacheService.getDicDataLabel(DictTypeConst.TREATMENT_ITEM_TYPE, a.getItemType()));
        v.setApplyStatusText(dictCacheService.getDicDataLabel(DictTypeConst.TREATMENT_APPLY_STATUS, a.getApplyStatus()));
        v.setPayStatusText(TreatmentApplyPayStatusEnum.getLabel(a.getPayStatus()));
        v.setSourceText(TreatmentApplySourceEnum.getLabel(a.getSource()));
        int total = NumUtil.orDefault(a.getTotalTimes(), 1);
        int done = NumUtil.orDefault(a.getDoneTimes(), 0);
        v.setDoneTimes(done);
        v.setProgressText(done + "/" + total);
        v.setPendingTimes(Math.max(total - done, 0));
        v.setFinished(done >= total);
        v.setPlanAmount(a.getPrice() == null ? null
                : a.getPrice().multiply(BigDecimal.valueOf(total)).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP));
        return v;
    }

    private List<TreatmentVO.ExecVO> toExecVos(List<BizTreatmentRecord> rows, Map<Long, BizTreatmentApply> applies) {
        List<TreatmentVO.ExecVO> out = new ArrayList<>();
        for (BizTreatmentRecord r : rows) {
            out.add(toExecVo(r, applies.get(r.getApplyId())));
        }
        return out;
    }

    private TreatmentVO.ExecVO toExecVo(BizTreatmentRecord r, BizTreatmentApply apply) {
        TreatmentVO.ExecVO v = new TreatmentVO.ExecVO();
        BeanUtils.copyProperties(r, v);
        v.setExecStatusText(dictCacheService.getDicDataLabel(DictTypeConst.TREATMENT_EXEC_STATUS, r.getExecStatus()));
        v.setChargeStatusText(dictCacheService.getDicDataLabel(DictTypeConst.TREATMENT_CHARGE_STATUS, r.getChargeStatus()));
        // execute_time / record_status 在老库是 NOT NULL 带默认值，未执行的行上是 MySQL 填的默认值，
        // 只有真的打过卡才有意义 —— 不按时机清空就会把"排期"显示成"已做"。
        boolean done = Integer.valueOf(TreatmentExecStatusEnum.DONE.getCode()).equals(r.getExecStatus());
        v.setExecuteTime(done ? r.getExecuteTime() : null);
        v.setRecordStatus(done ? r.getRecordStatus() : null);
        v.setRecordStatusText(done ? dictCacheService.getDicDataLabel(DictTypeConst.TREATMENT_RECORD_STATUS, r.getRecordStatus()) : null);
        LocalDate plan = r.getPlanDate();
        v.setOverdue(!done && plan != null && plan.isBefore(LocalDate.now()));
        if (apply != null) {
            v.setApplyNo(apply.getApplyNo());
            v.setPatientId(apply.getPatientId());
            v.setPatientNo(apply.getPatientNo());
            v.setPatientName(apply.getPatientName());
            v.setItemName(apply.getItemName());
            v.setItemType(apply.getItemType());
            v.setItemTypeText(dictCacheService.getDicDataLabel(DictTypeConst.TREATMENT_ITEM_TYPE, apply.getItemType()));
            v.setPrice(apply.getPrice());
            v.setBodyPart(apply.getBodyPart());
            v.setDiagnosis(apply.getDiagnosis());
            v.setDeptId(apply.getDeptId());
            v.setDeptName(apply.getDeptName());
            v.setExecDeptId(apply.getExecDeptId());
            v.setExecDeptName(apply.getExecDeptName());
        }
        String blocked = apply == null ? "疗程已删除，无法判定" : blockReason(r, apply);
        v.setCanExecute(blocked == null);
        v.setCannotExecuteReason(blocked);
        // 开单即记账：记账失败的待执行行也要能补记，否则这张单永远收不到钱
        v.setCanRetryCharge(!Integer.valueOf(BillingStatusEnum.BILLED.getCode()).equals(r.getChargeStatus())
                && !Integer.valueOf(TreatmentExecStatusEnum.CANCELLED.getCode()).equals(r.getExecStatus()));
        return v;
    }

    private Page<BizTreatmentRecord> execPage(TreatmentDTO.ExecQuery q, int pageNum, int pageSize) {
        LambdaQueryWrapper<BizTreatmentRecord> w = new LambdaQueryWrapper<>();
        // 流水表无科室列：按申请单开单科室收口（分页/状态分布/统计共用本方法，口径天然一致）。
        // 按工位类别（stationKind=7 治疗室）查询时不切科室，改为按项目归口收口 —— 见 listPageApplies 注释。
        List<Long> scope = q.getStationKind() == null ? deptScopeService.scopedDeptIds(null) : null;
        if (scope != null) {
            List<Long> scopedApplyIds = bizTreatmentApplyMapper.selectList(new LambdaQueryWrapper<BizTreatmentApply>()
                            .select(BizTreatmentApply::getApplyId).in(BizTreatmentApply::getDeptId, scope))
                    .stream().map(BizTreatmentApply::getApplyId).toList();
            if (scopedApplyIds.isEmpty()) {
                return new Page<>(pageNum, pageSize);
            }
            w.in(BizTreatmentRecord::getApplyId, scopedApplyIds);
        }
        if (q.getStationKind() != null) {
            List<String> stationCodes = stationItemCodes(q.getStationKind());
            List<Long> stationApplyIds = stationCodes.isEmpty() ? List.of()
                    : bizTreatmentApplyMapper.selectList(new LambdaQueryWrapper<BizTreatmentApply>()
                            .select(BizTreatmentApply::getApplyId)
                            .in(BizTreatmentApply::getItemCode, stationCodes))
                    .stream().map(BizTreatmentApply::getApplyId).toList();
            if (stationApplyIds.isEmpty()) {
                return new Page<>(pageNum, pageSize);
            }
            w.in(BizTreatmentRecord::getApplyId, stationApplyIds);
        }
        w.eq(q.getApplyId() != null, BizTreatmentRecord::getApplyId, q.getApplyId())
                .eq(q.getExecStatus() != null, BizTreatmentRecord::getExecStatus, q.getExecStatus())
                .eq(q.getChargeStatus() != null, BizTreatmentRecord::getChargeStatus, q.getChargeStatus())
                .eq(q.getPlanDate() != null, BizTreatmentRecord::getPlanDate, q.getPlanDate())
                .ge(q.getStartDate() != null, BizTreatmentRecord::getPlanDate, q.getStartDate())
                .le(q.getEndDate() != null, BizTreatmentRecord::getPlanDate, q.getEndDate());
        if (Boolean.TRUE.equals(q.getOverdueOnly())) {
            w.eq(BizTreatmentRecord::getExecStatus, TreatmentExecStatusEnum.PENDING.getCode())
                    .lt(BizTreatmentRecord::getPlanDate, LocalDate.now());
        }
        if (Boolean.TRUE.equals(q.getUnbilledOnly())) {
            w.eq(BizTreatmentRecord::getExecStatus, TreatmentExecStatusEnum.DONE.getCode())
                    .in(BizTreatmentRecord::getChargeStatus, BillingStatusEnum.UNBILLED.getCode(), BillingStatusEnum.FAILED.getCode());
        }
        if (q.getPatientId() != null || TextUtil.hasText(TextUtil.trim(q.getKeyword()))) {
            List<Long> applyIds = applyIds(q.getPatientId(), TextUtil.trim(q.getKeyword()));
            if (applyIds.isEmpty()) {
                return new Page<>(pageNum, pageSize);
            }
            w.in(BizTreatmentRecord::getApplyId, applyIds);
        }
        w.orderByAsc(BizTreatmentRecord::getPlanDate).orderByAsc(BizTreatmentRecord::getApplyId)
                .orderByAsc(BizTreatmentRecord::getExecSeq);
        return bizTreatmentRecordMapper.selectPage(new Page<>(pageNum, pageSize), w);
    }

    /**
     * 关键字/患者 → 申请单ID 集合（流水表上没有患者姓名列，只能先回申请单定位）
     */
    private List<Long> applyIds(Long patientId, String kw) {
        LambdaQueryWrapper<BizTreatmentApply> w = new LambdaQueryWrapper<>();
        w.select(BizTreatmentApply::getApplyId)
                .eq(patientId != null, BizTreatmentApply::getPatientId, patientId)
                .and(TextUtil.hasText(kw), x -> x.like(BizTreatmentApply::getPatientName, kw)
                        .or().like(BizTreatmentApply::getPatientNo, kw)
                        .or().like(BizTreatmentApply::getApplyNo, kw)
                        .or().like(BizTreatmentApply::getItemName, kw));
        List<Long> ids = new ArrayList<>();
        for (BizTreatmentApply a : bizTreatmentApplyMapper.selectList(w)) {
            ids.add(a.getApplyId());
        }
        return ids;
    }

    private Map<Long, BizTreatmentApply> applyMap(Collection<BizTreatmentRecord> rows) {
        Set<Long> ids = new HashSet<>();
        for (BizTreatmentRecord r : rows) {
            if (r.getApplyId() != null) {
                ids.add(r.getApplyId());
            }
        }
        Map<Long, BizTreatmentApply> map = new LinkedHashMap<>();
        if (ids.isEmpty()) {
            return map;
        }
        for (BizTreatmentApply a : bizTreatmentApplyMapper.selectBatchIds(ids)) {
            map.put(a.getApplyId(), a);
        }
        return map;
    }

    private BigDecimal sumTodayChargeAmount(LocalDate today, List<String> stationCodes) {
        LambdaQueryWrapper<BizTreatmentRecord> w = new LambdaQueryWrapper<BizTreatmentRecord>()
                .select(BizTreatmentRecord::getChargeAmount)
                .eq(BizTreatmentRecord::getExecStatus, TreatmentExecStatusEnum.DONE.getCode())
                .eq(BizTreatmentRecord::getChargeStatus, BillingStatusEnum.BILLED.getCode())
                .eq(BizTreatmentRecord::getPlanDate, today);
        if (stationCodes != null) {
            List<Long> ids = stationCodes.isEmpty() ? List.of()
                    : bizTreatmentApplyMapper.selectList(new LambdaQueryWrapper<BizTreatmentApply>()
                            .select(BizTreatmentApply::getApplyId)
                            .in(BizTreatmentApply::getItemCode, stationCodes))
                    .stream().map(BizTreatmentApply::getApplyId).toList();
            if (ids.isEmpty()) {
                return BigDecimal.ZERO.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
            }
            w.in(BizTreatmentRecord::getApplyId, ids);
        }
        List<BizTreatmentRecord> rows = bizTreatmentRecordMapper.selectList(w);
        BigDecimal sum = BigDecimal.ZERO;
        for (BizTreatmentRecord r : rows) {
            if (r.getChargeAmount() != null) {
                sum = sum.add(r.getChargeAmount());
            }
        }
        return sum.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
    }

    private TreatmentDTO.ExecQuery queryOf(Integer stationKind, Integer execStatus, LocalDate planDate, Integer chargeStatus) {
        TreatmentDTO.ExecQuery q = new TreatmentDTO.ExecQuery();
        q.setStationKind(stationKind);
        q.setExecStatus(execStatus);
        q.setPlanDate(planDate);
        q.setChargeStatus(chargeStatus);
        return q;
    }

    private TreatmentDTO.ExecQuery copy(TreatmentDTO.ExecQuery q) {
        TreatmentDTO.ExecQuery c = new TreatmentDTO.ExecQuery();
        BeanUtils.copyProperties(q, c);
        return c;
    }

    private TreatmentVO.StatusCountVO countVo(String key, String label, long count) {
        TreatmentVO.StatusCountVO v = new TreatmentVO.StatusCountVO();
        v.setKey(key);
        v.setLabel(label);
        v.setCount(count);
        return v;
    }

    private BizTreatmentApply requireApply(Long applyId) {
        // C-非 web 入参：除 web 入口外还被改期/执行/补记账用行记录上的 exec.getApplyId() 直调，
        // 那是库里读出来的值不是 HTTP 绑定入参，Bean Validation 不覆盖，保留
        if (applyId == null) {
            throw new BusinessException("治疗申请单ID不能为空");
        }
        BizTreatmentApply a = bizTreatmentApplyMapper.selectById(applyId);
        if (a == null) {
            throw new BusinessException("治疗申请单不存在：" + applyId);
        }
        assertApplyScope(a);
        return a;
    }

    /**
     * 单据科室门禁。治疗室项目（station_kind=7）是全院公共执行区：
     * 各科门诊患者都到同一间治疗室换药/拆线/雾化，护理岗按本科室收口就会出现
     * 「看得见单、点打卡报科室不在数据范围内」。输液(3)/注射(4)/采血(5) 仍按本科室收口。
     */
    private void assertApplyScope(BizTreatmentApply a) {
        if (!isTreatmentRoomItem(a.getItemCode())) {
            deptScopeService.assertDeptAccessible(a.getDeptId());
        }
    }

    private boolean isTreatmentRoomItem(String itemCode) {
        if (!TextUtil.hasText(itemCode)) {
            return false;
        }
        SysTreatmentItem item = sysTreatmentItemMapper.selectOne(new LambdaQueryWrapper<SysTreatmentItem>()
                .eq(SysTreatmentItem::getItemCode, itemCode).last("LIMIT 1"));
        return item != null
                && Integer.valueOf(OpdStationKindEnum.TREATMENT.getCode()).equals(item.getStationKind());
    }

    private BizTreatmentRecord requireExec(Long recordId) {
        BizTreatmentRecord r = bizTreatmentRecordMapper.selectById(recordId);
        if (r == null) {
            throw new BusinessException("治疗执行流水不存在：" + recordId);
        }
        return r;
    }

    private void checkDateWindow(LocalDate date, String label) {
        LocalDate today = LocalDate.now();
        if (date.isBefore(today.minusDays(BACK_DAYS))) {
            throw new BusinessException(label + "不得早于 " + today.minusDays(BACK_DAYS) + "（历史疗程不补开）");
        }
        if (date.isAfter(today.plusDays(AHEAD_DAYS))) {
            throw new BusinessException(label + "不得晚于 " + today.plusDays(AHEAD_DAYS));
        }
    }

    private String execStatusText(Integer status) {
        return dictCacheService.getDicDataLabel(DictTypeConst.TREATMENT_EXEC_STATUS, status);
    }
}
