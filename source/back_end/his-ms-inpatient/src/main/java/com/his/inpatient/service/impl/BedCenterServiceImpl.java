package com.his.inpatient.service.impl;

import com.his.spi.service.PatientFacadeService;
import com.his.spi.vo.PatientMasterVO;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.constant.SystemConfigKeyConst;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.*;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.inpatient.dto.*;
import com.his.inpatient.entity.*;
import com.his.inpatient.mapper.*;
import com.his.inpatient.support.BedScopeOptions;
import com.his.inpatient.service.BedCenterService;
import com.his.inpatient.service.InpatientService;
import com.his.inpatient.vo.*;
import com.his.spi.service.RedisSequenceService;
import com.his.spi.service.SysMessageService;
import com.his.common.utils.UserUtils;
import com.his.spi.dto.InpatientAdmitDTO;
import com.his.spi.service.DutyRosterFacadeService;
import com.his.spi.service.DeptScopeService;
import com.his.spi.service.SystemFacadeService;
import com.his.spi.vo.DutyOfficerBriefVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 床位服务中心实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BedCenterServiceImpl extends ServiceImpl<BizBedWaitMapper, BizBedWait> implements BedCenterService {

    /**
     * 等待超时的最长天数；缺失或非法一律回落 7 天（不回落成"永不超时"）
     */
    private static final int MAX_WAIT_DAYS_FALLBACK = 7;
    /**
     * 匹配候选的数量上限：全院上千张床全列出来等于没列
     */
    private static final int MATCH_LIMIT = 30;
    /**
     * 等床多久没安排就找总值班（系统参数：duty.coord.bed_wait_hours，缺失/非法回落 24）
     */
    private static final int DUTY_BED_WAIT_HOURS_FALLBACK = 24;

    /**
     * 同一张等床单对同一个人两次催办的最小间隔（小时）。
     *
     * <p>与上面的「超时阈值」是两件事：阈值判「等多久算超时」，间隔判「多久提醒一次」。
     * 过去两者共用 duty.coord.bed_wait_hours，把阈值调小到 2 小时就等于每 2 小时刷一遍收件箱。
     */
    private static final int ESCALATE_REPEAT_HOURS = 24;

    private final PatientFacadeService patientFacadeService;
    private final RedisSequenceService redisSequenceService;

    private final BizBedWaitMapper bizBedWaitMapper;

    private final BedCenterMapper bedCenterMapper;

    private final SysBedMapper sysBedMapper;
    /**
     * 床位图聚合（与护士站共用，护士看在院患者，这里看可调配性）
     */
    private final BedMapMapper bedMapMapper;

    /**
     * 仅用于床位图子树层级展开（纯 BFS，不做岗位/数据权限收口）；本域跨科找床仍不走授权候选
     */
    private final DeptScopeService deptScopeService;


    private final BizAdmissionOrderMapper bizAdmissionOrderMapper;

    private final BizAdmissionMapper bizAdmissionMapper;

    private final SystemFacadeService systemFacadeService;
    /**
     * 收治复写入院主流程：不重写一套 admit，否则两条入口各推进一步就会打架
     */
    private final InpatientService inpatientService;
    /**
     * 全院当天谁负责：跨科调配与等床超时的兜底收口人（sql/169）
     */
    private final DutyRosterFacadeService dutyRosterService;

    private final SysMessageService sysMessageService;


    // 等床队列
    private static int indexOf(List<Long> ids, Long id) {
        if (ids == null || ids.isEmpty() || id == null) {
            return 0;
        }
        for (int i = 0; i < ids.size(); i++) {
            if (Objects.equals(ids.get(i), id)) {
                return i + 1;
            }
        }
        return 0;
    }

    /**
     * 等待时长的人读文案（时长格式化，不是码值映射）。
     *
     * <p>只表达"等了多久"，不做任何判断 —— 是否超时由 {@code expired} 单独给，
     * 不要在这里把"等了 8 天"直接说成"已超时"（阈值是可配的，写死在文案里改配置就失效）。
     */
    private static String waitDurationText(long hours) {
        if (hours < 1) {
            return "不足 1 小时";
        }
        if (hours < 24) {
            return hours + " 小时";
        }
        long days = hours / 24;
        long rest = hours % 24;
        return rest == 0 ? days + " 天" : days + " 天 " + rest + " 小时";
    }

    /**
     * 等床时长：算到「这件事办完」的那一刻为止，已结束的记录不再随时间上涨。
     *
     * <p>旧实现一律 {@code now - registerTime}，导致已收治/已取消的行也天天加一，
     * 一条 9 月的测试记录能涨成「78 天」「708 天」这种没人信的数。
     * 语义：等待中按现在算；已安排算到安排时；已收治算到入院时；已取消算到取消时。
     */
    private static long waitHours(BizBedWait wait) {
        LocalDateTime end;
        if (Objects.equals(BedWaitStatusEnum.ADMITTED.getCode(), wait.getWaitStatus())) {
            end = wait.getAdmitTime() != null ? wait.getAdmitTime() : wait.getAssignedTime();
        } else if (Objects.equals(BedWaitStatusEnum.CANCELLED.getCode(), wait.getWaitStatus())) {
            end = wait.getCancelTime() != null ? wait.getCancelTime() : wait.getAssignedTime();
        } else if (Objects.equals(BedWaitStatusEnum.ARRANGED.getCode(), wait.getWaitStatus())) {
            end = wait.getAssignedTime();
        } else {
            end = LocalDateTime.now();
        }
        // 历史脏数据可能缺结束时间：退回现在算，至少不会造出负数
        return TimeUtil.elapsedHours(wait.getRegisterTime(), end == null ? LocalDateTime.now() : end);
    }

    // 安排 / 释放 / 取消 / 收治

    /**
     * 时间统一截到秒：库表是 DATETIME(0)，写进去会被四舍五入，不截会导致"写进去的 ≠ 读回来的"
     */
    @Override
    public IPage<BedWaitVO> queuePage(BedWaitPageQueryDTO query) {
        LambdaQueryWrapper<BizBedWait> wrapper = new LambdaQueryWrapper<>();
        // 选中父科室时按子树聚合：排队申请科室落在「自身 + 后代」集合内（纯层级展开，不做岗位收口）
        Set<Long> applyDeptIds = query.getApplyDeptId() == null ? null
                : deptScopeService.descendantDeptIds(query.getApplyDeptId());
        wrapper.eq(BizBedWait::getDelFlag, 0);
        if (query.getWaitStatus() != null) {
            wrapper.eq(BizBedWait::getWaitStatus, query.getWaitStatus());
        } else if (!Boolean.TRUE.equals(query.getIncludeClosed())) {
            // 默认只放在办（等待中/已安排）：已收治、已取消是留档不是待办，
            // 混在队列里会让人误以为还有人在等床。
            wrapper.in(BizBedWait::getWaitStatus,
                    BedWaitStatusEnum.PENDING.getCode(), BedWaitStatusEnum.ARRANGED.getCode());
        }
        wrapper.in(applyDeptIds != null && !applyDeptIds.isEmpty(), BizBedWait::getApplyDeptId, applyDeptIds)
                .eq(applyDeptIds != null && applyDeptIds.isEmpty(), BizBedWait::getApplyDeptId, -1L)
                .eq(query.getPriority() != null, BizBedWait::getPriority, query.getPriority())
                .eq(query.getBedType() != null, BizBedWait::getBedType, query.getBedType())
                .and(TextUtil.hasText(query.getKeyword()), w -> w
                        .like(BizBedWait::getPatientName, query.getKeyword())
                        .or().like(BizBedWait::getWaitNo, query.getKeyword())
                        .or().like(BizBedWait::getPhone, query.getKeyword()));
        if (Boolean.TRUE.equals(query.getOverdueOnly())) {
            wrapper.lt(BizBedWait::getRegisterTime, LocalDateTime.now().minusDays(maxWaitDays()));
        }
        // 排序：在办的（等待中/已安排）浮到顶部，危重优先，同级按登记先后，末位补 id 保证翻页不重不漏。
        // 勾「含已结束」时历史行排在后面，不会把昨天已收治/已取消的记录挤到第一行 —— 队列顶部必须是"现在要办的事"。
        wrapper.last("ORDER BY (wait_status IN (0,1)) DESC, priority DESC, register_time ASC, id ASC");

        Page<BizBedWait> page = new Page<>(query.getPageNum(), query.getPageSize());
        IPage<BizBedWait> result = bizBedWaitMapper.selectPage(page, wrapper);

        // 全局位次：一次拉齐等待中的顺序，避免 offset 分页里序号从页首重新数。
        // 正常院区的等待队列是几十条量级；这里一次拉齐是为了让翻到第 2 页时序号不重新从 1 开始。
        List<Long> waitingIds = Collections.emptyList();
        try {
            waitingIds = bizBedWaitMapper.selectWaitingIds();
        } catch (Exception e) {
            log.warn("[床位中心] 排队位次计算失败，本次不返回 seq", e);
        }
        final List<Long> seqSource = waitingIds;

        IPage<BedWaitVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(result.getRecords().stream()
                .map(w -> decorate(w, seqSource))
                .collect(Collectors.toList()));
        return voPage;
    }

    @Override
    public BedWaitVO queueDetail(Long waitId) {
        // 详情页也要给全局位次：拿空列表进来 seq 恒为 0，页面上「排第几位」就成了假的
        List<Long> ids = Collections.emptyList();
        try {
            ids = bizBedWaitMapper.selectWaitingIds();
        } catch (Exception e) {
            log.warn("[床位中心] 排队位次计算失败，详情本次不返回 seq", e);
        }
        return decorate(requireWait(waitId), ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long upsertWait(BedWaitUpsertDTO dto) {
        PatientMasterVO patient = patientFacadeService.getPatient(dto.getPatientId());
        if (patient == null) {
            throw new BusinessException("患者不存在");
        }

        BizAdmissionOrder order = null;
        if (dto.getAdmissionOrderId() != null) {
            order = bizAdmissionOrderMapper.selectById(dto.getAdmissionOrderId());
            if (order == null) {
                throw new BusinessException("住院证不存在");
            }
            if (!Objects.equals(order.getPatientId(), dto.getPatientId())) {
                throw new BusinessException("住院证与所选患者不一致（证上患者：" + order.getPatientName() + "）");
            }
            // 一张证只能排一次队：重复的队列会让入院处不知道该按哪条安排床位
            String dup = existsByOrder(dto.getAdmissionOrderId(), dto.getId());
            if (dup != null) {
                throw new BusinessException("该住院证已登记床位排队（等待号 " + dup + "），请勿重复登记");
            }
        }

        if (dto.getId() != null) {
            return updateWait(dto, order);
        }
        return insertWait(dto, order);
    }

    private Long insertWait(BedWaitUpsertDTO dto, BizAdmissionOrder order) {
        // 同一患者在同一时刻只能排一次队：两条"等待中"的记录会让床位分配的对象变得不确定
        long active = bizBedWaitMapper.selectCount(new LambdaQueryWrapper<BizBedWait>()
                .eq(BizBedWait::getDelFlag, 0)
                .eq(BizBedWait::getPatientId, dto.getPatientId())
                .in(BizBedWait::getWaitStatus, BedWaitStatusEnum.PENDING.getCode(), BedWaitStatusEnum.ARRANGED.getCode()));
        if (active > 0) {
            throw new BusinessException("该患者已在床位排队队列中，不能重复登记");
        }

        BizBedWait wait = new BizBedWait();
        wait.setWaitNo(nextWaitNo());
        wait.setAdmissionOrderId(dto.getAdmissionOrderId());
        wait.setPatientId(dto.getPatientId());
        wait.setPatientNo(dto.getPatientNo());
        wait.setPatientName(dto.getPatientName());
        wait.setGender(dto.getGender());
        wait.setAge(dto.getAge());
        wait.setPhone(dto.getPhone());
        wait.setApplyDeptId(resolveApplyDeptId(dto, order));
        wait.setApplyDeptName(resolveApplyDeptName(dto, order, wait.getApplyDeptId()));
        wait.setExpectWardId(dto.getExpectWardId());
        wait.setBedType(TextUtil.blankToDefault(dto.getBedType(), "normal"));
        wait.setPriority(dto.getPriority() == null ? 1 : dto.getPriority());
        wait.setGenderLimit(dto.getGenderLimit() == null ? 0 : dto.getGenderLimit());
        wait.setIsolationFlag(dto.getIsolationFlag() == null ? 0 : dto.getIsolationFlag());
        wait.setExpectAdmitDate(dto.getExpectAdmitDate() != null ? dto.getExpectAdmitDate()
                : order != null && order.getExpectAdmitTime() != null ? order.getExpectAdmitTime().toLocalDate() : null);
        wait.setDiagnosisName(dto.getDiagnosisName());
        wait.setWaitStatus(BedWaitStatusEnum.PENDING.getCode());
        wait.setRegisterTime(TimeUtil.nowSeconds());
        wait.setRemark(dto.getRemark());
        bizBedWaitMapper.insert(wait);

        log.info("床位排队登记 waitNo={} waitId={} patient={} applyDept={} priority={} 床型={}",
                wait.getWaitNo(), wait.getId(), wait.getPatientName(), wait.getApplyDeptName(),
                wait.getPriority(), wait.getBedType());
        return wait.getId();
    }

    private Long updateWait(BedWaitUpsertDTO dto, BizAdmissionOrder order) {
        BizBedWait wait = requireWait(dto.getId());
        if (Objects.equals(BedWaitStatusEnum.ADMITTED.getCode(), wait.getWaitStatus())) {
            throw new BusinessException("该患者已收治入院，不能修改排队信息");
        }
        if (Objects.equals(BedWaitStatusEnum.CANCELLED.getCode(), wait.getWaitStatus())) {
            throw new BusinessException("该排队记录已取消，请重新登记");
        }
        BizBedWait upd = new BizBedWait();
        upd.setId(wait.getId());
        upd.setApplyDeptId(resolveApplyDeptId(dto, order));
        upd.setExpectWardId(dto.getExpectWardId());
        upd.setBedType(TextUtil.blankToDefault(dto.getBedType(), wait.getBedType()));
        upd.setPriority(dto.getPriority() == null ? wait.getPriority() : dto.getPriority());
        upd.setGenderLimit(dto.getGenderLimit() == null ? wait.getGenderLimit() : dto.getGenderLimit());
        upd.setIsolationFlag(dto.getIsolationFlag() == null ? wait.getIsolationFlag() : dto.getIsolationFlag());
        upd.setExpectAdmitDate(dto.getExpectAdmitDate());
        upd.setDiagnosisName(dto.getDiagnosisName());
        upd.setPhone(dto.getPhone());
        upd.setRemark(dto.getRemark());
        // 改的是"需求"，不是"事实"：assigned_* / wait_status / register_time 一概不在这里动
        bizBedWaitMapper.updateById(upd);

        log.info("床位排队修改 waitNo={} waitId={} priority={} 床型={}", wait.getWaitNo(), wait.getId(),
                upd.getPriority(), upd.getBedType());
        return wait.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignBed(BedAssignUpsertDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizBedWait wait = requireWait(dto.getWaitId());
        if (Objects.equals(BedWaitStatusEnum.ADMITTED.getCode(), wait.getWaitStatus())) {
            throw new BusinessException("该患者已收治入院，无需再安排床位");
        }
        if (Objects.equals(BedWaitStatusEnum.CANCELLED.getCode(), wait.getWaitStatus())) {
            throw new BusinessException("该排队记录已取消，请先重新登记");
        }

        SysBed bed = sysBedMapper.selectById(dto.getBedId());
        if (bed == null || !Objects.equals(0, bed.getDelFlag())) {
            throw new BusinessException("床位不存在");
        }
        if (!Objects.equals(BedStatusEnum.FREE.getCode(), bed.getBedStatus())) {
            throw new BusinessException("床位当前不可用（" + BedStatusEnum.getLabelOrUnknown(bed.getBedStatus()) + "），请选择空闲床位");
        }
        if (bed.getPatientId() != null) {
            throw new BusinessException("床位仍挂着其他患者，不能安排");
        }
        // 双保险：锁定态以外还要确认这张床没有被别的排队记录预留过。
        // 只用 bed_status 判的话，脏数据（状态是 1 但台账里有在途预留）会把同一张床给两个人。
        String conflict = existReservedAllocate(dto.getBedId());
        if (conflict != null) {
            throw new BusinessException("该床位已被其他排队记录预留（调配单 " + conflict + "），请换一张");
        }

        // 改派：先把原床退干净，再占新床。顺序反了会出现"两张床都被同一个人占着"的瞬间。
        if (Objects.equals(BedWaitStatusEnum.ARRANGED.getCode(), wait.getWaitStatus()) && wait.getAssignedBedId() != null) {
            doRelease(wait, "改派床位：释放原预留床", BedAllocateStatusEnum.VOID.getCode());
        }

        String wardName = wardName(bed.getWardId());
        String deptName = deptName(bed.getDeptId());

        LambdaUpdateWrapper<SysBed> upd = new LambdaUpdateWrapper<>();
        upd.eq(SysBed::getBedId, bed.getBedId())
                .set(SysBed::getBedStatus, BedStatusEnum.LOCKED.getCode())
                .set(SysBed::getPatientId, wait.getPatientId())
                .set(SysBed::getRemark, "床位中心预留：" + wait.getPatientName() + "（等待号 " + wait.getWaitNo() + "）");
        sysBedMapper.update(null, upd);
        // 锁定的床不计入病区占用数 —— 占用数的定义是 bed_status=2（人真的住进去了）

        LocalDateTime now = TimeUtil.nowSeconds();
        BizBedWait arrange = new BizBedWait();
        arrange.setId(wait.getId());
        arrange.setWaitStatus(BedWaitStatusEnum.ARRANGED.getCode());
        arrange.setAssignedBedId(bed.getBedId());
        arrange.setAssignedBedNo(bed.getBedNo());
        arrange.setAssignedWardId(bed.getWardId());
        arrange.setAssignedWardName(wardName);
        arrange.setAssignedDeptId(bed.getDeptId());
        arrange.setAssignedDeptName(deptName);
        arrange.setAssignedTime(now);
        arrange.setAssignedBy(operatorUser.getRealName());
        bizBedWaitMapper.updateById(arrange);

        boolean cross = wait.getApplyDeptId() != null && !Objects.equals(wait.getApplyDeptId(), bed.getDeptId());
        BizBedAllocate alloc = new BizBedAllocate();
        alloc.setAllocateNo(nextAllocateNo());
        alloc.setBedId(bed.getBedId());
        alloc.setBedNo(bed.getBedNo());
        alloc.setWardId(bed.getWardId());
        alloc.setWardName(wardName);
        alloc.setOwnDeptId(bed.getDeptId());
        alloc.setOwnDeptName(deptName);
        // 使用科室取患者的拟收治科室：这样台账上"谁的床在被谁借用"一目了然
        alloc.setUseDeptId(wait.getApplyDeptId());
        alloc.setUseDeptName(wait.getApplyDeptName());
        alloc.setWaitId(wait.getId());
        alloc.setPatientId(wait.getPatientId());
        alloc.setPatientName(wait.getPatientName());
        alloc.setAllocType(cross ? 2 : 1);
        alloc.setAllocStatus(BedAllocateStatusEnum.RESERVED.getCode());
        alloc.setOperatorId(operatorUser.getEmployeeId());
        alloc.setOperatorName(operatorUser.getRealName());
        alloc.setOperateTime(now);
        alloc.setRemark(dto.getRemark());
        bedCenterMapper.insert(alloc);

        // 有床了：等床超时催办到此为止，收件箱里那条「已等 N 小时」不必再挂着
        closeWaitCoordTodos(wait.getId(), MessageHandleStatusEnum.PROCESSED.getCode());

        log.info("床位安排成功 waitNo={} patient={} bed={}{} 归属科室={} 使用科室={} 类型={}",
                wait.getWaitNo(), wait.getPatientName(), deptName, bed.getBedNo(),
                deptName, wait.getApplyDeptName(), cross ? "跨科调配" : "本科室预留");

        // 跨科调配必须让总值班知道：这张床属于别人的科室，患者躺在别人科里，
        // 「接收科室肯不肯收、护理归谁、什么时候搬回本科」这三件事只有总值班能拍板。
        // 此前调配只落一条台账，协调全靠打电话 —— 台账上记着、电话没打，出了事查不到人。
        if (cross) {
            notifyDutyCrossDept(wait, alloc, bed, deptName);
        }
    }

    /**
     * 跨科调配 → 给当日总值班发协调待办（bizType=duty-coord，bizId=调配单ID）。
     *
     * <p>bizId 用<b>调配单</b>而不是等床单：等床超时催办也走 duty-coord，
     * 两条事件共用一个 bizId 会被判重互相吃掉（等床催过之后，真正安排床位的那条通知就发不出来了）。
     */
    private void notifyDutyCrossDept(BizBedWait wait, BizBedAllocate alloc, SysBed bed, String ownDeptName) {
        DutyOfficerBriefVO duty = dutyRosterService.current();
        if (duty == null || duty.getEmployeeId() == null) {
            // 今天没排总值班：不静默吞掉 —— 写日志，运维能从日志里看到"协调无人接手"
            log.warn("[床位调配] 跨科调配无人协调：waitNo={} 患者={} 占用 {} {} 床，但当日总值班未排班",
                    wait.getWaitNo(), wait.getPatientName(), ownDeptName, bed.getBedNo());
            return;
        }
        String title = "跨科调配协调：" + wait.getPatientName() + " → " + ownDeptName + bed.getBedNo() + " 床";
        String content = String.format(
                "患者 %s（等床号 %s，申请科室 %s）已安排到 %s 的 %s 床（跨科调配，调配单 %s）。"
                        + "请协调接收科室确认：护理归属、何时搬回本科室；接收科室拒收时由总值班裁定。",
                wait.getPatientName(), wait.getWaitNo(),
                wait.getApplyDeptName() == null ? "-" : wait.getApplyDeptName(),
                ownDeptName, bed.getBedNo(), alloc.getAllocateNo());
        BedCrossDeptNotifyPayloadVO payload = new BedCrossDeptNotifyPayloadVO();
        payload.setWaitNo(wait.getWaitNo());
        payload.setPatientName(wait.getPatientName());
        payload.setAllocateNo(alloc.getAllocateNo());
        payload.setOwnDeptName(ownDeptName);
        payload.setUseDeptName(wait.getApplyDeptName());
        payload.setBedNo(bed.getBedNo());
        sysMessageService.sendSystemMessage(duty.getEmployeeId(), duty.getEmployeeName(), title, content,
                BizTypeEnum.DUTY_COORD.getType(), alloc.getId(),
                "warning", cn.hutool.json.JSONUtil.toJsonStr(payload), 0);
    }

    /**
     * 等床超时 → 催当日总值班（定时 + 手工补跑）。
     *
     * <p>两个时间参数各管一件事：「超时阈值」判等多久算超时（duty.coord.bed_wait_hours，默认 24 小时），
     * 「重发间隔」判同一张单对同一个人多久提醒一次（{@link #ESCALATE_REPEAT_HOURS}，固定 24 小时）。
     *
     * <p>闭环靠状态推进收口：安排床位/办理入院/取消排队三处会把这条催办关掉
     * （见 {@link #closeWaitCoordTodos}），不再出现「人早收治了、待办还在喊已等 1800 小时」。
     */
    @Override
    public int escalateWaitToDuty() {
        int hours = dutyBedWaitHours();
        LocalDateTime deadLine = LocalDateTime.now().minusHours(hours);
        List<BizBedWait> overdue = bizBedWaitMapper.selectList(new LambdaQueryWrapper<BizBedWait>()
                .eq(BizBedWait::getWaitStatus, BedWaitStatusEnum.PENDING.getCode())
                .lt(BizBedWait::getRegisterTime, deadLine)
                .orderByAsc(BizBedWait::getRegisterTime));
        if (overdue.isEmpty()) {
            return 0;
        }
        DutyOfficerBriefVO duty = dutyRosterService.current();
        if (duty == null || duty.getEmployeeId() == null) {
            log.warn("[等床协调] {} 条等床记录已等待超过 {} 小时，但当日总值班未排班，无法催办", overdue.size(), hours);
            return 0;
        }
        int sent = 0;
        for (BizBedWait wait : overdue) {
            try {
                // 按「重发间隔」判重，不按「超时阈值」：阈值是判定线，调小是为了早发现，
                // 不该顺带把提醒频率也调密。没安排就一直挂着，24 小时提醒一次够用。
                if (sentWithinHours(BizTypeEnum.DUTY_COORD.getType(), wait.getId(), duty.getEmployeeId(), ESCALATE_REPEAT_HOURS)) {
                    continue;
                }
                long waited = wait.getRegisterTime() == null ? 0
                        : Duration.between(wait.getRegisterTime(), LocalDateTime.now()).toHours();
                String title = "等床超时需协调：" + wait.getPatientName() + "（已等 " + waited + " 小时）";
                String content = String.format(
                        "患者 %s（等床号 %s，申请科室 %s，%s）已等床 %d 小时仍未安排床位（阈值 %d 小时）。"
                                + "本科室无床时请总值班跨科协调床位或说明处置意见，不要让患者无限期等待。",
                        wait.getPatientName(), wait.getWaitNo(),
                        wait.getApplyDeptName() == null ? "-" : wait.getApplyDeptName(),
                        wait.getDiagnosisName() == null ? "诊断未填" : wait.getDiagnosisName(),
                        waited, hours);
                BedWaitEscalatePayloadVO payload = new BedWaitEscalatePayloadVO();
                payload.setWaitNo(wait.getWaitNo());
                payload.setPatientName(wait.getPatientName());
                payload.setApplyDeptName(wait.getApplyDeptName());
                payload.setWaitedHours(waited);
                if (sysMessageService.sendSystemMessage(duty.getEmployeeId(), duty.getEmployeeName(), title, content,
                        BizTypeEnum.DUTY_COORD.getType(), wait.getId(),
                        "urgent", cn.hutool.json.JSONUtil.toJsonStr(payload), 0)) {
                    sent++;
                }
            } catch (Exception ex) {
                log.error("[等床协调] waitNo={} 催办失败：{}", wait.getWaitNo(), ex.getMessage(), ex);
            }
        }
        if (sent > 0) {
            log.warn("[等床协调] 本次向总值班发出 {} 条等床超时待办（阈值 {} 小时）", sent, hours);
        }
        return sent;
    }

    // 统计 / 床位池 / 匹配

    /**
     * 同一业务单对同一收件人在 {@code hours} 小时内是否发过同类待办。
     *
     * <p>为什么不用 {@code receiverIdsOfBiz}（永久判重）：催办要催到事情被解决为止，
     * 永久判重的结果是"催过一次就永远不再催"，而等床/转诊这类挂住的单恰恰会越挂越久。
     */
    private boolean sentWithinHours(String bizType, Long bizId, Long receiverId, int hours) {
        try {
            // 只跟「催办类（urgent）」判重：跨科调配那条 warning 是通知不是催办，
            // 把它算进来会让等床催办永远发不出去（同一 waitId 已被"发过"）。
            return sysMessageService.sentWithinHours(bizType, bizId, receiverId, "urgent", hours);
        } catch (Exception ex) {
            // 判重查询失败不能当成"没发过"（会变成每轮狂发），也不能当成"发过"（会永远不催）：
            // 按"已发过"处理更安全，下一轮再试。
            log.error("[等床协调] 判重查询失败，本轮跳过 bizId={}：{}", bizId, ex.getMessage());
            return true;
        }
    }

    /**
     * 等床这条催办的收口：排队记录不再是「等床中」，催办就没有存在理由。
     *
     * <p>只关 bizId = 等床单 ID 的那条。跨科调配协调的 bizId 是<b>调配单</b> ID，
     * 它管的是「这张床借给别的科室之后护理归谁」，跟患者是否收治无关，不能顺手关掉。
     *
     * <p>收口失败不影响业务单据推进（SysMessageService 内部只记日志）：床位该安排的还是安排。
     *
     * @param targetStatus 安排/收治走 {@code PROCESSED}（事办成了），取消走 {@code CLOSED}（事不办了）
     */
    private void closeWaitCoordTodos(Long waitId, int targetStatus) {
        if (waitId == null) {
            return;
        }
        try {
            sysMessageService.closeTodoByBiz(BizTypeEnum.DUTY_COORD.getType(), waitId, targetStatus);
        } catch (Exception ex) {
            log.error("[等床协调] 收口待办失败 waitId={}：{}", waitId, ex.getMessage(), ex);
        }
    }

    /**
     * 等床催总值班阈值；缺失/非法一律回落 24 小时（不回落成"永不催"）
     */
    private int dutyBedWaitHours() {
        try {
            String configValue = systemFacadeService.findConfigValue(SystemConfigKeyConst.DUTY_COORD_BED_WAIT_HOURS);
            if (!TextUtil.hasText(configValue)) {
                return DUTY_BED_WAIT_HOURS_FALLBACK;
            }
            int v = Integer.parseInt(configValue.trim());
            return v > 0 ? v : DUTY_BED_WAIT_HOURS_FALLBACK;
        } catch (Exception ex) {
            return DUTY_BED_WAIT_HOURS_FALLBACK;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void releaseBed(BedWaitOperateDTO dto) {
        BizBedWait wait = requireWait(dto.getWaitId());
        if (!Objects.equals(BedWaitStatusEnum.ARRANGED.getCode(), wait.getWaitStatus())) {
            throw new BusinessException("只有「已安排床位」的排队记录可以退回队列（当前："
                    + BedWaitStatusEnum.getLabelOrUnknown(wait.getWaitStatus()) + "）");
        }
        String reason = TextUtil.hasText(dto.getReason()) ? dto.getReason() : "床位中心退回队列";
        doRelease(wait, reason, BedAllocateStatusEnum.RELEASED.getCode());
        log.info("床位退回队列 waitNo={} waitId={} 原因={}", wait.getWaitNo(), wait.getId(), reason);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelWait(BedWaitOperateDTO dto) {
        BizBedWait wait = requireWait(dto.getWaitId());
        if (Objects.equals(BedWaitStatusEnum.ADMITTED.getCode(), wait.getWaitStatus())) {
            throw new BusinessException("该患者已收治入院，不能取消排队");
        }
        if (Objects.equals(BedWaitStatusEnum.CANCELLED.getCode(), wait.getWaitStatus())) {
            throw new BusinessException("该排队记录已取消，无需重复操作");
        }
        // B-条件必填：同一 DTO 被「退回队列」接口复用，那里原因是选填（服务端兜默认值），字段加 @NotBlank 会把那条合法请求挡成 400，DTO 注解无法表达，保留
        if (!TextUtil.hasText(dto.getReason())) {
            throw new BusinessException("取消原因不能为空（患者去了别的医院还是转为门诊随访，对床位周转的解释完全不同）");
        }
        // 取消前先还床：否则这张床会一直锁着一个再也不会来的人
        if (Objects.equals(BedWaitStatusEnum.ARRANGED.getCode(), wait.getWaitStatus()) && wait.getAssignedBedId() != null) {
            doRelease(wait, "取消排队：" + dto.getReason(), BedAllocateStatusEnum.RELEASED.getCode());
        }
        BizBedWait upd = new BizBedWait();
        upd.setId(wait.getId());
        upd.setWaitStatus(BedWaitStatusEnum.CANCELLED.getCode());
        upd.setCancelReason(dto.getReason());
        upd.setCancelTime(TimeUtil.nowSeconds());
        bizBedWaitMapper.updateById(upd);
        // 人不来了：催办按「不办了」收口，而不是记成已处理
        closeWaitCoordTodos(wait.getId(), MessageHandleStatusEnum.CLOSED.getCode());
        log.info("床位排队取消 waitNo={} waitId={} 原因={}", wait.getWaitNo(), wait.getId(), dto.getReason());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String admit(BedWaitAdmitDTO dto) {
        BizBedWait wait = requireWait(dto.getWaitId());
        if (!Objects.equals(BedWaitStatusEnum.ARRANGED.getCode(), wait.getWaitStatus())) {
            throw new BusinessException("只有「已安排床位」的排队记录可以办理入院（当前："
                    + BedWaitStatusEnum.getLabelOrUnknown(wait.getWaitStatus()) + "）");
        }
        if (wait.getAssignedBedId() == null || wait.getAssignedWardId() == null) {
            throw new BusinessException("该排队记录没有已安排的床位，请先在床位池安排床位");
        }
        // B-条件必填：有住院证时途径由服务端强制为门诊（无证才必须有途径，病案首页必填），DTO 上的 @NotNull 会把有证收治挡成 400，保留
        if (wait.getAdmissionOrderId() == null && dto.getAdmitWay() == null) {
            throw new BusinessException("入院途径不能为空（病案首页必填项）");
        }

        InpatientAdmitDTO admitDto = new InpatientAdmitDTO();
        admitDto.setPatientId(wait.getPatientId());
        admitDto.setWardId(wait.getAssignedWardId());
        admitDto.setBedId(wait.getAssignedBedId());
        admitDto.setAdmissionOrderId(wait.getAdmissionOrderId());
        admitDto.setAdmitDoctorId(dto.getAdmitDoctorId());
        admitDto.setAdmitTime(dto.getAdmitTime());
        admitDto.setAdmitWay(dto.getAdmitWay());
        admitDto.setAdmitDiagnosisName(wait.getDiagnosisName());
        admitDto.setRemark(TextUtil.hasText(dto.getRemark())
                ? dto.getRemark() : "床位中心收治：" + wait.getWaitNo());
        // deptId 故意不传：入院科室由床位所属病区推导。
        // 跨科调配时这一步尤其重要 —— 人躺在哪个科就归哪个科，
        // 传了"他原本想去的那个科"就会出现人在骨科床、系统在呼吸科的分裂状态。

        Long admissionId = inpatientService.admit(admitDto);

        LocalDateTime admitTime = TimeUtil.toSeconds(dto.getAdmitTime() != null ? dto.getAdmitTime() : LocalDateTime.now());
        BizBedWait upd = new BizBedWait();
        upd.setId(wait.getId());
        upd.setWaitStatus(BedWaitStatusEnum.ADMITTED.getCode());
        upd.setAdmissionId(admissionId);
        upd.setAdmitTime(admitTime);
        bizBedWaitMapper.updateById(upd);

        LambdaUpdateWrapper<BizBedAllocate> allocUpd = new LambdaUpdateWrapper<>();
        allocUpd.eq(BizBedAllocate::getWaitId, wait.getId())
                .eq(BizBedAllocate::getAllocStatus, BedAllocateStatusEnum.RESERVED.getCode())
                .set(BizBedAllocate::getAllocStatus, BedAllocateStatusEnum.ADMITTED.getCode())
                .set(BizBedAllocate::getAdmissionId, admissionId);
        bedCenterMapper.update(null, allocUpd);

        // 已收治：床位这条线走完了
        closeWaitCoordTodos(wait.getId(), MessageHandleStatusEnum.PROCESSED.getCode());
        log.info("床位中心收治成功 waitNo={} waitId={} admissionId={} patient={}",
                wait.getWaitNo(), wait.getId(), admissionId, wait.getPatientName());
        return String.valueOf(admissionId);
    }

    @Override
    public BedWaitStatsVO queueStats() {
        BedWaitStatsVO vo = new BedWaitStatsVO();
        int maxDays = maxWaitDays();
        vo.setMaxWaitDays(maxDays);

        vo.setWaitingNormal(countBy(BedWaitStatusEnum.PENDING.getCode(), 1));
        vo.setWaitingUrgent(countBy(BedWaitStatusEnum.PENDING.getCode(), 2));
        vo.setWaitingCritical(countBy(BedWaitStatusEnum.PENDING.getCode(), 3));
        vo.setWaitingTotal(vo.getWaitingNormal() + vo.getWaitingUrgent() + vo.getWaitingCritical());
        vo.setArrangedCount(countBy(BedWaitStatusEnum.ARRANGED.getCode(), null));

        LocalDate today = LocalDate.now();
        vo.setAdmittedToday(countToday(today, BedWaitStatusEnum.ADMITTED.getCode(), "admit_time"));
        vo.setCancelledToday(countToday(today, BedWaitStatusEnum.CANCELLED.getCode(), "cancel_time"));
        vo.setOverdueCount(bizBedWaitMapper.selectCount(new LambdaQueryWrapper<BizBedWait>()
                .eq(BizBedWait::getDelFlag, 0)
                .eq(BizBedWait::getWaitStatus, BedWaitStatusEnum.PENDING.getCode())
                .lt(BizBedWait::getRegisterTime, LocalDateTime.now().minusDays(maxDays))));

        List<BizBedWait> waiting = bizBedWaitMapper.selectList(new LambdaQueryWrapper<BizBedWait>()
                .eq(BizBedWait::getDelFlag, 0)
                .eq(BizBedWait::getWaitStatus, BedWaitStatusEnum.PENDING.getCode()));
        LocalDateTime now = LocalDateTime.now();
        long sum = 0;
        long max = 0;
        for (BizBedWait w : waiting) {
            long hours = TimeUtil.elapsedHours(w.getRegisterTime(), now);
            sum += hours;
            max = Math.max(max, hours);
        }
        vo.setAvgWaitHours(waiting.isEmpty() ? 0 : sum / waiting.size());
        vo.setMaxWaitHours(max);

        vo.setCrossDeptCount(bedCenterMapper.selectCount(new LambdaQueryWrapper<BizBedAllocate>()
                .eq(BizBedAllocate::getDelFlag, 0)
                .eq(BizBedAllocate::getAllocStatus, BedAllocateStatusEnum.RESERVED.getCode())
                .eq(BizBedAllocate::getAllocType, 2)));
        return vo;
    }

    // 与住院证 / 入院的联动

    @Override
    public List<BedMatchVO> matchBeds(Long waitId) {
        BizBedWait wait = requireWait(waitId);
        if (Objects.equals(BedWaitStatusEnum.ADMITTED.getCode(), wait.getWaitStatus()) || Objects.equals(BedWaitStatusEnum.CANCELLED.getCode(), wait.getWaitStatus())) {
            throw new BusinessException("该排队记录已结束（"
                    + BedWaitStatusEnum.getLabelOrUnknown(wait.getWaitStatus()) + "），不需要再匹配床位");
        }
        String need = TextUtil.blankToDefault(wait.getBedType(), "normal");
        List<BedMatchVO> candidates = bedCenterMapper.selectMatchableBeds();
        List<BedMatchVO> result = new ArrayList<>();
        for (BedMatchVO b : candidates) {
            if (!usableFor(need, b.getBedType())) {
                continue;
            }
            boolean sameDept = wait.getApplyDeptId() != null && Objects.equals(wait.getApplyDeptId(), b.getDeptId());
            boolean sameType = Objects.equals(need, b.getBedType());
            BedMatchLevelEnum grade = sameDept
                    ? (sameType ? BedMatchLevelEnum.SAME_DEPT_SAME_TYPE : BedMatchLevelEnum.SAME_DEPT_OTHER_TYPE)
                    : (sameType ? BedMatchLevelEnum.CROSS_DEPT_SAME_TYPE : BedMatchLevelEnum.CROSS_DEPT_OTHER_TYPE);
            int score = switch (grade) {
                case SAME_DEPT_SAME_TYPE -> 100;
                case SAME_DEPT_OTHER_TYPE -> 80;
                case CROSS_DEPT_SAME_TYPE -> 50;
                case CROSS_DEPT_OTHER_TYPE -> 30;
            };
            boolean expectMatched = wait.getExpectWardId() != null && Objects.equals(wait.getExpectWardId(), b.getWardId());
            if (expectMatched) {
                score += 20;
            }
            b.setMatchLevel(grade.getCode());
            b.setMatchLevelText(grade.getLabel());
            b.setMatchScore(score);
            b.setBedTypeText(BedTypeEnum.getLabel(b.getBedType()));
            b.setExpectWardMatched(expectMatched);
            b.setGenderHint(wait.getGenderLimit() != null && !Objects.equals(0, wait.getGenderLimit()));
            b.setIsolationHint(Objects.equals(1, wait.getIsolationFlag()));
            b.setMatchReason(matchReason(grade, expectMatched, b));
            result.add(b);
        }
        // deptName / bedNo 在候选里可能为 null（靠 LEFT JOIN 出来的都有可能造不出名字），nullsFirst 顶住
        result.sort(Comparator.comparing(BedMatchVO::getMatchScore, Comparator.reverseOrder())
                .thenComparing(BedMatchVO::getDeptName, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(BedMatchVO::getBedNo, Comparator.nullsFirst(
                        Comparator.comparingInt(String::length).thenComparing(Comparator.naturalOrder()))));
        return result.size() > MATCH_LIMIT ? result.subList(0, MATCH_LIMIT) : result;
    }

    @Override
    public BedPoolVO bedPool(BedPoolPageQueryDTO query) {
        Long deptId = query.getDeptId();
        Long wardId = query.getWardId();
        // 选中父科室时按子树聚合：床位落在「自身 + 后代」科室集合内（纯层级展开，不做岗位收口）
        Set<Long> deptIds = deptId == null ? null : deptScopeService.descendantDeptIds(deptId);
        // 三元表达式两边必须是同一个包装类型：写成 `? BedStatusEnum.FREE.getCode() : query.getBedStatus()` 时
        // 左边是 int 常量、右边是 Integer，Java 会把右边拆箱 —— 前端不传 bedStatus 时直接 NPE，
        // 被兜成 500，报错文案完全不指向这里（已踩过一次）
        Integer bedStatus = Boolean.TRUE.equals(query.getAvailableOnly()) ? Integer.valueOf(BedStatusEnum.FREE.getCode()) : query.getBedStatus();
        String bedType = TextUtil.hasText(query.getBedType()) ? query.getBedType() : null;
        String keyword = TextUtil.hasText(query.getKeyword()) ? query.getKeyword().trim() : null;

        IPage<BedPoolVO.BedRow> paged = bedCenterMapper.selectBedPool(
                new Page<>(query.getPageNum(), query.getPageSize()), deptIds, wardId, bedStatus, bedType, keyword);
        List<BedPoolVO.BedRow> rows = paged.getRecords();
        for (BedPoolVO.BedRow row : rows) {
            row.setBedStatusText(BedStatusEnum.getLabel(row.getBedStatus()));
            row.setBedTypeText(BedTypeEnum.getLabel(row.getBedType()));
        }
        BedPoolVO vo = new BedPoolVO();
        vo.setTotal(paged.getTotal());
        vo.setRows(rows);
        return vo;
    }

    @Override
    public BedMapVO bedMap(BedMapQueryDTO query) {
        BedMapVO result = new BedMapVO();
        // 科室下拉与病区下拉共用这一份「科室 × 病区」床位数：原来两个下拉各扫一次 sys_bed
        List<BedScopeCountVO> scopeRows = bedMapMapper.selectBedScopeCounts();
        List<BedMapVO.DeptOption> deptOptions = BedScopeOptions.deptOptions(scopeRows);
        result.setDeptOptions(deptOptions);

        // 1) 科室：本域刻意不调 DeptScopeProvider —— 它的存在意义就是跨科找床，按岗位收口等于瞎。
        //    但不传 deptId 时也不能把全院 1000+ 张床一次画出来（画得下也没人看），
        //    所以优先落当前账号的主岗位科室，主科室没床才退到第一个有床科室。
        Long deptId = query.getDeptId();
        if (deptId == null) {
            CurrentUser user = UserUtils.getCurrentUser();
            Long ownDept = user == null ? null : user.getDeptId();
            boolean ownHasBed = ownDept != null
                    && deptOptions.stream().anyMatch(o -> ownDept.equals(o.getDeptId()));
            if (ownHasBed) {
                deptId = ownDept;
            } else if (!deptOptions.isEmpty()) {
                deptId = deptOptions.get(0).getDeptId();
            }
        }
        result.setDeptId(deptId);
        if (deptId == null) {
            result.setBeds(Collections.emptyList());
            result.setWardOptions(Collections.emptyList());
            result.setSummary(new BedMapVO.Summary());
            return result;
        }

        // 选中父科室时按子树聚合：床位/病区都落在「自身 + 后代」科室集合内
        Set<Long> deptIds = deptScopeService.descendantDeptIds(deptId);

        // 2) 病区必须落在已确定科室的子树内（防跨科窥探，与护士站同口径）
        Long wardId = query.getWardId();
        if (wardId != null) {
            BedMapVO.WardOption owner = bedMapMapper.selectWardOwner(wardId);
            if (owner == null) {
                throw new BusinessException("病区不存在");
            }
            if (!deptIds.contains(owner.getDeptId())) {
                throw new BusinessException("该病区不属于当前科室，无法查看");
            }
            result.setWardId(wardId);
            result.setWardName(owner.getWardName());
        }

        List<BedMapVO.BedCard> beds = bedMapMapper.selectBedCards(deptIds, wardId);
        for (BedMapVO.BedCard bed : beds) {
            bed.setBedStatusText(BedStatusEnum.getLabel(bed.getBedStatus()));
            // 预留去向：锁定床必须说得出"留给谁、多急"。否则护士站看到的就是一张
            // 点开什么都没有的死床，床位中心也没法在图上直接放人。
            if (bed.getReservedPriority() != null) {
                bed.setReservedPriorityText(BedPriorityEnum.getLabel(bed.getReservedPriority()));
            }
            if (bed.getAllocType() != null) {
                bed.setAllocTypeText(BedAllocTypeEnum.getLabel(bed.getAllocType()));
            }
            // 动作可用性一律服务端算：前端不自判状态机，避免"页面说能点、接口说不行"
            Integer st = bed.getBedStatus();
            bed.setCanReserve(Objects.equals(BedStatusEnum.FREE.getCode(), st));
            boolean reserved = Objects.equals(BedStatusEnum.LOCKED.getCode(), st) && bed.getReservedWaitId() != null;
            bed.setCanRelease(reserved);
            bed.setCanAdmit(reserved);
        }
        result.setBeds(beds);
        if (!beds.isEmpty()) {
            result.setDeptName(beds.get(0).getDeptName());
        }
        result.setWardOptions(BedScopeOptions.wardOptions(scopeRows, deptIds));
        result.setSummary(summarizeMap(beds));
        return result;
    }

    // 内部

    /**
     * 调配视角的顶部统计：只算"床能不能用"这一维。
     * 护理级别/术后天数/危重那些是护士站视角的统计，这里不掺 —— 一张图两种诉求混着算，
     * 最后谁都不知道那个百分比在说什么。
     */
    private BedMapVO.Summary summarizeMap(List<BedMapVO.BedCard> beds) {
        BedMapVO.Summary s = new BedMapVO.Summary();
        for (BedMapVO.BedCard bed : beds) {
            s.setTotalBeds(s.getTotalBeds() + 1);
            Integer st = bed.getBedStatus();
            if (st == null) {
                continue;
            }
            BedStatusEnum bedStatus = BedStatusEnum.fromCode(st);
            if (bedStatus == null) {
                continue;
            }
            switch (bedStatus) {
                case FREE -> s.setFree(s.getFree() + 1);
                case OCCUPIED -> s.setOccupied(s.getOccupied() + 1);
                case REPAIR -> s.setRepair(s.getRepair() + 1);
                case LOCKED -> s.setLocked(s.getLocked() + 1);
            }
        }
        // 使用率的分母排除维修与预留：这两类床本来就不可能被占用，算进分母会让"还有多少床可用"失真
        int usable = s.getTotalBeds() - s.getRepair() - s.getLocked();
        s.setUsageRate(usable <= 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(s.getOccupied()).multiply(BigDecimal.valueOf(100L))
                .divide(BigDecimal.valueOf(usable), 1, RoundingMode.HALF_UP));
        return s;
    }

    @Override
    public void syncFromOrder(BizAdmissionOrder order) {
        if (order == null || order.getId() == null) {
            return;
        }
        if (existsByOrder(order.getId(), null) != null) {
            return;
        }
        // 患者已经有一条无证排队的记录 → 把这张证接上去，而不是新建一个平行的队列。
        // 「有证无队」是数据断裂（拿这张证去入院处收治时，队列里查不到人在等），
        // 一张证在系统里必须有且只有一条排队记录对应的事实。
        BizBedWait pending = bizBedWaitMapper.selectOne(new LambdaQueryWrapper<BizBedWait>()
                .eq(BizBedWait::getDelFlag, 0)
                .eq(BizBedWait::getPatientId, order.getPatientId())
                .isNull(BizBedWait::getAdmissionOrderId)
                .in(BizBedWait::getWaitStatus, BedWaitStatusEnum.PENDING.getCode(), BedWaitStatusEnum.ARRANGED.getCode())
                .orderByDesc(BizBedWait::getId).last("LIMIT 1"));
        if (pending != null) {
            BizBedWait linkUpd = new BizBedWait();
            linkUpd.setId(pending.getId());
            linkUpd.setAdmissionOrderId(order.getId());
            linkUpd.setRemark("系统补充：关联住院证 " + order.getOrderNo());
            bizBedWaitMapper.updateById(linkUpd);
            log.info("已有排队记录关联住院证 waitNo={} orderNo={} patient={}",
                    pending.getWaitNo(), order.getOrderNo(), order.getPatientName());
            return;
        }
        long active = bizBedWaitMapper.selectCount(new LambdaQueryWrapper<BizBedWait>()
                .eq(BizBedWait::getDelFlag, 0)
                .eq(BizBedWait::getPatientId, order.getPatientId())
                .in(BizBedWait::getWaitStatus, BedWaitStatusEnum.PENDING.getCode(), BedWaitStatusEnum.ARRANGED.getCode()));
        if (active > 0) {
            // 已经在队列里的人再开一张证不该被队列拒绝，也不该产生第二条排队记录
            log.info("患者{}已在床位排队中，本次开证不重复入队", order.getPatientName());
            return;
        }
        BizBedWait wait = new BizBedWait();
        wait.setWaitNo(nextWaitNo());
        wait.setAdmissionOrderId(order.getId());
        wait.setPatientId(order.getPatientId());
        wait.setPatientNo(order.getPatientNo());
        wait.setPatientName(order.getPatientName());
        wait.setGender(order.getGender());
        wait.setAge(order.getAge());
        wait.setPhone(order.getPhone());
        wait.setApplyDeptId(order.getApplyDeptId());
        wait.setApplyDeptName(order.getApplyDeptName());
        wait.setBedType("normal");
        wait.setPriority(1);
        wait.setGenderLimit(0);
        wait.setIsolationFlag(0);
        wait.setExpectAdmitDate(order.getExpectAdmitTime() != null ? order.getExpectAdmitTime().toLocalDate() : null);
        wait.setDiagnosisName(order.getDiagnosisName());
        wait.setWaitStatus(BedWaitStatusEnum.PENDING.getCode());
        wait.setRegisterTime(TimeUtil.toSeconds(order.getOrderTime() != null ? order.getOrderTime() : LocalDateTime.now()));
        wait.setRemark("系统自动：随住院证 " + order.getOrderNo() + " 入队");
        bizBedWaitMapper.insert(wait);
        log.info("住院证自动入床队列 waitNo={} orderNo={} patient={}", wait.getWaitNo(), order.getOrderNo(), order.getPatientName());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelByOrder(Long orderId, String reason) {
        if (orderId == null) {
            return;
        }
        BizBedWait wait = bizBedWaitMapper.selectOne(new LambdaQueryWrapper<BizBedWait>()
                .eq(BizBedWait::getDelFlag, 0)
                .eq(BizBedWait::getAdmissionOrderId, orderId)
                .in(BizBedWait::getWaitStatus, BedWaitStatusEnum.PENDING.getCode(), BedWaitStatusEnum.ARRANGED.getCode())
                .orderByDesc(BizBedWait::getId).last("LIMIT 1"));
        if (wait == null) {
            return;
        }
        if (Objects.equals(BedWaitStatusEnum.ARRANGED.getCode(), wait.getWaitStatus()) && wait.getAssignedBedId() != null) {
            doRelease(wait, reason, BedAllocateStatusEnum.RELEASED.getCode());
            // doRelease 会把 wait_status 拉回 PENDING，这里再覆盖成 CANCELLED
        }
        BizBedWait upd = new BizBedWait();
        upd.setId(wait.getId());
        upd.setWaitStatus(BedWaitStatusEnum.CANCELLED.getCode());
        upd.setCancelReason(reason);
        upd.setCancelTime(TimeUtil.nowSeconds());
        bizBedWaitMapper.updateById(upd);
        // 住院证作废 → 队列退出，催办同样不该再挂着
        closeWaitCoordTodos(wait.getId(), MessageHandleStatusEnum.CLOSED.getCode());
        log.info("住院证作废联动退出队列 waitNo={} waitId={} 原因={}", wait.getWaitNo(), wait.getId(), reason);
    }

    @Override
    public void markAdmittedByPatient(Long patientId, Long admissionId, LocalDateTime admitTime) {
        if (patientId == null || admissionId == null) {
            return;
        }
        List<BizBedWait> rows = bizBedWaitMapper.selectList(new LambdaQueryWrapper<BizBedWait>()
                .eq(BizBedWait::getDelFlag, 0)
                .eq(BizBedWait::getPatientId, patientId)
                .in(BizBedWait::getWaitStatus, BedWaitStatusEnum.PENDING.getCode(), BedWaitStatusEnum.ARRANGED.getCode()));
        if (rows.isEmpty()) {
            return;
        }
        LocalDateTime time = TimeUtil.toSeconds(admitTime == null ? LocalDateTime.now() : admitTime);
        for (BizBedWait w : rows) {
            BizBedWait upd = new BizBedWait();
            upd.setId(w.getId());
            upd.setWaitStatus(BedWaitStatusEnum.ADMITTED.getCode());
            upd.setAdmissionId(admissionId);
            upd.setAdmitTime(time);
            bizBedWaitMapper.updateById(upd);

            LambdaUpdateWrapper<BizBedAllocate> allocUpd = new LambdaUpdateWrapper<>();
            allocUpd.eq(BizBedAllocate::getWaitId, w.getId())
                    .eq(BizBedAllocate::getAllocStatus, BedAllocateStatusEnum.RESERVED.getCode())
                    .set(BizBedAllocate::getAllocStatus, BedAllocateStatusEnum.ADMITTED.getCode())
                    .set(BizBedAllocate::getAdmissionId, admissionId);
            bedCenterMapper.update(null, allocUpd);
            closeWaitCoordTodos(w.getId(), MessageHandleStatusEnum.PROCESSED.getCode());
        }
        log.info("入院回填队列：patientId={} 收治={} 条，admissionId={}", patientId, rows.size(), admissionId);
    }

    /**
     * 释放当前锁定的床位，并按结局收敛台账：
     * 改派用 4-已作废（那张床确实被拿走过，只是没用上），退回/取消用 3-已释放。
     */
    private void doRelease(BizBedWait wait, String reason, int allocEndStatus) {
        Long bedId = wait.getAssignedBedId();
        if (bedId != null) {
            SysBed bed = sysBedMapper.selectById(bedId);
            if (bed != null && Objects.equals(BedStatusEnum.LOCKED.getCode(), bed.getBedStatus())) {
                // 必须显式 set null：updateById 的 NOT_NULL 策略会跳过 null，留下"床空了人还挂着"的脏数据
                LambdaUpdateWrapper<SysBed> upd = new LambdaUpdateWrapper<>();
                upd.eq(SysBed::getBedId, bedId)
                        .set(SysBed::getBedStatus, BedStatusEnum.FREE.getCode())
                        .set(SysBed::getPatientId, null)
                        .set(SysBed::getRemark, null);
                sysBedMapper.update(null, upd);
            }
            LambdaUpdateWrapper<BizBedAllocate> allocUpd = new LambdaUpdateWrapper<>();
            allocUpd.eq(BizBedAllocate::getBedId, bedId)
                    .eq(BizBedAllocate::getWaitId, wait.getId())
                    .eq(BizBedAllocate::getAllocStatus, BedAllocateStatusEnum.RESERVED.getCode())
                    .set(BizBedAllocate::getAllocStatus, allocEndStatus)
                    .set(BizBedAllocate::getReleaseTime, TimeUtil.nowSeconds())
                    .set(BizBedAllocate::getReleaseReason, reason);
            bedCenterMapper.update(null, allocUpd);
        }

        LambdaUpdateWrapper<BizBedWait> upd = new LambdaUpdateWrapper<>();
        upd.eq(BizBedWait::getId, wait.getId())
                // set null 必须用 Wrapper：见上面那条 NOT_NULL 的坑
                .set(BizBedWait::getWaitStatus, BedWaitStatusEnum.PENDING.getCode())
                .set(BizBedWait::getAssignedBedId, null)
                .set(BizBedWait::getAssignedBedNo, null)
                .set(BizBedWait::getAssignedWardId, null)
                .set(BizBedWait::getAssignedWardName, null)
                .set(BizBedWait::getAssignedDeptId, null)
                .set(BizBedWait::getAssignedDeptName, null)
                .set(BizBedWait::getAssignedTime, null)
                .set(BizBedWait::getAssignedBy, null);
        bizBedWaitMapper.update(null, upd);
    }

    private BedWaitVO decorate(BizBedWait wait, List<Long> waitingIds) {
        BedWaitVO vo = new BedWaitVO();
        BeanUtils.copyProperties(wait, vo);
        vo.setGenderText(SysGenderEnum.getLabel(wait.getGender()));
        vo.setBedTypeText(BedTypeEnum.getLabel(wait.getBedType()));
        vo.setPriorityText(BedPriorityEnum.getLabel(wait.getPriority()));
        vo.setGenderLimitText(BedGenderLimitEnum.getLabel(wait.getGenderLimit()));
        vo.setWaitStatusText(BedWaitStatusEnum.getLabel(wait.getWaitStatus()));

        long hours = waitHours(wait);
        vo.setWaitHours(hours);
        vo.setWaitDurationText(waitDurationText(hours));
        // 超时是查询时算出来的展示态：wait_status 仍然是「等待中」，
        // 前端要同时看到这两件事 —— 只看状态会把过期排队当成可用，只看超时又会丢掉真实状态
        vo.setExpired(Objects.equals(BedWaitStatusEnum.PENDING.getCode(), wait.getWaitStatus()) && hours >= maxWaitDays() * 24L);

        vo.setCrossDept(wait.getAssignedDeptId() != null && wait.getApplyDeptId() != null
                && !Objects.equals(wait.getAssignedDeptId(), wait.getApplyDeptId()));

        vo.setSeq(indexOf(waitingIds, wait.getId()));

        if (wait.getAdmissionId() != null) {
            vo.setAdmissionNo(admissionNo(wait.getAdmissionId()));
        }
        if (wait.getAdmissionOrderId() != null) {
            BizAdmissionOrder order = bizAdmissionOrderMapper.selectById(wait.getAdmissionOrderId());
            vo.setAdmissionOrderNo(order == null ? null : order.getOrderNo());
        }

        boolean pending = Objects.equals(BedWaitStatusEnum.PENDING.getCode(), wait.getWaitStatus());
        boolean arranged = Objects.equals(BedWaitStatusEnum.ARRANGED.getCode(), wait.getWaitStatus());
        // 操作可用性全部后端判：前端自己拼状态机的话，"已安排能不能改派"要在两边各写一遍，然后各自漂移
        vo.setCanAssign(pending || arranged);
        vo.setCanRelease(arranged);
        vo.setCanCancel(pending || arranged);
        vo.setCanAdmit(arranged);
        return vo;
    }

    private BizBedWait requireWait(Long waitId) {
        // C-非 web 入参：私有 requireXxx helper，被本类 GET 标量参数与多处内部派生值复用，Bean Validation 不覆盖，保留
        if (waitId == null) {
            throw new BusinessException("排队记录ID不能为空");
        }
        BizBedWait wait = bizBedWaitMapper.selectById(waitId);
        if (wait == null) {
            throw new BusinessException("排队记录不存在");
        }
        return wait;
    }

    /**
     * 该住院证是否已经在队列里（返回重复记录的等待号）
     */
    private String existsByOrder(Long orderId, Long excludeWaitId) {
        LambdaQueryWrapper<BizBedWait> w = new LambdaQueryWrapper<>();
        w.eq(BizBedWait::getDelFlag, 0).eq(BizBedWait::getAdmissionOrderId, orderId);
        if (excludeWaitId != null) {
            w.ne(BizBedWait::getId, excludeWaitId);
        }
        BizBedWait dup = bizBedWaitMapper.selectOne(w.orderByDesc(BizBedWait::getId).last("LIMIT 1"));
        return dup == null ? null : dup.getWaitNo();
    }

    /**
     * 该床位是否已有在途预留（返回调配单号）
     */
    private String existReservedAllocate(Long bedId) {
        BizBedAllocate alloc = bedCenterMapper.selectOne(new LambdaQueryWrapper<BizBedAllocate>()
                .eq(BizBedAllocate::getDelFlag, 0)
                .eq(BizBedAllocate::getBedId, bedId)
                .eq(BizBedAllocate::getAllocStatus, BedAllocateStatusEnum.RESERVED.getCode())
                .orderByDesc(BizBedAllocate::getId).last("LIMIT 1"));
        return alloc == null ? null : alloc.getAllocateNo();
    }

    /**
     * 普通需求不许占用专科资源，反过来可以降级。
     *
     * <p>把 ICU / VIP 床安排给普通择期患者，代价是真正需要的人来的时候没床 ——
     * 这是"资源被低效占用"，比让普通患者多等两天严重得多。
     */
    private boolean usableFor(String need, String bedType) {
        String type = TextUtil.blankToDefault(bedType, "normal");
        if (Objects.equals(need, "ICU")) {
            return Objects.equals("ICU", type);
        }
        if (Objects.equals(need, "VIP")) {
            return Objects.equals("VIP", type) || Objects.equals("normal", type);
        }
        return Objects.equals("normal", type);
    }

    private String matchReason(BedMatchLevelEnum grade, boolean expectMatched, BedMatchVO bed) {
        String base = switch (grade) {
            case SAME_DEPT_SAME_TYPE -> "本科室 " + bed.getDeptName() + "，床位类型完全匹配";
            case SAME_DEPT_OTHER_TYPE -> "本科室 " + bed.getDeptName() + "，床位类型降级可用";
            case CROSS_DEPT_SAME_TYPE -> "跨科调配（归属 " + bed.getDeptName() + "），床位类型完全匹配";
            case CROSS_DEPT_OTHER_TYPE -> "跨科调配（归属 " + bed.getDeptName() + "），床位类型降级可用";
        };
        return expectMatched ? base + "，且命中期望病区 " + bed.getWardName() : base;
    }

    private long countBy(int waitStatus, Integer priority) {
        LambdaQueryWrapper<BizBedWait> w = new LambdaQueryWrapper<>();
        w.eq(BizBedWait::getDelFlag, 0).eq(BizBedWait::getWaitStatus, waitStatus);
        if (priority != null) {
            w.eq(BizBedWait::getPriority, priority);
        }
        return bizBedWaitMapper.selectCount(w);
    }

    private long countToday(LocalDate today, int waitStatus, String timeCol) {
        LocalDateTime start = TimeUtil.dayStart(today);
        LambdaQueryWrapper<BizBedWait> w = new LambdaQueryWrapper<>();
        w.eq(BizBedWait::getDelFlag, 0)
                .eq(BizBedWait::getWaitStatus, waitStatus)
                .ge(waitStatus == BedWaitStatusEnum.ADMITTED.getCode() ? BizBedWait::getAdmitTime : BizBedWait::getCancelTime, start)
                .lt(waitStatus == BedWaitStatusEnum.ADMITTED.getCode() ? BizBedWait::getAdmitTime : BizBedWait::getCancelTime, start.plusDays(1));
        return bizBedWaitMapper.selectCount(w);
    }

    private String admissionNo(Long admissionId) {
        try {
            BizAdmission admission = bizAdmissionMapper.selectById(admissionId);
            return admission == null ? null : admission.getAdmissionNo();
        } catch (Exception e) {
            log.warn("[床位中心] 住院号查询失败 admissionId={}", admissionId, e);
            return null;
        }
    }

    private String wardName(Long wardId) {
        return wardId == null ? null : bedCenterMapper.selectWardName(wardId);
    }

    /**
     * 科室名称
     * <p>注意科室的主键叫 {@code id} 不叫 dept_id（本项目已踩过一次），
     * 所以这里只能单查，不能拿 SysBedMapper.selectWardById 顶。
     */
    private String deptName(Long deptId) {
        return deptId == null ? null : bedCenterMapper.selectDeptName(deptId);
    }

    private Long resolveApplyDeptId(BedWaitUpsertDTO dto, BizAdmissionOrder order) {
        if (dto.getApplyDeptId() != null) {
            return dto.getApplyDeptId();
        }
        if (order != null && order.getApplyDeptId() != null) {
            return order.getApplyDeptId();
        }
        return null;
    }

    private String resolveApplyDeptName(BedWaitUpsertDTO dto, BizAdmissionOrder order, Long deptId) {
        if (TextUtil.hasText(dto.getApplyDeptName())) {
            return dto.getApplyDeptName();
        }
        if (order != null && TextUtil.hasText(order.getApplyDeptName())) {
            return order.getApplyDeptName();
        }
        return deptId == null ? null : deptName(deptId);
    }

    private String nextWaitNo() {
        return redisSequenceService.generateBedWaitNo();
    }

    private String nextAllocateNo() {
        return redisSequenceService.generateBedAllocateNo();
    }

    /**
     * 最长等待天数：读不到或非法一律回落 7 天（不回落成"永不超时"）
     */
    private int maxWaitDays() {
        try {
            String configValue = systemFacadeService.findConfigValue(SystemConfigKeyConst.BED_WAIT_MAX_DAYS);
            if (!TextUtil.hasText(configValue)) {
                return MAX_WAIT_DAYS_FALLBACK;
            }
            int days = Integer.parseInt(configValue.trim());
            return days > 0 ? days : MAX_WAIT_DAYS_FALLBACK;
        } catch (Exception e) {
            log.warn("配置 {} 读取失败，按兜底值 {} 天", SystemConfigKeyConst.BED_WAIT_MAX_DAYS, MAX_WAIT_DAYS_FALLBACK);
            return MAX_WAIT_DAYS_FALLBACK;
        }
    }

}
