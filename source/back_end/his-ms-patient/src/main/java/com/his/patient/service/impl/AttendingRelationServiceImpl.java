package com.his.patient.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.enums.AttendingRelationStatusEnum;
import com.his.common.enums.AttendingRelationTypeEnum;
import com.his.common.enums.StaffTypeEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.DateFormats;
import com.his.common.util.TextUtil;
import com.his.patient.dto.AttendingBindDTO;
import com.his.patient.entity.BizAttendingRelation;
import com.his.patient.entity.BizPatient;
import com.his.patient.mapper.BizAttendingRelationMapper;
import com.his.patient.mapper.BizPatientMapper;
import com.his.patient.service.AttendingRelationService;
import com.his.patient.vo.AttendingRelationVO;
import com.his.spi.service.AdmissionQueryFacadeService;
import com.his.spi.service.DeptScopeService;
import com.his.spi.service.SystemFacadeService;
import com.his.spi.vo.AdmissionActiveBriefVO;
import com.his.spi.vo.DeptBriefVO;
import com.his.spi.vo.EmployeeBriefVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * 住院管床关系服务实现。
 */
@Service
@RequiredArgsConstructor
public class AttendingRelationServiceImpl
        extends ServiceImpl<BizAttendingRelationMapper, BizAttendingRelation> implements AttendingRelationService {

    private final BizPatientMapper bizPatientMapper;
    private final SystemFacadeService systemFacadeService;
    private final AdmissionQueryFacadeService admissionQueryFacadeService;
    private final DeptScopeService deptScopeService;

    @Override
    public List<AttendingRelationVO> listByAdmission(Long admissionId, Integer status) {
        // C-非 web 入参：全仓暂无 Controller 注入本服务（无 web 入口可核），Bean Validation 覆盖不到，保留
        if (admissionId == null) {
            throw new BusinessException("住院登记ID不能为空");
        }
        AdmissionActiveBriefVO admission = admissionQueryFacadeService.findAdmissionBrief(admissionId);
        if (admission != null) {
            deptScopeService.assertDeptAccessible(admission.getDeptId());
        }
        List<BizAttendingRelation> rows = list(new LambdaQueryWrapper<BizAttendingRelation>()
                .eq(BizAttendingRelation::getAdmissionId, admissionId)
                .eq(status != null, BizAttendingRelation::getStatus, status)
                .orderByAsc(BizAttendingRelation::getRelationType)
                .orderByAsc(BizAttendingRelation::getId));
        return toVO(rows);
    }

    @Override
    public List<AttendingRelationVO> listByEmployee(Long employeeId, Integer status) {
        // C-非 web 入参：全仓暂无 Controller 注入本服务（无 web 入口可核），Bean Validation 覆盖不到，保留
        if (employeeId == null) {
            throw new BusinessException("医生ID不能为空");
        }
        List<BizAttendingRelation> rows = list(new LambdaQueryWrapper<BizAttendingRelation>()
                .eq(BizAttendingRelation::getEmployeeId, employeeId)
                .eq(status != null, BizAttendingRelation::getStatus, status)
                .orderByDesc(BizAttendingRelation::getEffectiveTime)
                .orderByAsc(BizAttendingRelation::getId));
        return toVO(rows);
    }

    @Override
    public Long bind(AttendingBindDTO dto) {
        AdmissionActiveBriefVO admission = admissionQueryFacadeService.findAdmissionBrief(dto.getAdmissionId());
        if (admission == null) {
            throw new BusinessException("住院登记不存在或已删除");
        }
        // 已出院的不给改：历史关系是要留作凭证的，改它等于篡改病案
        if (admission.getAdmitStatus() == null || admission.getAdmitStatus() != 1) {
            throw new BusinessException("该住院已结束，不能再建立或转交管床关系");
        }
        deptScopeService.assertDeptAccessible(admission.getDeptId());
        EmployeeBriefVO doctor = systemFacadeService.findEmployee(dto.getEmployeeId());
        if (doctor == null) {
            throw new BusinessException("所选医生不存在或已删除");
        }
        // 必须是医生岗：把护士/收费员/管理员指派成主管医师，页面上能存，出事了追责对象就是错的。
        // 判岗位表（sys_employee_post → sys_role.staff_type），不看 emp_type 档案冗余分类。
        if (!systemFacadeService.hasStaffType(doctor.getId(), StaffTypeEnum.DOCTOR.getCode())) {
            throw new BusinessException("管床关系只能指派给医生（该员工当前没有医生岗位）");
        }

        Integer relationType = dto.getRelationType() == null
                ? AttendingRelationTypeEnum.ATTENDING.getCode() : dto.getRelationType();
        if (AttendingRelationTypeEnum.fromCode(relationType) == null) {
            throw new BusinessException("关系类型取值不合法");
        }
        LocalDateTime effective = parseTime(dto.getEffectiveTime());

        // 幂等：同一人同一类型重复指派不报错，直接把已结束的那条复活（避免撞唯一键）
        BizAttendingRelation exist = getOne(new LambdaQueryWrapper<BizAttendingRelation>()
                .eq(BizAttendingRelation::getAdmissionId, dto.getAdmissionId())
                .eq(BizAttendingRelation::getRelationType, relationType)
                .eq(BizAttendingRelation::getEmployeeId, dto.getEmployeeId())
                .last("LIMIT 1"));
        if (exist != null) {
            exist.setStatus(AttendingRelationStatusEnum.ACTIVE.getCode());
            exist.setExpireTime(null);
            if (effective != null) {
                exist.setEffectiveTime(effective);
            }
            if (TextUtil.hasText(dto.getRemark())) {
                exist.setRemark(dto.getRemark());
            }
            updateById(exist);
            return exist.getId();
        }

        // 转交：主管/主诊组长是「唯一负责」的关系，新的人进来，旧的必须让位 ——
        // 这里置失效而不是删行，谁在什么时候把病人交出去要查得出来。
        if (AttendingRelationTypeEnum.exclusive(relationType)) {
            List<BizAttendingRelation> old = list(new LambdaQueryWrapper<BizAttendingRelation>()
                    .eq(BizAttendingRelation::getAdmissionId, dto.getAdmissionId())
                    .eq(BizAttendingRelation::getRelationType, relationType)
                    .eq(BizAttendingRelation::getStatus, AttendingRelationStatusEnum.ACTIVE.getCode()));
            for (BizAttendingRelation row : old) {
                row.setStatus(AttendingRelationStatusEnum.ENDED.getCode());
                row.setExpireTime(effective == null ? LocalDateTime.now() : effective);
                updateById(row);
            }
        }

        BizAttendingRelation rel = new BizAttendingRelation();
        rel.setAdmissionId(admission.getAdmissionId());
        rel.setPatientId(admission.getPatientId());
        rel.setPatientName(patientNameOf(admission.getPatientId()));
        rel.setEmployeeId(doctor.getId());
        rel.setEmployeeName(doctor.getEmpName());
        rel.setDeptId(admission.getDeptId());
        rel.setDeptName(deptNameOf(admission.getDeptId()));
        rel.setWardId(admission.getWardId() == null ? 0L : admission.getWardId());
        rel.setBedId(admission.getBedId() == null ? 0L : admission.getBedId());
        rel.setRelationType(relationType);
        rel.setStatus(AttendingRelationStatusEnum.ACTIVE.getCode());
        // 生效时间没传就退回入院时间：管床从入院那一刻起算，不是从点「指派」这一刻起算
        rel.setEffectiveTime(effective != null ? effective : admission.getAdmitTime());
        rel.setRemark(dto.getRemark());
        save(rel);
        return rel.getId();
    }

    @Override
    public void endById(Long id) {
        BizAttendingRelation rel = getById(id);
        if (rel == null) {
            throw new BusinessException("管床关系不存在或已删除");
        }
        deptScopeService.assertDeptAccessible(rel.getDeptId());
        if (rel.getStatus() != null && rel.getStatus() == AttendingRelationStatusEnum.ENDED.getCode()) {
            return;
        }
        rel.setStatus(AttendingRelationStatusEnum.ENDED.getCode());
        rel.setExpireTime(LocalDateTime.now());
        updateById(rel);
    }

    @Override
    public void deleteById(Long id) {
        BizAttendingRelation rel = getById(id);
        if (rel == null) {
            throw new BusinessException("管床关系不存在或已删除");
        }
        deptScopeService.assertDeptAccessible(rel.getDeptId());
        // 唯一键不含删除标志 → 物理删（软删的行会继续占着「同一次住院 + 同类型 + 同一医生」的键位）
        baseMapper.purgeById(id);
    }

    private List<AttendingRelationVO> toVO(List<BizAttendingRelation> rows) {
        List<AttendingRelationVO> vos = new ArrayList<>(rows.size());
        for (BizAttendingRelation row : rows) {
            AttendingRelationVO vo = new AttendingRelationVO();
            vo.setId(row.getId());
            vo.setAdmissionId(row.getAdmissionId());
            vo.setPatientId(row.getPatientId());
            vo.setPatientName(row.getPatientName());
            vo.setEmployeeId(row.getEmployeeId());
            vo.setEmployeeName(row.getEmployeeName());
            vo.setDeptId(row.getDeptId());
            vo.setDeptName(row.getDeptName());
            vo.setWardId(row.getWardId());
            vo.setBedId(row.getBedId());
            vo.setRelationType(row.getRelationType());
            vo.setRelationTypeText(AttendingRelationTypeEnum.getLabel(row.getRelationType()));
            vo.setStatus(row.getStatus());
            vo.setStatusText(AttendingRelationStatusEnum.getLabel(row.getStatus()));
            vo.setEffectiveTime(row.getEffectiveTime());
            vo.setExpireTime(row.getExpireTime());
            vo.setRemark(row.getRemark());
            vos.add(vo);
        }
        return vos;
    }

    private String patientNameOf(Long patientId) {
        if (patientId == null) {
            return "";
        }
        BizPatient patient = bizPatientMapper.selectById(patientId);
        return patient == null ? "" : patient.getPatientName();
    }

    private String deptNameOf(Long deptId) {
        if (deptId == null) {
            return "";
        }
        DeptBriefVO dept = systemFacadeService.findDepartment(deptId);
        return dept == null ? "" : dept.getDeptName();
    }

    /**
     * 时间解析：兼容「yyyy-MM-dd HH:mm:ss」与「yyyy-MM-dd HH:mm」，都解析不了才报错
     */
    private LocalDateTime parseTime(String text) {
        if (!TextUtil.hasText(text)) {
            return null;
        }
        String value = text.trim();
        try {
            return LocalDateTime.parse(value, DateFormats.DATETIME);
        } catch (DateTimeParseException ignored) {
            // 落到分钟级再试一次
        }
        try {
            return LocalDateTime.parse(value, DateFormats.DATETIME_MINUTE);
        } catch (DateTimeParseException e) {
            throw new BusinessException("时间格式不正确，应为 yyyy-MM-dd HH:mm:ss 或 yyyy-MM-dd HH:mm");
        }
    }
}
