package com.his.clinical.service;

import com.his.common.base.PageResult;
import com.his.clinical.dto.ChronicCancelDTO;
import com.his.clinical.dto.ChronicPageQueryDTO;
import com.his.clinical.dto.ChronicReviewDTO;
import com.his.clinical.dto.ChronicUpsertDTO;
import com.his.clinical.vo.ChronicEnrollQualificationVO;
import com.his.clinical.vo.ChronicStatVO;
import com.his.spi.vo.ChronicMyRecordsVO;
import com.his.spi.vo.ChronicRecordListVO;

import java.util.List;

/**
 * 慢病建档/认定（医生工作站）。
 */
public interface ChronicRecordService {

    /**
     * 慢病建档（建档即认定）
     */
    ChronicRecordListVO upsert(ChronicUpsertDTO dto);

    /**
     * 慢病档案作废（单向：1→2）
     */
    void cancel(ChronicCancelDTO dto);

    /**
     * 慢病档案分页（医生站）
     */
    PageResult<ChronicRecordListVO> listPage(ChronicPageQueryDTO dto);

    /**
     * 患者的有效慢病档案（长处方资格判定用）
     */
    List<ChronicRecordListVO> activeList(Long patientId);

    /**
     * 慢病长处方资格判定：本次诊断必须命中该患者已认定的慢病病种，命中即返回该档案。
     * 服务端唯一口径 —— 前端只做开关禁用预检，不参与判定。
     */
    ChronicRecordListVO assertLongPrescriptionEligible(Long patientId, String diagnosisCode,
                                                      String diagnosisName, String diagnosisText);

    /**
     * 按患者查慢病档案列表（不按认定状态过滤，作废/待认定都在内，按主键倒序）。
     */
    List<ChronicRecordListVO> listByPatient(Long patientId);

    /**
     * 当前登录人的认定资格自检：职称是否达独立认定门槛、本科室诊疗科目、本科室常规病种。
     * 只读、不改任何状态；upsert / review 仍各自复核，前端结果不构成授权。
     */
    ChronicEnrollQualificationVO enrollQualification();

    /**
     * 慢病档案复审（续期）：已认定档案续 12 个月（或指定截止日），并关闭到期提醒待办。
     */
    ChronicRecordListVO review(ChronicReviewDTO dto);

    /**
     * 到期提醒：给 daysAhead 天内到期的已认定档案认定医生发待办型站内信（同一档案同一医生 7 天内不重发）。
     *
     * @return 本次实际发出的条数
     */
    int notifyExpiringArchives(int daysAhead);

    /**
     * 慢病与长处方运营统计：档案侧（在管/有效/到期/本月新认定）+ 处方侧（长处方数/占比/病种分布）。
     */
    ChronicStatVO statistics();

    /**
     * 患者端「我的慢病档案」：patientId 一律取自登录态，不接收前端参数 ——
     * 患者端只能看自己的建档，一旦接收参数就等于任何登录患者可换 ID 读别人的慢病。
     */
    ChronicMyRecordsVO myRecords();
}
