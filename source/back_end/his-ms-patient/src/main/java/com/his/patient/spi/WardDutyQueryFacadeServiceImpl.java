package com.his.patient.spi;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.his.common.enums.AttendingRelationStatusEnum;
import com.his.common.enums.AttendingRelationTypeEnum;
import com.his.patient.entity.BizAttendingRelation;
import com.his.patient.entity.BizChargeNurseRelation;
import com.his.patient.mapper.BizAttendingRelationMapper;
import com.his.patient.mapper.BizChargeNurseRelationMapper;
import com.his.spi.service.WardDutyQueryFacadeService;
import com.his.spi.vo.WardPatientDutyVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 病区责任归属取数端口实现（叶子：只注入本模块两张关系表 mapper，不注入编排 Service）。
 */
@Service
@RequiredArgsConstructor
public class WardDutyQueryFacadeServiceImpl implements WardDutyQueryFacadeService {

    private final BizAttendingRelationMapper bizAttendingRelationMapper;
    private final BizChargeNurseRelationMapper bizChargeNurseRelationMapper;

    @Override
    public List<WardPatientDutyVO> currentDutyByWard(Long wardId) {
        if (wardId == null || wardId == 0L) {
            return new ArrayList<>();
        }
        Map<Long, WardPatientDutyVO> byPatient = new LinkedHashMap<>();

        // 医师线：主管优先、主诊组长其次（按类型排序后再去重，保证门牌上第一顺位是主管）
        List<BizAttendingRelation> doctors = bizAttendingRelationMapper.selectList(
                new LambdaQueryWrapper<BizAttendingRelation>()
                        .eq(BizAttendingRelation::getWardId, wardId)
                        .eq(BizAttendingRelation::getStatus, AttendingRelationStatusEnum.ACTIVE.getCode())
                        .in(BizAttendingRelation::getRelationType,
                                AttendingRelationTypeEnum.ATTENDING.getCode(),
                                AttendingRelationTypeEnum.GROUP_LEADER.getCode())
                        .orderByAsc(BizAttendingRelation::getRelationType)
                        .orderByAsc(BizAttendingRelation::getId));
        for (BizAttendingRelation row : doctors) {
            if (row.getPatientId() == null || row.getEmployeeName() == null) {
                continue;
            }
            WardPatientDutyVO vo = byPatient.computeIfAbsent(row.getPatientId(), k -> newVo(k));
            addName(vo.getDoctorNames(), row.getEmployeeName());
        }

        // 护理线：责任护士（relation_type=1）
        List<BizChargeNurseRelation> nurses = bizChargeNurseRelationMapper.selectList(
                new LambdaQueryWrapper<BizChargeNurseRelation>()
                        .eq(BizChargeNurseRelation::getWardId, wardId)
                        .eq(BizChargeNurseRelation::getStatus, AttendingRelationStatusEnum.ACTIVE.getCode())
                        .orderByAsc(BizChargeNurseRelation::getId));
        for (BizChargeNurseRelation row : nurses) {
            if (row.getPatientId() == null || row.getNurseName() == null) {
                continue;
            }
            WardPatientDutyVO vo = byPatient.computeIfAbsent(row.getPatientId(), k -> newVo(k));
            addName(vo.getNurseNames(), row.getNurseName());
        }
        return new ArrayList<>(byPatient.values());
    }

    @Override
    public Set<Long> listActiveDoctorIds(Long admissionId) {
        if (admissionId == null || admissionId == 0L) {
            return Set.of();
        }
        return bizAttendingRelationMapper.selectList(activeDoctorQuery()
                        .eq(BizAttendingRelation::getAdmissionId, admissionId))
                .stream()
                .map(BizAttendingRelation::getEmployeeId)
                .filter(id -> id != null && id != 0L)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    @Override
    public List<Long> listActiveAdmissionIdsByDoctor(Long employeeId) {
        if (employeeId == null || employeeId == 0L) {
            return List.of();
        }
        return bizAttendingRelationMapper.selectList(activeDoctorQuery()
                        .eq(BizAttendingRelation::getEmployeeId, employeeId))
                .stream()
                .map(BizAttendingRelation::getAdmissionId)
                .filter(id -> id != null && id != 0L)
                .distinct()
                .toList();
    }

    @Override
    public Map<Long, Set<Long>> mapActiveDoctorIds(Collection<Long> admissionIds) {
        if (admissionIds == null || admissionIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Set<Long>> result = new LinkedHashMap<>();
        bizAttendingRelationMapper.selectList(activeDoctorQuery()
                        .in(BizAttendingRelation::getAdmissionId, admissionIds))
                .forEach(row -> {
                    if (row.getAdmissionId() == null || row.getEmployeeId() == null) {
                        return;
                    }
                    result.computeIfAbsent(row.getAdmissionId(), k -> new LinkedHashSet<>())
                            .add(row.getEmployeeId());
                });
        return result;
    }

    private LambdaQueryWrapper<BizAttendingRelation> activeDoctorQuery() {
        return new LambdaQueryWrapper<BizAttendingRelation>()
                .eq(BizAttendingRelation::getStatus, AttendingRelationStatusEnum.ACTIVE.getCode())
                .in(BizAttendingRelation::getRelationType,
                        AttendingRelationTypeEnum.ATTENDING.getCode(),
                        AttendingRelationTypeEnum.GROUP_LEADER.getCode(),
                        AttendingRelationTypeEnum.ASSIST.getCode());
    }

    private WardPatientDutyVO newVo(Long patientId) {
        WardPatientDutyVO vo = new WardPatientDutyVO();
        vo.setPatientId(patientId);
        return vo;
    }

    /**
     * 去重追加：同一人既是主管又是组长、或白班夜班同一个人时，门牌只印一次
     */
    private void addName(List<String> target, String name) {
        Set<String> unique = new LinkedHashSet<>(target);
        if (unique.add(name)) {
            target.clear();
            target.addAll(unique);
        }
    }
}
