package com.his.inpatient.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.his.common.enums.DeathCertStatusEnum;
import com.his.common.enums.DeathRegisterStatusEnum;
import com.his.common.enums.YesOrNoEnum;
import com.his.inpatient.entity.BizDeathCertificate;
import com.his.inpatient.entity.BizDeathRegistration;
import com.his.inpatient.entity.BizDischarge;
import com.his.inpatient.mapper.BizDeathCertificateMapper;
import com.his.inpatient.mapper.BizDeathRegistrationMapper;
import com.his.inpatient.mapper.BizDischargeMapper;
import com.his.inpatient.service.PatientDeathStatusService;
import com.his.spi.service.PatientFacadeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 死亡事实 → 患者主索引的唯一换算处：只读本域三张事实表，只写主档一个标志。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PatientDeathStatusServiceImpl implements PatientDeathStatusService {

    private final BizDischargeMapper bizDischargeMapper;
    private final BizDeathCertificateMapper bizDeathCertificateMapper;
    private final BizDeathRegistrationMapper bizDeathRegistrationMapper;
    private final PatientFacadeService patientFacadeService;

    /**
     * 死亡证据：是否存在，以及最早一条证据的时间（可能为空——补录的病历填不出死亡时点）
     */
    private record Evidence(boolean present, LocalDateTime earliest) {
        private static final Evidence NONE = new Evidence(false, null);
    }

    @Override
    public void markDeceased(Long patientId, LocalDateTime deathTime) {
        if (patientId == null) {
            return;
        }
        patientFacadeService.markDeceased(patientId, deathTime);
    }

    @Override
    public void refreshByEvidence(Long patientId) {
        if (patientId == null) {
            return;
        }
        Evidence evidence = collectEvidence(patientId);
        if (!evidence.present()) {
            patientFacadeService.clearDeceased(patientId);
            log.info("[死亡事实] 证据已全部撤销，患者 {} 撤掉死亡标志", patientId);
            return;
        }
        patientFacadeService.markDeceased(patientId, evidence.earliest());
    }

    private Evidence collectEvidence(Long patientId) {
        boolean present = false;
        LocalDateTime earliest = null;

        BizDischarge discharge = bizDischargeMapper.selectOne(new LambdaQueryWrapper<BizDischarge>()
                .eq(BizDischarge::getPatientId, patientId)
                .eq(BizDischarge::getDeathFlag, YesOrNoEnum.YES.getCode())
                .orderByAsc(BizDischarge::getDischargeTime)
                .last("LIMIT 1"));
        if (discharge != null) {
            present = true;
            earliest = discharge.getDischargeTime();
        }

        BizDeathCertificate cert = bizDeathCertificateMapper.selectOne(new LambdaQueryWrapper<BizDeathCertificate>()
                .eq(BizDeathCertificate::getPatientId, patientId)
                .eq(BizDeathCertificate::getCertStatus, DeathCertStatusEnum.ISSUED.getCode())
                .orderByAsc(BizDeathCertificate::getDeathTime)
                .last("LIMIT 1"));
        if (cert != null) {
            present = true;
            if (cert.getDeathTime() != null && (earliest == null || cert.getDeathTime().isBefore(earliest))) {
                earliest = cert.getDeathTime();
            }
        }

        BizDeathRegistration register = bizDeathRegistrationMapper.selectOne(new LambdaQueryWrapper<BizDeathRegistration>()
                .eq(BizDeathRegistration::getPatientId, patientId)
                .eq(BizDeathRegistration::getRegisterStatus, DeathRegisterStatusEnum.DONE.getCode())
                .orderByAsc(BizDeathRegistration::getDeathTime)
                .last("LIMIT 1"));
        if (register != null) {
            present = true;
            if (register.getDeathTime() != null && (register.getDeathTime().isBefore(earliest))) {
                earliest = register.getDeathTime();
            }
        }
        return present ? new Evidence(true, earliest) : Evidence.NONE;
    }
}
