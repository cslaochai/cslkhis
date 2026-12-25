package com.his.clinical.service;

import com.his.common.base.PageResult;
import com.his.clinical.dto.ChronicCancelDTO;
import com.his.clinical.dto.ChronicPageQueryDTO;
import com.his.clinical.dto.ChronicReviewDTO;
import com.his.clinical.dto.ChronicTerminateDTO;
import com.his.clinical.dto.ChronicUpsertDTO;
import com.his.clinical.vo.ChronicEnrollQualificationVO;
import com.his.clinical.vo.ChronicReviewVO;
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
     * 慢病档案作废（单向：1→2）：必须写作废原因，作废同时关闭到期复审待办与在跑的慢病随访任务。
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
     * 慢病档案复审：评估四项（依从性/病情控制/不良反应/方案调整）+ 结论。
     *
     * <p>结论 1-续期 → 顺延有效期并重建随访；2-终止长处方 / 3-作废档案 → 与续期同一事务内完成联动，
     * 复审时发现不符合条件不必退出另点按钮。每次复审都落一条 biz_chronic_review 明细。
     */
    ChronicRecordListVO review(ChronicReviewDTO dto);

    /**
     * 某档案的历次复审明细（按复审时间倒序），台账「历次复审」只读弹框用。
     */
    List<ChronicReviewVO> listReviews(Long recordId);

    /**
     * 终止长期处方（湖南细则第二十二条）：停该档案对应病种的长处方资格，记原因与操作人。
     * 档案本身仍有效——随访、复审、到期提醒照旧；下次开方按首次管理（卡疾病相关专业 + 中级以上职称）。
     */
    ChronicRecordListVO terminateLongRx(ChronicTerminateDTO dto);

    /**
     * 终止后再次开出长处方：资格恢复（停用后再用按首次管理已完成一轮评估），标志置回未终止。
     * 终止时间/原因/操作人保留留痕。
     */
    void clearLongRxStop(Long patientId, String diseaseCode);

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
