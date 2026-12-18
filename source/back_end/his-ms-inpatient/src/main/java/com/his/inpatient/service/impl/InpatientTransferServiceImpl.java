package com.his.inpatient.service.impl;

import com.his.spi.service.PatientFacadeService;
import com.his.spi.vo.PatientMasterVO;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.enums.*;
import com.his.common.exception.BusinessException;
import com.his.common.support.WardAdmissionPolicy;
import com.his.spi.service.RedisSequenceService;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.inpatient.dto.InpatientTransferAcceptDTO;
import com.his.inpatient.dto.InpatientTransferCancelDTO;
import com.his.inpatient.dto.InpatientTransferPageQueryDTO;
import com.his.inpatient.dto.InpatientTransferUpsertDTO;
import com.his.inpatient.entity.*;
import com.his.inpatient.mapper.*;
import com.his.inpatient.service.InpatientOrderService;
import com.his.inpatient.service.InpatientTransferService;
import com.his.inpatient.support.IcuStaySyncSupport;
import com.his.inpatient.vo.InpatientTransferVO;
import com.his.spi.vo.WardVO;
import com.his.common.entity.CurrentUser;
import com.his.spi.service.DeptScopeService;
import com.his.common.utils.UserUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 住院转科实现（P4.2：发起 → 转入科室接收 → 停原医嘱 + 换科室换床 + 回写病历）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InpatientTransferServiceImpl extends ServiceImpl<BizInpatientTransferMapper, BizInpatientTransfer> implements InpatientTransferService {

    private final PatientFacadeService patientFacadeService;
    private final RedisSequenceService redisSequenceService;

    /** biz_inpatient_transfer.order_remark 列宽（varchar(1000)） */
    private static final int ORDER_REMARK_MAX_LEN = 1000;
    /** biz_inpatient_transfer.remark / transfer_reason / cancel_reason 列宽（varchar(500)） */
    private static final int TRANSFER_TEXT_MAX_LEN = 500;

    // 转科状态

    // 床位状态

    // 入院状态

    // 医嘱

    // 病历

    // 病案首页

    private final BizInpatientTransferMapper bizInpatientTransferMapper;
    private final BizAdmissionMapper bizAdmissionMapper;
    private final SysBedMapper sysBedMapper;
    private final BizInpatientRecordMapper bizInpatientRecordMapper;
    private final BizInpatientSummaryMapper bizInpatientSummaryMapper;
    private final BizInpatientOrderMapper bizInpatientOrderMapper;
    private final InpatientOrderService inpatientOrderService;
    private final DeptScopeService deptScopeService;
    private final IcuStaySyncSupport icuStaySyncSupport;

    // 查询

    @Override
    public IPage<InpatientTransferVO> listPage(InpatientTransferPageQueryDTO query) {
        Long reqDeptId = query.getFromDeptId() != null ? query.getFromDeptId() : query.getToDeptId();
        List<Long> deptIds = deptScopeService.scopedDeptIds(reqDeptId);
        IPage<BizInpatientTransfer> page = bizInpatientTransferMapper.selectTransferPage(
                new Page<>(query.getPageNum(), query.getPageSize()), query, deptIds);
        List<BizInpatientTransfer> records = page.getRecords();

        Map<Long, String> recordNos = loadRecordNos(records);
        Map<Long, Integer> admitStatus = loadAdmitStatus(records);

        return page.convert(e -> toVO(e,
                recordNos.get(e.getRecordId()),
                admitStatus.get(e.getAdmissionId())));
    }

    @Override
    public InpatientTransferVO getDetailById(Long transferId) {
        BizInpatientTransfer entity = bizInpatientTransferMapper.selectById(transferId);
        if (entity == null) {
            throw new BusinessException("转科记录不存在");
        }
        assertTransferAccessible(entity);
        Map<Long, String> recordNos = loadRecordNos(List.of(entity));
        Map<Long, Integer> admitStatus = loadAdmitStatus(List.of(entity));
        return toVO(entity, recordNos.get(entity.getRecordId()), admitStatus.get(entity.getAdmissionId()));
    }

    @Override
    public List<InpatientTransferVO> listByAdmission(Long admissionId) {
        List<BizInpatientTransfer> list = filterTransferScope(bizInpatientTransferMapper.selectByAdmission(admissionId));
        if (list.isEmpty()) {
            return List.of();
        }
        Map<Long, String> recordNos = loadRecordNos(list);
        Map<Long, Integer> admitStatus = loadAdmitStatus(list);
        return list.stream()
                .map(e -> toVO(e, recordNos.get(e.getRecordId()), admitStatus.get(e.getAdmissionId())))
                .collect(Collectors.toList());
    }

    @Override
    public long countPending(Long toDeptId, Long admissionId) {
        return bizInpatientTransferMapper.countPending(deptScopeService.scopedDeptIds(toDeptId), admissionId);
    }

    // 发起

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String save(InpatientTransferUpsertDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        int type = dto.getTransferType() == null ? 1 : dto.getTransferType();

        BizAdmission admission = bizAdmissionMapper.selectById(dto.getAdmissionId());
        if (admission == null) {
            throw new BusinessException("入院记录不存在");
        }
        if (!Objects.equals(AdmitStatusEnum.IN_HOSPITAL.getCode(), admission.getAdmitStatus())) {
            throw new BusinessException("该患者已出院，不能转科");
        }
        // 数据权限：只能对自己科室在院的患者发起转科（转入科室是业务目标，不受限）
        deptScopeService.assertDeptAccessible(admission.getDeptId());
        // 同科室请走换床：两者后果完全不同（换床不动科室、不停医嘱、不改首页），
        // 允许同科室走转科，等于每天制造一批"科室没变但转科次数 +1"的假轨迹。
        if (Objects.equals(admission.getDeptId(), dto.getToDeptId())) {
            throw new BusinessException("转入科室与原科室相同，同科室挪床请走「换床」");
        }
        if (bizInpatientTransferMapper.countPendingByAdmission(dto.getAdmissionId()) > 0) {
            throw new BusinessException("该患者已有一条待接收的转科申请，请先由转入科室接收或取消");
        }

        SysBed bed = sysBedMapper.selectById(dto.getToBedId());
        if (bed == null) {
            throw new BusinessException("转入床位不存在");
        }
        checkTargetBed(bed, dto.getToDeptId(), dto.getToWardId());
        // 转科类型必须与「是否进出 ICU」一致：ICU 在科由 biz_icu_stay 记录，类型错位会让转科轨迹与 ICU 在科对不上
        boolean toIcuBed = BedTypeEnum.ICU.getCode().equals(bed.getBedType());
        boolean inIcu = icuStaySyncSupport.findActive(dto.getAdmissionId()) != null;
        if (toIcuBed && type != TransferTypeEnum.TO_ICU.getCode()) {
            throw new BusinessException("转入床位是 ICU 床，转科类型须为「转入ICU」");
        }
        if (!toIcuBed && type == TransferTypeEnum.TO_ICU.getCode()) {
            throw new BusinessException("转科类型为「转入ICU」时须选择 ICU 床位");
        }
        if (inIcu && type != TransferTypeEnum.FROM_ICU.getCode()) {
            throw new BusinessException("患者当前在 ICU 在科，转科类型须为「ICU转出」");
        }
        if (!inIcu && type == TransferTypeEnum.FROM_ICU.getCode()) {
            throw new BusinessException("患者当前不在 ICU 在科，转科类型不能选「ICU转出」");
        }

        WardVO toWard = sysBedMapper.selectWardById(dto.getToWardId());
        if (toWard == null) {
            throw new BusinessException("转入病区不存在");
        }
        if (!Objects.equals(toWard.getDeptId(), dto.getToDeptId())) {
            throw new BusinessException("转入病区不属于转入科室（病区「" + toWard.getWardName()
                    + "」属于 " + toWard.getDeptName() + "）");
        }

        PatientMasterVO patient = patientFacadeService.getPatient(admission.getPatientId());
        if (patient == null) {
            throw new BusinessException("患者不存在");
        }

        LocalDateTime now = TimeUtil.nowSeconds();

        BizInpatientTransfer entity = new BizInpatientTransfer();
        entity.setTransferNo(nextTransferNo());
        entity.setAdmissionId(admission.getAdmissionId());
        entity.setAdmissionNo(admission.getAdmissionNo());
        entity.setPatientId(admission.getPatientId());
        entity.setPatientName(patient.getPatientName());

        // 转出侧全部取快照：发起之后、接收之前，患者还可能换了床（同科室换床不受待接收限制），
        // 真正生效时以接收那一刻的 admission 为准 —— 见 accept()
        entity.setFromDeptId(admission.getDeptId());
        entity.setFromDeptName(deptNameOf(admission.getDeptId()));
        entity.setFromWardId(admission.getWardId());
        entity.setFromWardName(wardNameOf(admission.getWardId()));
        entity.setFromBedId(admission.getBedId());
        entity.setFromBedNo(bedNoOf(admission.getBedId()));

        entity.setToDeptId(dto.getToDeptId());
        entity.setToDeptName(toWard.getDeptName());
        entity.setToWardId(dto.getToWardId());
        entity.setToWardName(toWard.getWardName());
        entity.setToBedId(bed.getBedId());
        entity.setToBedNo(bed.getBedNo());

        entity.setTransferType(type);
        entity.setTransferReason(TextUtil.cut(dto.getTransferReason(), TRANSFER_TEXT_MAX_LEN));
        entity.setHospitalDays(calcHospitalDays(admission.getAdmitTime(), now));
        entity.setStopOrdersCount(0);
        entity.setApplyDoctorId(operatorUser.getEmployeeId());
        entity.setApplyDoctorName(operatorUser.getEmployeeName());
        entity.setApplyTime(now);
        entity.setTransferStatus(TransferStatusEnum.PENDING.getCode());
        if (TextUtil.hasText(dto.getRemark())) {
            entity.setRemark(TextUtil.cut(dto.getRemark(), TRANSFER_TEXT_MAX_LEN));
        }
        bizInpatientTransferMapper.insert(entity);

        log.info("转科申请已提交 transferNo={} admissionId={} {} → {} 床位 {} 发起人={}",
                entity.getTransferNo(), admission.getAdmissionId(),
                entity.getFromDeptName(), entity.getToDeptName(), entity.getToBedNo(), entity.getApplyDoctorName());
        return entity.getTransferNo();
    }

    // 接收（转科在这一刻才真正生效）

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void accept(InpatientTransferAcceptDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizInpatientTransfer entity = bizInpatientTransferMapper.selectById(dto.getTransferId());
        if (entity == null) {
            throw new BusinessException("转科记录不存在");
        }
        assertTransferAccessible(entity);
        if (!Objects.equals(TransferStatusEnum.PENDING.getCode(), entity.getTransferStatus())) {
            throw new BusinessException("该转科申请当前状态为「"
                    + TransferStatusEnum.getLabelOrUnknown(entity.getTransferStatus())
                    + "」，只有「待接收」可以接收");
        }

        BizAdmission admission = bizAdmissionMapper.selectById(entity.getAdmissionId());
        if (admission == null) {
            throw new BusinessException("入院记录不存在，无法接收转科");
        }
        if (!Objects.equals(AdmitStatusEnum.IN_HOSPITAL.getCode(), admission.getAdmitStatus())) {
            throw new BusinessException("该患者已办理出院，不能接收转科；请取消本次申请");
        }

        // ★ 关键：重新校验目标床位。save 时它空闲，现在可能已被别人占用。
        SysBed newBed = sysBedMapper.selectById(entity.getToBedId());
        if (newBed == null) {
            throw new BusinessException("转入床位已不存在，请取消本次转科并重新申请");
        }
        checkTargetBed(newBed, entity.getToDeptId(), entity.getToWardId());

        completeTransfer(entity, admission, newBed, dto.getRemark(), TimeUtil.nowSeconds(), operatorUser, true);
    }

    /**
     * 转科生效的公共步骤（accept / enterIcu / exitIcu 共用）：
     * 停原科室长期医嘱 → 释放原床/占用新床 → 更新入院归属 → 同步病案首页（草稿）→ 回写转科记录病历 → 转科单收尾 → 同步 ICU 在科。
     *
     * <p>转出侧以**当前** admission 实际床位为准（待接收期间患者可能被换过床，轨迹仍保留发起时快照）。
     */
    private void completeTransfer(BizInpatientTransfer entity, BizAdmission admission, SysBed newBed,
                                  String acceptRemark, LocalDateTime now, CurrentUser operatorUser, boolean syncIcu) {
        Long oldBedId = admission.getBedId();
        Long oldWardId = admission.getWardId();

        // 0) 转科也要过收治范围：成人转进儿科病区、男性转进产科，从转科入口一样要拦住。
        // 先把人从原床放出去再发现收不了，床位和医嘱两头都要手工回滚。
        WardVO toWard = sysBedMapper.selectWardById(newBed.getWardId());
        if (toWard != null) {
            PatientMasterVO toPatient = patientFacadeService.getPatient(admission.getPatientId());
            WardAdmissionPolicy.assertAdmittable(toWard.getWardName(), toWard.getDeptName(),
                    toPatient == null ? null : toPatient.getBirthDate(),
                    toPatient == null ? null : toPatient.getGender());
        }

        // 1) 医嘱：先处置，后换科。停不掉的一定写进 order_remark，绝不静默。
        String orderRemark = settleLongOrders(entity);

        // 2) 床位：释放原床 + 占用新床
        releaseBed(oldBedId);
        occupyBed(newBed, admission.getPatientId(), newBed.getWardId());

        // 3) 入院记录：dept_id 是"当前科室"，随转科更新；admit_dept_id 一动不动
        admission.setDeptId(entity.getToDeptId());
        admission.setWardId(newBed.getWardId());
        admission.setBedId(newBed.getBedId());
        bizAdmissionMapper.updateById(admission);
        if (oldWardId != null && !Objects.equals(oldWardId, newBed.getWardId())) {
            sysBedMapper.syncWardOccupied(oldWardId);
        }

        // 4) 病案首页：草稿态才同步（dept = 出院科别），并补入院科别
        String summaryNote = syncSummary(entity, admission, newBed);

        // 5) 回写转科记录病历（record_type=10）
        PatientMasterVO patient = patientFacadeService.getPatient(admission.getPatientId());
        if (patient == null) {
            throw new BusinessException("患者不存在，无法回写转科病历");
        }
        BizInpatientRecord record = writeBackRecord(entity, patient, orderRemark, now);

        // 6) 转科单收尾
        entity.setTransferStatus(TransferStatusEnum.DONE.getCode());
        entity.setReceiveTime(now);
        entity.setReceiveDoctorId(operatorUser.getEmployeeId());
        entity.setReceiveDoctorName(operatorUser.getRealName());
        entity.setRecordId(record.getId());
        entity.setStopOrdersCount(countStoppedFromRemark(orderRemark));
        entity.setOrderRemark(orderRemark);
        if (TextUtil.hasText(acceptRemark)) {
            entity.setRemark(TextUtil.cut(appendNote(entity.getRemark(), acceptRemark), TRANSFER_TEXT_MAX_LEN));
        }
        if (summaryNote != null) {
            entity.setRemark(TextUtil.cut(appendNote(entity.getRemark(), summaryNote), TRANSFER_TEXT_MAX_LEN));
        }
        bizInpatientTransferMapper.updateById(entity);

        // 7) ICU 在科联动（转科接收自动同步；ICU 页面自己发起的入出科由调用方按登记信息落库）
        if (syncIcu) {
            syncIcuStayOnTransfer(entity, admission, newBed, now, operatorUser);
        }

        log.info("转科已生效 transferNo={} admissionId={} {} → {} 转科类型={} 停医嘱={} 回写病历={} 接收人={}",
                entity.getTransferNo(), admission.getAdmissionId(), entity.getFromDeptName(),
                entity.getToDeptName(), TransferTypeEnum.getLabel(entity.getTransferType()),
                entity.getStopOrdersCount(), record.getRecordNo(), entity.getReceiveDoctorName());
    }

    /**
     * 转科与 ICU 在科的联动（同事务）：
     * 转入 ICU 床 → 自动登记 ICU 在科；从 ICU 转回普通/专科/其他病区 → 自动关单出科（去向按「普通病房」）。
     */
    private void syncIcuStayOnTransfer(BizInpatientTransfer entity, BizAdmission admission, SysBed newBed,
                                       LocalDateTime now, CurrentUser operatorUser) {
        boolean toIcuBed = BedTypeEnum.ICU.getCode().equals(newBed.getBedType());
        BizIcuStay active = icuStaySyncSupport.findActive(admission.getAdmissionId());
        if (toIcuBed) {
            if (active == null) {
                icuStaySyncSupport.openStay(admission, newBed, entity.getFromDeptId(), entity.getFromDeptName(),
                        now, 1, null, entity.getTransferReason(),
                        "住院转科接收自动登记 ICU 入科（转科单 " + entity.getTransferNo() + "）",
                        operatorUser.getRealName());
            }
            return;
        }
        if (active != null) {
            icuStaySyncSupport.closeStay(active, IcuOutDestEnum.NORMAL_WARD.getCode(), now,
                    "转科出科：" + entity.getFromDeptName() + " → " + entity.getToDeptName()
                            + "（转科单 " + entity.getTransferNo() + "）", null, operatorUser.getRealName());
        }
    }

    // ICU 入出科登记直接联动转科（ICU 页面的入科/出科入口；不落「待接收」）

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void enterIcu(Long admissionId, Long bedId, LocalDateTime inTime, String reason, String remark) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizAdmission admission = bizAdmissionMapper.selectById(admissionId);
        if (admission == null) {
            throw new BusinessException("入院记录不存在");
        }
        if (!Objects.equals(AdmitStatusEnum.IN_HOSPITAL.getCode(), admission.getAdmitStatus())) {
            throw new BusinessException("患者已出院，不能办理 ICU 入科");
        }
        SysBed bed = sysBedMapper.selectById(bedId);
        if (bed == null) {
            throw new BusinessException("ICU 床位不存在");
        }
        if (!BedTypeEnum.ICU.getCode().equals(bed.getBedType())) {
            throw new BusinessException("床位「" + bed.getBedNo() + "」不是 ICU 床");
        }
        WardVO ward = sysBedMapper.selectWardById(bed.getWardId());
        if (ward == null) {
            throw new BusinessException("ICU 病区不存在");
        }
        // 目标 ICU 床必须空闲（本人当前床位除外，供 ICU 内换床）
        if (!Objects.equals(BedStatusEnum.FREE.getCode(), bed.getBedStatus())
                && !Objects.equals(bed.getPatientId(), admission.getPatientId())) {
            throw new BusinessException("ICU 床位「" + bed.getBedNo() + "」当前不可用（"
                    + BedStatusEnum.getLabelOrUnknown(bed.getBedStatus()) + "）");
        }
        LocalDateTime effective = inTime == null ? TimeUtil.nowSeconds() : inTime;
        // 已在 ICU 病区（同科室换床）：只挪床，不产生转科轨迹
        if (Objects.equals(admission.getDeptId(), ward.getDeptId())) {
            if (!Objects.equals(admission.getBedId(), bed.getBedId())) {
                occupyBed(bed, admission.getPatientId(), bed.getWardId());
                releaseBed(admission.getBedId());
                admission.setWardId(bed.getWardId());
                admission.setBedId(bed.getBedId());
                bizAdmissionMapper.updateById(admission);
            }
            return;
        }
        if (bizInpatientTransferMapper.countPendingByAdmission(admissionId) > 0) {
            throw new BusinessException("该患者有一条「待接收」的转科申请，请先在转科管理中取消或接收后再办理 ICU 入科");
        }
        BizInpatientTransfer entity = buildDirectTransfer(admission, bed, ward, TransferTypeEnum.TO_ICU.getCode(),
                effective, reason, remark, operatorUser);
        bizInpatientTransferMapper.insert(entity);
        completeTransfer(entity, admission, bed, remark, effective, operatorUser, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void exitIcu(Long admissionId, Long toBedId, LocalDateTime outTime, String reason, String remark) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizAdmission admission = bizAdmissionMapper.selectById(admissionId);
        if (admission == null) {
            throw new BusinessException("入院记录不存在");
        }
        if (!Objects.equals(AdmitStatusEnum.IN_HOSPITAL.getCode(), admission.getAdmitStatus())) {
            throw new BusinessException("患者已出院，不能办理 ICU 出科转科");
        }
        SysBed toBed = sysBedMapper.selectById(toBedId);
        if (toBed == null) {
            throw new BusinessException("转入床位不存在");
        }
        if (BedTypeEnum.ICU.getCode().equals(toBed.getBedType())) {
            throw new BusinessException("ICU 转出去向不能选择 ICU 床位（ICU 内换床不走出科）");
        }
        checkTargetBed(toBed, toBed.getDeptId(), toBed.getWardId());
        WardVO toWard = sysBedMapper.selectWardById(toBed.getWardId());
        if (toWard == null) {
            throw new BusinessException("转入病区不存在");
        }
        if (bizInpatientTransferMapper.countPendingByAdmission(admissionId) > 0) {
            throw new BusinessException("该患者有一条「待接收」的转科申请，请先在转科管理中取消或接收");
        }
        LocalDateTime effective = outTime == null ? TimeUtil.nowSeconds() : outTime;
        BizInpatientTransfer entity = buildDirectTransfer(admission, toBed, toWard, TransferTypeEnum.FROM_ICU.getCode(),
                effective, reason, remark, operatorUser);
        bizInpatientTransferMapper.insert(entity);
        completeTransfer(entity, admission, toBed, remark, effective, operatorUser, false);
    }

    /**
     * 构造一条「即时生效」的转科单（ICU 入科/出科由操作者一步完成，不落待接收）。
     */
    private BizInpatientTransfer buildDirectTransfer(BizAdmission admission, SysBed toBed, WardVO toWard,
                                                     int type, LocalDateTime effectiveTime, String reason,
                                                     String remark, CurrentUser operatorUser) {
        PatientMasterVO patient = patientFacadeService.getPatient(admission.getPatientId());
        if (patient == null) {
            throw new BusinessException("患者不存在");
        }
        BizInpatientTransfer entity = new BizInpatientTransfer();
        entity.setTransferNo(nextTransferNo());
        entity.setAdmissionId(admission.getAdmissionId());
        entity.setAdmissionNo(admission.getAdmissionNo());
        entity.setPatientId(admission.getPatientId());
        entity.setPatientName(patient.getPatientName());
        entity.setFromDeptId(admission.getDeptId());
        entity.setFromDeptName(deptNameOf(admission.getDeptId()));
        entity.setFromWardId(admission.getWardId());
        entity.setFromWardName(wardNameOf(admission.getWardId()));
        entity.setFromBedId(admission.getBedId());
        entity.setFromBedNo(bedNoOf(admission.getBedId()));
        entity.setToDeptId(toWard.getDeptId());
        entity.setToDeptName(toWard.getDeptName());
        entity.setToWardId(toWard.getWardId());
        entity.setToWardName(toWard.getWardName());
        entity.setToBedId(toBed.getBedId());
        entity.setToBedNo(toBed.getBedNo());
        entity.setTransferType(type);
        entity.setTransferReason(TextUtil.cut(reason, TRANSFER_TEXT_MAX_LEN));
        entity.setHospitalDays(calcHospitalDays(admission.getAdmitTime(), effectiveTime));
        entity.setStopOrdersCount(0);
        entity.setApplyDoctorId(operatorUser.getEmployeeId());
        entity.setApplyDoctorName(operatorUser.getRealName());
        entity.setApplyTime(effectiveTime);
        entity.setTransferStatus(TransferStatusEnum.PENDING.getCode());
        if (TextUtil.hasText(remark)) {
            entity.setRemark(TextUtil.cut(remark, TRANSFER_TEXT_MAX_LEN));
        }
        return entity;
    }

    // 取消

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(InpatientTransferCancelDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizInpatientTransfer entity = bizInpatientTransferMapper.selectById(dto.getTransferId());
        if (entity == null) {
            throw new BusinessException("转科记录不存在");
        }
        assertTransferAccessible(entity);
        if (!Objects.equals(TransferStatusEnum.PENDING.getCode(), entity.getTransferStatus())) {
            throw new BusinessException("该转科申请当前状态为「"
                    + TransferStatusEnum.getLabelOrUnknown(entity.getTransferStatus())
                    + "」，只有「待接收」可以取消；已接收的转科要转回去，请再发起一次转科");
        }
        entity.setTransferStatus(TransferStatusEnum.CANCELLED.getCode());
        entity.setCancelReason(TextUtil.cut(dto.getCancelReason(), TRANSFER_TEXT_MAX_LEN));
        bizInpatientTransferMapper.updateById(entity);

        log.info("转科申请已取消 transferNo={} 原因={} 操作人={}",
                entity.getTransferNo(), dto.getCancelReason(), operatorUser.getRealName());
    }

    // 内部：医嘱处置

    /**
     * 接收时的医嘱处置：停掉原科室「已校对 / 执行中」的长期医嘱。
     *
     * <p>返回一段**人话描述**，直接进医嘱备注：
     * 停了几条写几条；停不掉的（「待校对」，按六条铁律只能由原科室医生作废）逐条列出医嘱号。
     * 医嘱一条都没有时也写明"无需处置"，避免把"没有医嘱"和"忘了处置"混成一个空白。
     */
    private String settleLongOrders(BizInpatientTransfer entity) {
        String reason = "转科：" + entity.getFromDeptName() + " → " + entity.getToDeptName();
        int affected = inpatientOrderService.stopLongOrders(entity.getAdmissionId(), reason);

        // 再查一次：仍有「待校对」的长期医嘱就是没处置掉的（stop 刻意不碰它们）
        List<BizInpatientOrder> left = bizInpatientOrderMapper.selectList(new LambdaQueryWrapper<BizInpatientOrder>()
                .eq(BizInpatientOrder::getAdmissionId, entity.getAdmissionId())
                .eq(BizInpatientOrder::getOrderType, OrderTypeEnum.LONG.getCode())
                .in(BizInpatientOrder::getOrderStatus, InpatientOrderStatusEnum.PENDING_VERIFY.getCode(), InpatientOrderStatusEnum.VERIFIED.getCode(), InpatientOrderStatusEnum.EXECUTING.getCode())
                .orderByAsc(BizInpatientOrder::getOrderNo));

        StringBuilder sb = new StringBuilder();
        if (affected == 0 && left.isEmpty()) {
            return "本次转科无长期医嘱需要处置（临时医嘱不受转科影响）";
        }
        sb.append("已随转科停止长期医嘱 ").append(affected).append(" 条");
        if (!left.isEmpty()) {
            sb.append("；仍有 ").append(left.size()).append(" 条长期医嘱未停（状态：");
            sb.append(left.stream()
                    .map(o -> o.getOrderNo() + "/" + InpatientOrderStatusEnum.getLabelOrUnknown(o.getOrderStatus()))
                    .collect(Collectors.joining("、")));
            sb.append("），需由原科室医生处理");
        }
        // 超列宽兜底：直接截断，绝不因 Data too long 让转科接收整个事务炸掉
        return TextUtil.cut(sb.toString(), ORDER_REMARK_MAX_LEN);
    }

    /**
     * 从 order_remark 文案里取回"已停止 N 条"的 N —— 只解析自己写的那一种句式，取不到就当 0
     */
    private int countStoppedFromRemark(String remark) {
        if (!TextUtil.hasText(remark)) {
            return 0;
        }
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("已随转科停止长期医嘱 (\\d+) 条").matcher(remark);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    // 内部：床位

    /**
     * 目标床位校验：必须空闲，且确实属于目标科室与目标病区
     */
    private void checkTargetBed(SysBed bed, Long toDeptId, Long toWardId) {
        if (!Objects.equals(BedStatusEnum.FREE.getCode(), bed.getBedStatus())) {
            throw new BusinessException("转入床位「" + bed.getBedNo() + "」当前不可用（"
                    + BedStatusEnum.getLabelOrUnknown(bed.getBedStatus()) + "）");
        }
        if (!Objects.equals(bed.getDeptId(), toDeptId)) {
            throw new BusinessException("转入床位「" + bed.getBedNo() + "」不属于目标科室");
        }
        if (!Objects.equals(bed.getWardId(), toWardId)) {
            throw new BusinessException("转入床位「" + bed.getBedNo() + "」不属于目标病区");
        }
    }

    /**
     * 床位占用：状态置占用 + 记患者 + 同步病区冗余计数。
     * <p>与 {@code InpatientServiceImpl} 的同名方法同源（都以床位为准，
     * 病区.occupied_beds 只是冗余展示字段）—— 改一处必须两处一起改。
     */
    private void occupyBed(SysBed bed, Long patientId, Long wardId) {
        sysBedMapper.update(null, new LambdaUpdateWrapper<SysBed>()
                .eq(SysBed::getBedId, bed.getBedId())
                .set(SysBed::getBedStatus, BedStatusEnum.OCCUPIED.getCode())
                .set(SysBed::getPatientId, patientId)
                .set(SysBed::getUpdateTime, LocalDateTime.now()));
        sysBedMapper.syncWardOccupied(wardId);
    }

    /**
     * 床位释放：状态置空闲 + 清患者。
     * <p>必须用 UpdateWrapper 显式 {@code set(patientId, null)} —— {@code updateById} 的
     * NOT_NULL 策略会跳过 null 字段，导致患者一直挂在床位上（脏占用）。
     */
    private void releaseBed(Long bedId) {
        if (bedId == null) {
            return;
        }
        SysBed bed = sysBedMapper.selectById(bedId);
        if (bed == null) {
            return;
        }
        sysBedMapper.update(null, new LambdaUpdateWrapper<SysBed>()
                .eq(SysBed::getBedId, bedId)
                .set(SysBed::getBedStatus, BedStatusEnum.FREE.getCode())
                .set(SysBed::getPatientId, null)
                .set(SysBed::getUpdateTime, LocalDateTime.now()));
        sysBedMapper.syncWardOccupied(bed.getWardId());
    }

    // 内部：病案首页

    /**
     * 病案首页同步：{@code dept_id/dept_name/ward/bed_no} 是**出院科别**，随转科走；
     * 若首页还没填过入院科别（历史数据），这次一并补上。
     *
     * <p>已提交 / 已归档的首页**不动**（那是正式文书，改了没有留痕），
     * 但要把这件事写进转科单备注 —— 悄悄不更新最危险：出院科别会永远停在入院科室。
     */
    private String syncSummary(BizInpatientTransfer entity, BizAdmission admission, SysBed newBed) {
        BizInpatientSummary summary = bizInpatientSummaryMapper.selectOne(new LambdaQueryWrapper<BizInpatientSummary>()
                .eq(BizInpatientSummary::getAdmissionId, admission.getAdmissionId()));
        if (summary == null) {
            return null;
        }
        if (!Objects.equals(SummaryStatusEnum.DRAFT.getCode(), summary.getSummaryStatus())) {
            log.warn("病案首页非草稿（状态={}），未随转科更新出院科别 admissionId={}",
                    summary.getSummaryStatus(), admission.getAdmissionId());
            return "病案首页状态为「" + (summary.getSummaryStatus() != null && summary.getSummaryStatus() == 2 ? "已提交" : "已归档")
                    + "」，未随转科更新出院科别，请病案室按转科轨迹核对";
        }
        if (summary.getAdmitDeptId() == null) {
            // 先取旧值（此时 dept 还是入院科室）再覆盖，顺序反了就把入院科别写成了出院科别
            summary.setAdmitDeptId(summary.getDeptId());
            summary.setAdmitDeptName(summary.getDeptName());
        }
        summary.setDeptId(entity.getToDeptId());
        summary.setDeptName(entity.getToDeptName());
        summary.setWardId(entity.getToWardId());
        summary.setWardName(entity.getToWardName());
        summary.setBedNo(entity.getToBedNo());
        bizInpatientSummaryMapper.updateById(summary);
        return null;
    }

    // 内部：回写转科记录病历

    /**
     * 把这次转科回写成一份住院病历文书（record_type=10 转科记录，状态直接「已提交」）。
     *
     * <p>病历正文自洽：只翻病历就能读懂"从哪来、到哪去、医嘱怎么处置的"，
     * 不必回头查转科表。签名医生 = 接收医生（谁接手谁负责）。
     */
    private BizInpatientRecord writeBackRecord(BizInpatientTransfer entity, PatientMasterVO patient,
                                               String orderRemark, LocalDateTime now) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizInpatientRecord record = new BizInpatientRecord();
        record.setRecordNo(nextRecordNo());
        record.setAdmissionId(entity.getAdmissionId());
        record.setPatientId(entity.getPatientId());
        record.setPatientNo(patient.getPatientNo());
        record.setPatientName(patient.getPatientName());
        record.setGender(patient.getGender());
        record.setAge(patient.getAge());
        record.setAgeUnit(1);
        // 转科记录属于**转入科室**的文书（记录的是转科完成那一刻患者所在科室）
        record.setDeptId(entity.getToDeptId());
        record.setDeptName(entity.getToDeptName());
        record.setWardId(entity.getToWardId());
        record.setWardName(entity.getToWardName());
        record.setBedNo(entity.getToBedNo());
        record.setRecordType(InpatientRecordTypeEnum.TRANSFER.getCode());
        record.setRecordTitle(TextUtil.cut(entity.getFromDeptName() + " → " + entity.getToDeptName() + " 转科记录", 200));
        record.setRecordTime(now);

        StringBuilder body = new StringBuilder();
        body.append("转出：").append(TextUtil.blankToDefault(entity.getFromDeptName(), "—"))
                .append(" ").append(TextUtil.blankToDefault(entity.getFromWardName(), "—"))
                .append(" ").append(TextUtil.blankToDefault(entity.getFromBedNo(), "—")).append("床\n");
        body.append("转入：").append(TextUtil.blankToDefault(entity.getToDeptName(), "—"))
                .append(" ").append(TextUtil.blankToDefault(entity.getToWardName(), "—"))
                .append(" ").append(TextUtil.blankToDefault(entity.getToBedNo(), "—")).append("床\n");
        body.append("转科类型：").append(TransferTypeEnum.getLabel(entity.getTransferType()))
                .append("；发起时已住院 ").append(entity.getHospitalDays() == null ? "—" : entity.getHospitalDays()).append(" 天\n");
        body.append("医嘱处置：").append(TextUtil.blankToDefault(orderRemark, "—"));
        record.setCourseNote(body.toString());
        // 转科原因写在 remark（结构化要素清单取的也是这一列，与会诊记录同口径）
        record.setRemark(TextUtil.cut("系统回写：转科单号 " + entity.getTransferNo()
                + "，转科原因：" + entity.getTransferReason(), TRANSFER_TEXT_MAX_LEN));
        record.setRecordStatus(RecordStatusEnum.SUBMITTED.getCode());
        record.setDoctorId(entity.getReceiveDoctorId() != null ? entity.getReceiveDoctorId() : operatorUser.getEmployeeId());
        record.setDoctorName(entity.getReceiveDoctorName() != null ? entity.getReceiveDoctorName() : operatorUser.getRealName());
        record.setSubmitTime(now);
        bizInpatientRecordMapper.insert(record);
        return record;
    }

    // 内部：编号 / 时间 / 用户

    private String nextTransferNo() {
        return redisSequenceService.generateTransferNo();
    }

    private String nextRecordNo() {
        return redisSequenceService.generateInpatientRecordNo();
    }

    private int calcHospitalDays(LocalDateTime admitTime, LocalDateTime end) {
        if (admitTime == null) {
            return 0;
        }
        long days = java.time.temporal.ChronoUnit.DAYS
                .between(admitTime.toLocalDate(), end.toLocalDate());
        return days < 1 ? 1 : (int) days;
    }

    // 内部：名称 / 组装

    private String deptNameOf(Long deptId) {
        if (deptId == null) {
            return "未知科室";
        }
        String name = bizInpatientTransferMapper.selectDeptName(deptId);
        return TextUtil.hasText(name) ? name : "未知科室(ID=" + deptId + ")";
    }

    private String wardNameOf(Long wardId) {
        if (wardId == null) {
            return null;
        }
        WardVO ward = sysBedMapper.selectWardById(wardId);
        return ward == null ? null : ward.getWardName();
    }

    private String bedNoOf(Long bedId) {
        if (bedId == null) {
            return null;
        }
        SysBed bed = sysBedMapper.selectById(bedId);
        return bed == null ? null : bed.getBedNo();
    }

    private Map<Long, String> loadRecordNos(List<BizInpatientTransfer> list) {
        Set<Long> ids = list.stream()
                .map(BizInpatientTransfer::getRecordId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(HashSet::new));
        if (ids.isEmpty()) {
            // 注意：绝不能用 Map.of() —— ImmutableCollections.MapN.get(null) 会 requireNonNull 抛 NPE。
            // 调用方按主键取值，主键本身可能就是 null（如待接收/已取消的转科还没有回写病历，record_id 为 null）。
            return Collections.emptyMap();
        }
        List<BizInpatientRecord> records = bizInpatientRecordMapper.selectBatchIds(ids);
        Map<Long, String> map = new LinkedHashMap<>();
        for (BizInpatientRecord r : records) {
            map.put(r.getId(), r.getRecordNo());
        }
        return map;
    }

    private Map<Long, Integer> loadAdmitStatus(List<BizInpatientTransfer> list) {
        Set<Long> ids = list.stream()
                .map(BizInpatientTransfer::getAdmissionId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(HashSet::new));
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        List<BizAdmission> admissions = bizAdmissionMapper.selectBatchIds(ids);
        Map<Long, Integer> map = new LinkedHashMap<>();
        for (BizAdmission a : admissions) {
            map.put(a.getAdmissionId(), a.getAdmitStatus() == null ? 0 : a.getAdmitStatus());
        }
        return map;
    }

    private InpatientTransferVO toVO(BizInpatientTransfer e, String recordNo, Integer admitStatus) {
        InpatientTransferVO vo = new InpatientTransferVO();
        BeanUtils.copyProperties(e, vo);
        vo.setTransferTypeText(TransferTypeEnum.getLabel(e.getTransferType()));
        vo.setTransferStatusText(TransferStatusEnum.getLabel(e.getTransferStatus()));
        vo.setRecordNo(recordNo);

        boolean pending = Objects.equals(TransferStatusEnum.PENDING.getCode(), e.getTransferStatus());
        if (e.getApplyTime() != null) {
            LocalDateTime end = e.getReceiveTime() != null ? e.getReceiveTime() : LocalDateTime.now();
            long minutes = Math.max(0, Duration.between(e.getApplyTime(), end).toMinutes());
            vo.setWaitingMinutes(minutes);
            vo.setWaitText(pending ? "已等待 " + minutes + " 分钟" : "耗时 " + minutes + " 分钟");
        }
        // 按钮可用性由后端给：待接收且该次住院仍在院（已出院的转科只能取消，接收会直接被拒）
        vo.setCanAccept(pending && Objects.equals(AdmitStatusEnum.IN_HOSPITAL.getCode(), admitStatus));
        vo.setCanCancel(pending);
        return vo;
    }

    private String appendNote(String original, String note) {
        if (!TextUtil.hasText(note)) {
            return original;
        }
        return TextUtil.hasText(original) ? original + "；" + note : note;
    }

    // 数据权限

    /** 转科单双方（转出/转入科室）任一在授权范围内即可见/可操作 */
    private void assertTransferAccessible(BizInpatientTransfer entity) {
        if (!deptScopeService.canAccessDept(entity.getFromDeptId())
                && !deptScopeService.canAccessDept(entity.getToDeptId())) {
            throw new BusinessException("该数据所属科室不在当前岗位的数据范围内");
        }
    }

    private List<BizInpatientTransfer> filterTransferScope(List<BizInpatientTransfer> list) {
        if (deptScopeService.allowedDeptIds() == null) {
            return list;
        }
        return list.stream()
                .filter(e -> deptScopeService.canAccessDept(e.getFromDeptId())
                        || deptScopeService.canAccessDept(e.getToDeptId()))
                .collect(Collectors.toList());
    }

}
