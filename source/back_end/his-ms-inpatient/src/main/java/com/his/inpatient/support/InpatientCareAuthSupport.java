package com.his.inpatient.support;

import com.his.common.constant.InpatientOpsRoleConst;
import com.his.common.entity.CurrentUser;
import com.his.common.exception.BusinessException;
import com.his.common.utils.UserUtils;
import com.his.inpatient.entity.BizAdmission;
import com.his.inpatient.vo.InpatientVO;
import com.his.spi.service.WardDutyQueryFacadeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 住院患者医疗组归属判断。
 *
 * <p>真实住院医嘱权限不是“同科室医师都能改”：主管 / 主诊组长 / 协作医师在本组内处理医嘱，
 * 科主任可处理本科室患者；护士只校对执行，不取得医嘱写权。值班与代管授权后续应走显式授权表，
 * 不能用“同科室”隐式放大。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InpatientCareAuthSupport {

    private final WardDutyQueryFacadeService wardDutyQueryFacadeService;

    /**
     * 医嘱新增、修改、停止、作废的统一归属闸。
     */
    public void assertOrderWritable(BizAdmission admission) {
        CurrentUser user = UserUtils.getCurrentUser();
        if (user == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        if (InpatientOpsRoleConst.CHIEF_DOCTOR.equals(user.getCurrentRole())) {
            return;
        }
        Long employeeId = user.getEmployeeId();
        if (employeeId == null) {
            throw new BusinessException(403, "当前账号未绑定员工，不能处理住院医嘱");
        }

        Long admissionId = admission.getAdmissionId();
        Set<Long> teamDoctors = wardDutyQueryFacadeService.listActiveDoctorIds(admissionId);
        if (teamDoctors.contains(employeeId)) {
            return;
        }

        Long admitDoctorId = admission.getAdmitDoctorId();
        if (admitDoctorId != null && admitDoctorId != 0L
                && Objects.equals(admitDoctorId, employeeId)) {
            return;
        }

        // 历史住院数据可能既没有管床关系，也没有入院医生快照。与出院归属同口径：
        // 不把演示/迁移老数据一次性锁死，但留 warn 便于补绑关系。
        if (teamDoctors.isEmpty() && (admitDoctorId == null || admitDoctorId == 0L)) {
            log.warn("[医嘱归属] 住院记录无主管医师与管床团队，按历史数据兼容放行 admissionId={} operator={}",
                    admissionId, employeeId);
            return;
        }

        throw new BusinessException(403, "只能处理本人主管或所在医疗组的在院医嘱");
    }

    /**
     * 列表按钮态批量填充。只用于前端显隐，写操作仍以 {@link #assertOrderWritable} 为准。
     */
    public void fillOrderWritable(List<InpatientVO> records, CurrentUser user) {
        if (records == null || records.isEmpty()) {
            return;
        }
        if (user == null || user.getEmployeeId() == null) {
            records.forEach(item -> item.setWritable(false));
            return;
        }
        if (InpatientOpsRoleConst.CHIEF_DOCTOR.equals(user.getCurrentRole())) {
            records.forEach(item -> item.setWritable(true));
            return;
        }

        List<Long> admissionIds = records.stream()
                .map(InpatientVO::getAdmissionId)
                .filter(Objects::nonNull)
                .toList();
        Map<Long, Set<Long>> teamMap = wardDutyQueryFacadeService.mapActiveDoctorIds(admissionIds);
        Long employeeId = user.getEmployeeId();
        for (InpatientVO vo : records) {
            Set<Long> team = teamMap.getOrDefault(vo.getAdmissionId(), Set.of());
            Long doctorId = vo.getDoctorId();
            boolean legacyUnassigned = team.isEmpty() && (doctorId == null || doctorId == 0L);
            vo.setWritable(legacyUnassigned
                    || team.contains(employeeId)
                    || (doctorId != null && doctorId != 0L && Objects.equals(doctorId, employeeId)));
        }
    }
}
