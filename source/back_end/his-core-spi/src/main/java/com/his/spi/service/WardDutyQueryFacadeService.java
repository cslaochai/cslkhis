package com.his.spi.service;

import com.his.spi.vo.WardPatientDutyVO;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 病区责任归属取数端口（纯读，只依赖宿主模块 mapper）。
 *
 * <p>供病室门牌、床头卡、住院医生站患者范围与医嘱归属校验使用：
 * 房间/床位只是空间，责任跟患者走。
 */
public interface WardDutyQueryFacadeService {

    /**
     * 病区内在院患者的当前责任归属（按患者维度返回，床位/房间由调用方自行归并）
     */
    List<WardPatientDutyVO> currentDutyByWard(Long wardId);

    /**
     * 某条住院记录当前有效的医师团队成员（主管 / 主诊组长 / 协作）。
     *
     * @param admissionId 住院ID
     * @return 员工ID集合；无有效关系时返回空集合
     */
    Set<Long> listActiveDoctorIds(Long admissionId);

    /**
     * 某医师当前作为主管 / 主诊组长 / 协作成员负责的住院ID。
     *
     * @param employeeId 员工ID
     * @return 住院ID集合；无有效关系时返回空集合
     */
    List<Long> listActiveAdmissionIdsByDoctor(Long employeeId);

    /**
     * 批量取住院记录的有效医师团队成员，避免列表逐行查询。
     *
     * @param admissionIds 住院ID集合
     * @return admissionId → 员工ID集合；入参为空时返回空 Map
     */
    Map<Long, Set<Long>> mapActiveDoctorIds(Collection<Long> admissionIds);
}
