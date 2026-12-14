package com.his.patient.spi;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.his.common.enums.AttendingRelationStatusEnum;
import com.his.common.enums.AttendingRelationTypeEnum;
import com.his.patient.entity.BizAttendingRelation;
import com.his.patient.entity.BizChargeNurseRelation;
import com.his.patient.entity.BizPatient;
import com.his.patient.mapper.BizAttendingRelationMapper;
import com.his.patient.mapper.BizChargeNurseRelationMapper;
import com.his.patient.mapper.BizPatientMapper;
import com.his.spi.dto.AdmissionTeamBindDTO;
import com.his.spi.service.AdmissionTeamBindFacadeService;
import com.his.spi.service.SystemFacadeService;
import com.his.spi.vo.EmployeeBriefVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 住院管床团队自动带出端口实现（叶子：只依赖本模块 mapper 与公共端口，不注入本模块编排 Service）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdmissionTeamBindFacadeServiceImpl implements AdmissionTeamBindFacadeService {

    private final BizAttendingRelationMapper bizAttendingRelationMapper;
    private final BizChargeNurseRelationMapper bizChargeNurseRelationMapper;
    private final BizPatientMapper bizPatientMapper;
    private final SystemFacadeService systemFacadeService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int autoBindTeam(AdmissionTeamBindDTO dto) {
        if (dto == null || dto.getAdmissionId() == null) {
            return 0;
        }
        String patientName = patientNameOf(dto.getPatientId());
        LocalDateTime effective = dto.getEffectiveTime() == null ? LocalDateTime.now() : dto.getEffectiveTime();
        int created = 0;

        // 主管医师：一线负责
        created += bindAttending(dto, AttendingRelationTypeEnum.ATTENDING, dto.getAttendingDoctorId(),
                patientName, effective);
        // 主诊组长：配置层的医疗组主诊医师，与主管同一人时不重复建
        if (dto.getChiefDoctorId() != null && !Objects.equals(dto.getChiefDoctorId(), dto.getAttendingDoctorId())) {
            created += bindAttending(dto, AttendingRelationTypeEnum.GROUP_LEADER, dto.getChiefDoctorId(),
                    patientName, effective);
        }
        // 责任护士
        created += bindNurse(dto, patientName, effective);
        if (created > 0) {
            log.info("[管床自动带出] admissionId={} 新建 {} 条关系（配置层包床）", dto.getAdmissionId(), created);
        }
        return created;
    }

    private int bindAttending(AdmissionTeamBindDTO dto, AttendingRelationTypeEnum type, Long doctorId,
                              String patientName, LocalDateTime effective) {
        if (doctorId == null || doctorId == 0L) {
            return 0;
        }
        // 该角色已有有效关系：人工指定的优先，配置层不覆盖
        Long active = bizAttendingRelationMapper.selectCount(new LambdaQueryWrapper<BizAttendingRelation>()
                .eq(BizAttendingRelation::getAdmissionId, dto.getAdmissionId())
                .eq(BizAttendingRelation::getRelationType, type.getCode())
                .eq(BizAttendingRelation::getStatus, AttendingRelationStatusEnum.ACTIVE.getCode()));
        if (active != null && active > 0) {
            return 0;
        }
        EmployeeBriefVO doctor = systemFacadeService.findEmployee(doctorId);
        if (doctor == null) {
            log.warn("[管床自动带出] 医生不存在，跳过 doctorId={}", doctorId);
            return 0;
        }
        // 唯一键 uk_adm_rel_emp 不含 del_flag：同人同类型的旧行只能复活，不能直接插
        BizAttendingRelation exist = bizAttendingRelationMapper.selectOne(new LambdaQueryWrapper<BizAttendingRelation>()
                .eq(BizAttendingRelation::getAdmissionId, dto.getAdmissionId())
                .eq(BizAttendingRelation::getRelationType, type.getCode())
                .eq(BizAttendingRelation::getEmployeeId, doctorId)
                .last("LIMIT 1"));
        if (exist != null) {
            exist.setStatus(AttendingRelationStatusEnum.ACTIVE.getCode());
            exist.setExpireTime(null);
            exist.setEffectiveTime(effective);
            bizAttendingRelationMapper.updateById(exist);
            return 1;
        }
        BizAttendingRelation rel = new BizAttendingRelation();
        rel.setAdmissionId(dto.getAdmissionId());
        rel.setPatientId(dto.getPatientId());
        rel.setPatientName(patientName);
        rel.setEmployeeId(doctor.getId());
        rel.setEmployeeName(doctor.getEmpName());
        rel.setDeptId(dto.getDeptId() == null ? 0L : dto.getDeptId());
        rel.setDeptName(dto.getDeptName() == null ? "" : dto.getDeptName());
        rel.setWardId(dto.getWardId() == null ? 0L : dto.getWardId());
        rel.setBedId(dto.getBedId() == null ? 0L : dto.getBedId());
        rel.setRelationType(type.getCode());
        rel.setStatus(AttendingRelationStatusEnum.ACTIVE.getCode());
        rel.setEffectiveTime(effective);
        rel.setRemark(dto.getRemark());
        bizAttendingRelationMapper.insert(rel);
        return 1;
    }

    private int bindNurse(AdmissionTeamBindDTO dto, String patientName, LocalDateTime effective) {
        Long nurseId = dto.getChargeNurseId();
        if (nurseId == null || nurseId == 0L) {
            return 0;
        }
        // 责任护士已有有效关系：不覆盖（分班场景下白班/夜班各一条，靠人工或交接维护）
        Long active = bizChargeNurseRelationMapper.selectCount(new LambdaQueryWrapper<BizChargeNurseRelation>()
                .eq(BizChargeNurseRelation::getAdmissionId, dto.getAdmissionId())
                .eq(BizChargeNurseRelation::getStatus, AttendingRelationStatusEnum.ACTIVE.getCode()));
        if (active != null && active > 0) {
            return 0;
        }
        EmployeeBriefVO nurse = systemFacadeService.findEmployee(nurseId);
        if (nurse == null) {
            log.warn("[管床自动带出] 护士不存在，跳过 nurseId={}", nurseId);
            return 0;
        }
        Integer relationType = 1;
        // 唯一键 uk_adm_nurse 不含 del_flag：旧行复活
        BizChargeNurseRelation exist = bizChargeNurseRelationMapper.selectOne(new LambdaQueryWrapper<BizChargeNurseRelation>()
                .eq(BizChargeNurseRelation::getAdmissionId, dto.getAdmissionId())
                .eq(BizChargeNurseRelation::getRelationType, relationType)
                .eq(BizChargeNurseRelation::getNurseId, nurseId)
                .last("LIMIT 1"));
        if (exist != null) {
            exist.setStatus(AttendingRelationStatusEnum.ACTIVE.getCode());
            exist.setExpireTime(null);
            exist.setEffectiveTime(effective);
            bizChargeNurseRelationMapper.updateById(exist);
            return 1;
        }
        BizChargeNurseRelation rel = new BizChargeNurseRelation();
        rel.setAdmissionId(dto.getAdmissionId());
        rel.setPatientId(dto.getPatientId());
        rel.setPatientName(patientName);
        rel.setNurseId(nurse.getId());
        rel.setNurseName(nurse.getEmpName());
        rel.setDeptId(dto.getDeptId() == null ? 0L : dto.getDeptId());
        rel.setDeptName(dto.getDeptName() == null ? "" : dto.getDeptName());
        rel.setWardId(dto.getWardId() == null ? 0L : dto.getWardId());
        rel.setBedId(dto.getBedId() == null ? 0L : dto.getBedId());
        rel.setRelationType(relationType);
        rel.setStatus(AttendingRelationStatusEnum.ACTIVE.getCode());
        rel.setEffectiveTime(effective);
        rel.setRemark(dto.getRemark());
        bizChargeNurseRelationMapper.insert(rel);
        return 1;
    }

    private String patientNameOf(Long patientId) {
        if (patientId == null) {
            return "";
        }
        BizPatient patient = bizPatientMapper.selectById(patientId);
        return patient == null ? "" : patient.getPatientName();
    }
}