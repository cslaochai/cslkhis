package com.his.platform.service.impl;

import com.his.platform.mapper.SimRosterMapper;
import com.his.platform.service.SimRosterService;
import com.his.platform.vo.SimClinicRosterVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SimRosterServiceImpl implements SimRosterService {

    private final SimRosterMapper simRosterMapper;

    @Override
    public List<SimClinicRosterVO> clinicRoster() {
        List<SimClinicRosterVO> doctorRows = simRosterMapper.listDoctorClinics();
        Map<Long, String> triageByDept = simRosterMapper.listTriage().stream()
                .collect(Collectors.toMap(SimClinicRosterVO::getDeptId,
                        SimClinicRosterVO::getTriageUsername, (first, second) -> first));

        // 一行一位医生：仿真侧按科室把行收成 clinics（医生×诊室×号源），
        // 早先按科室只留首行，结果每个科永远只有一位医生出诊。
        List<SimClinicRosterVO> result = new ArrayList<>(doctorRows);
        result.forEach(row -> row.setTriageUsername(triageByDept.get(row.getDeptId())));
        return result;
    }
}
