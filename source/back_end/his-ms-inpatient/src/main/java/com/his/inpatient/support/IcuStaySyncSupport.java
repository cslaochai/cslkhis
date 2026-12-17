package com.his.inpatient.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.his.common.enums.BedStatusEnum;
import com.his.common.enums.IcuStayStatusEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.inpatient.entity.BizAdmission;
import com.his.inpatient.entity.BizIcuStay;
import com.his.inpatient.entity.SysBed;
import com.his.inpatient.mapper.BizIcuStayMapper;
import com.his.inpatient.mapper.SysBedMapper;
import com.his.spi.service.PatientFacadeService;
import com.his.spi.service.RedisSequenceService;
import com.his.spi.vo.PatientMasterVO;
import com.his.spi.vo.WardVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * ICU 在科记录与住院主链路的共享写入点。
 *
 * <p>ICU 入出科（{@code IcuServiceImpl}）与住院转科接收（{@code InpatientTransferServiceImpl}）
 * 都会改变患者「是否在 ICU 在科」以及 ICU 床位的占用，写入规则只在这里实现一份：
 * 一次住院同时仅一条在科记录（status=1），床位占用以 sys_bed 为准并同步病区冗余计数。
 * 本类只依赖 Mapper 与基础端口，不反向注入任何编排 Service，避免 Bean 循环。
 */
@Component
@RequiredArgsConstructor
public class IcuStaySyncSupport {

    private static final int DIAG_MAX = 255;
    private static final int REASON_MAX = 200;
    private static final int REMARK_MAX = 250;

    private final BizIcuStayMapper bizIcuStayMapper;
    private final SysBedMapper sysBedMapper;
    private final PatientFacadeService patientFacadeService;
    private final RedisSequenceService redisSequenceService;

    /**
     * 该次住院当前在科的 ICU 记录（没有返回 null）
     */
    public BizIcuStay findActive(Long admissionId) {
        if (admissionId == null) {
            return null;
        }
        return bizIcuStayMapper.selectOne(new LambdaQueryWrapper<BizIcuStay>()
                .eq(BizIcuStay::getAdmissionId, admissionId)
                .eq(BizIcuStay::getStatus, IcuStayStatusEnum.IN.getCode())
                .orderByDesc(BizIcuStay::getId)
                .last("LIMIT 1"));
    }

    /**
     * 新建在科记录（同一次住院已有在科记录时幂等返回，不重复插）。
     *
     * @param admission   入院记录（取 patient_id）
     * @param icuBed      ICU 床位（取 bed_id/ward_id/bed_no）
     * @param fromDeptId  入科前所在科室（转出科室快照）
     * @param fromDeptName 入科前所在科室名
     */
    public BizIcuStay openStay(BizAdmission admission, SysBed icuBed, Long fromDeptId, String fromDeptName,
                               LocalDateTime inTime, Integer careLevel, Integer inGcs, String inDiag, String remark,
                               String inBy) {
        BizIcuStay active = findActive(admission.getAdmissionId());
        if (active != null) {
            return active;
        }
        PatientMasterVO patient = patientFacadeService.getPatient(admission.getPatientId());
        if (patient == null) {
            throw new BusinessException("患者不存在，无法登记 ICU 在科记录");
        }
        WardVO ward = icuBed.getWardId() == null ? null : sysBedMapper.selectWardById(icuBed.getWardId());
        BizIcuStay stay = new BizIcuStay();
        stay.setStayNo(redisSequenceService.generateIcuStayNo());
        stay.setAdmissionId(admission.getAdmissionId());
        stay.setPatientId(admission.getPatientId());
        stay.setPatientNo(patient.getPatientNo());
        stay.setPatientName(patient.getPatientName());
        stay.setFromDeptId(fromDeptId);
        stay.setFromDeptName(fromDeptName);
        stay.setWardId(icuBed.getWardId());
        stay.setWardName(ward == null ? null : ward.getWardName());
        stay.setBedId(icuBed.getBedId());
        stay.setBedNo(icuBed.getBedNo());
        stay.setCareLevel(careLevel == null ? 1 : careLevel);
        stay.setInTime(inTime == null ? LocalDateTime.now() : inTime);
        stay.setInDiag(TextUtil.cutToNull(inDiag, DIAG_MAX));
        stay.setInGcs(inGcs);
        stay.setRemark(TextUtil.cutToNull(remark, REMARK_MAX * 2));
        stay.setInBy(TextUtil.cutToNull(inBy, 64));
        stay.setStatus(IcuStayStatusEnum.IN.getCode());
        stay.setMonitorCount(0);
        if (bizIcuStayMapper.insert(stay) <= 0) {
            throw new BusinessException("ICU 在科记录写入失败");
        }
        return stay;
    }

    /**
     * 关闭在科记录（出科登记终态：status=2 + 去向/时间/转归）
     */
    public void closeStay(BizIcuStay stay, Integer outDest, LocalDateTime outTime, String outReason,
                          Integer outGcs, String outBy) {
        stay.setStatus(IcuStayStatusEnum.OUT.getCode());
        stay.setOutTime(outTime == null ? LocalDateTime.now() : outTime);
        stay.setOutDest(outDest);
        stay.setOutReason(TextUtil.cutToNull(outReason, REASON_MAX));
        stay.setOutGcs(outGcs);
        stay.setOutBy(TextUtil.cutToNull(outBy, 64));
        if (bizIcuStayMapper.updateById(stay) <= 0) {
            throw new BusinessException("出科登记失败");
        }
    }

    /**
     * 占床：状态置占用 + 记患者 + 同步病区冗余计数（与 InpatientServiceImpl/InpatientTransferServiceImpl 同口径）
     */
    public void occupyBed(SysBed bed, Long patientId) {
        if (bed == null) {
            return;
        }
        sysBedMapper.update(null, new LambdaUpdateWrapper<SysBed>()
                .eq(SysBed::getBedId, bed.getBedId())
                .set(SysBed::getBedStatus, BedStatusEnum.OCCUPIED.getCode())
                .set(SysBed::getPatientId, patientId)
                .set(SysBed::getUpdateTime, LocalDateTime.now()));
        sysBedMapper.syncWardOccupied(bed.getWardId());
    }

    /**
     * 放床：状态置空闲 + 清患者（必须显式 set null，updateById 的 NOT_NULL 策略会跳过 null）
     */
    public void releaseBed(Long bedId) {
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
}