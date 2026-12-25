package com.his.operation.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.operation.dto.*;
import com.his.operation.vo.OperationApplyVO;
import com.his.operation.vo.OperationMyCaseVO;
import com.his.operation.vo.OperationScheduleCandidatesVO;
import com.his.operation.vo.OperationScheduleMatrixVO;
import com.his.operation.vo.OperationTeamChangeVO;
import com.his.operation.vo.AiSuggestResultVO;
import com.his.operation.vo.RoomUtilizationVO;

import java.util.List;

/**
 * 住院手术闭环服务
 */
public interface OperationApplyService {

    /**
     * 手术申请分页
     */
    IPage<OperationApplyVO> listPage(OperationApplyPageQueryDTO query);

    /**
     * 我的手术台次（主刀 / 助手 / 麻醉 / 巡回 / 洗手五身份合一，按当前登录人自匹配）
     *
     * @param date yyyy-MM-dd，空按今天
     */
    List<OperationMyCaseVO> listMyCases(String date);

    /**
     * 手术申请详情
     */
    OperationApplyVO getDetailById(Long applyId);

    /**
     * 某次住院的全部手术申请（按申请时间升序 = 这条链的发生顺序）
     */
    List<OperationApplyVO> listByAdmission(Long admissionId);

    /**
     * 发起 / 修改手术申请（返回手术申请单号；修改仅允许「待排期」）
     */
    String save(OperationApplyUpsertDTO dto);

    /**
     * 排台/改期（待排期 → 已排期，同时置「已占位」，24 小时内需审批并定版）
     */
    void schedule(OperationScheduleDTO dto);

    /**
     * 排台人员候选：按申请单的申请科室 + 术式级别 + 技术授权收口（主刀/助手/麻醉/护士）。
     */
    OperationScheduleCandidatesVO scheduleCandidates(Long applyId);

    /**
     * 手术人员改派（换主刀/助手/麻醉/巡回/洗手护士，不动手术间与时段）。
     *
     * <p>人员来不了（临时急诊、身体原因、外出会议）只换人；换时段走停台重排。
     * 换人后术前核对作废（安全核查三方签名失效），换主刀还要重新定版。
     *
     * @return 变更提示语（谁换成谁、是否需重新核对/定版）
     */
    String reassignTeam(OperationTeamReassignDTO dto);

    /**
     * 某台手术的人员改派留痕（医务科、病案质控事后审计：换过谁、什么原因、谁操作的）
     */
    List<OperationTeamChangeVO> listTeamChanges(Long applyId);

    /**
     * 审批（科主任 / 医务科；驳回释放已占位的间与时段）
     */
    void approve(OperationApproveDTO dto);

    /**
     * 定版（已占位 → 已定版；要求审批通过且已派麻醉医师）
     */
    void confirmSchedule(OperationScheduleConfirmDTO dto);

    /**
     * 释放超时未定版的占位（定时任务调用，返回释放条数）
     */
    int expireOccupied();

    /**
     * 跨日未完成台次超时结清：计划开始时间早于今日零点、仍停在待排期/已排期/术前核对完成的台次
     * 自动置为已取消（等同手术室当日停台登记），返回结清条数（定时任务调用）
     */
    int expireStale();

    /**
     * 术前核对（已排期 → 术前核对完成；必核项缺失直接拒绝）
     */
    void preopCheck(OperationPreopCheckDTO dto);

    /**
     * 开始（记录实际开始时间；状态仍停在「术前核对完成」，公告屏据开始时间转「进行中」）
     */
    void start(OperationStartDTO dto);

    /**
     * 完成（术前核对完成 → 已完成；回写病案首页手术明细 + 手术记录病历）
     */
    void finish(OperationFinishDTO dto);

    /**
     * 取消（仅待排期 / 已排期 → 已取消）
     */
    void cancel(OperationCancelDTO dto);

    /**
     * 未完成手术数（工作台角标）
     */
    long countUnfinished(Long admissionId);

    /**
     * 排台总表：某天 × 启用手术间的矩阵（含待排期暂存区与未登记手术间兜底桶）
     */
    OperationScheduleMatrixVO scheduleMatrix(String date);

    /**
     * 已用过的手术间（下拉候选）
     */
    List<String> roomList();

    /**
     * 手术间利用率（区间内各启用手术间的台数/急诊数/占用时长/利用率；含汇总行）
     */
    List<RoomUtilizationVO> roomUtilization(String from, String to);

    /**
     * AI 排台建议（贪心 + 约束：急诊优先、按申请先后，同间时段不重叠、营业窗口内、已定人力不分身；
     * 只出建议不落库，采纳走 schedule）
     */
    AiSuggestResultVO aiSuggest(AiSuggestQueryDTO dto);

    /**
     * 术前核对要点字典
     */
    List<OperationApplyVO.CheckItem> checkItems();
}
