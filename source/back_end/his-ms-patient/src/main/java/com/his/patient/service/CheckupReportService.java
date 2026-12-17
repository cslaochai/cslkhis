package com.his.patient.service;

import com.his.patient.dto.CheckupDTO;
import com.his.patient.entity.BizCheckupRecord;
import com.his.patient.entity.BizCheckupReport;
import com.his.patient.entity.BizCheckupResult;
import com.his.patient.vo.CheckupVO;

import java.util.List;

/**
 * 体检报告（总检 → 终检两级签发）。
 *
 * <p>报告是独立单据：草稿由系统在结果齐全时自动生成，总检医师填结论提交（待审核），
 * 终检医师审核签发（已签发）后才回写登记 4-已出报告。退回只改报告状态，不影响登记进度。</p>
 */
public interface CheckupReportService {

    /**
     * 按登记取报告档案（不存在返回 null）。
     */
    BizCheckupReport getByRecordId(Long recordId);

    /**
     * 结果齐全时补建报告草稿（幂等；已签发/待审核/已退回不覆盖）。
     */
    BizCheckupReport ensureDraft(BizCheckupRecord record);

    /**
     * 结果保存/医技回填后调用：若全部结果已有值且登记仍在检查中，推进到 3-待总检并补草稿。
     *
     * @return true=本次推进了登记状态
     */
    boolean markFinishedIfComplete(BizCheckupRecord record, String operatorName);

    /**
     * 总检提交：写结论/建议 → 报告待审核（登记保持 3-待总检）。
     */
    CheckupVO.RecordVO submit(CheckupDTO.Conclusion dto);

    /**
     * 终检审核签发：报告待审核 → 已签发，登记 → 4-已出报告，生成签名 PDF（失败不阻断）。
     */
    CheckupVO.RecordVO audit(CheckupDTO.ReportAudit dto);

    /**
     * 终检退回：报告待审核 → 已退回，意见必填，登记保持 3-待总检。
     */
    CheckupVO.RecordVO reject(CheckupDTO.ReportReject dto);

    /**
     * 把报告字段并进登记 VO（列表/详情/报告页共用一套口径）。
     */
    void fillRecord(CheckupVO.RecordVO vo, BizCheckupRecord record);

    /**
     * 重算异常汇总与防疫阳性汇总（提交/签发时快照）。
     */
    void refreshSummaries(BizCheckupReport report, List<BizCheckupResult> results);

    /**
     * 取已签发报告的 PDF 文件（未签发或文件缺失返回 null）。
     *
     * @param recordId 体检登记ID
     */
    java.io.File pdfFile(Long recordId);

    /**
     * 报告 PDF 下载名：患者{姓名}_{套餐名}检查_{体检日期}.pdf（不含路径，仅文件名）。
     *
     * @param recordId 体检登记ID
     */
    String pdfDownloadName(Long recordId);
}