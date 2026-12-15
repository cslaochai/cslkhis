package com.his.patient.service;

import com.his.patient.entity.BizCheckupReport;
import com.his.patient.entity.BizCheckupResult;
import com.his.spi.vo.ReportPdfFileVO;

import java.util.List;

/**
 * 体检报告 PDF：签发时生成，文件级签名，落 uploads/checkup_pdf。
 */
public interface CheckupReportPdfService {

    /**
     * 生成并签名体检报告 PDF。
     *
     * @param report  报告档案（结论/建议/签发人）
     * @param results 体检结果明细（分组渲染）
     * @param pin     终检医师签名 PIN（为空则签名失败，由调用方决定是否阻断）
     * @return 文件路径与签名元数据；生成失败返回 null
     */
    ReportPdfFileVO generate(BizCheckupReport report, List<BizCheckupResult> results, String pin);
}