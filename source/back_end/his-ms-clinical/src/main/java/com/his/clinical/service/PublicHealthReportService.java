package com.his.clinical.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.his.common.base.PageResult;
import com.his.clinical.dto.PublicHealthSubmitDTO;
import com.his.clinical.entity.BizPublicHealthReport;
import com.his.clinical.vo.BizPublicHealthReportVO;
import com.his.spi.vo.ReportPreviewVO;

/**
 * 公卫上报服务接口
 */
public interface PublicHealthReportService extends IService<BizPublicHealthReport> {

    /**
     * 查询上报记录列表
     */
    PageResult<BizPublicHealthReportVO> selectReportPage(Long patientId, Integer reportType, Integer reportStatus,
                                                         String patientName, String keyword, int pageNum, int pageSize);

    /**
     * 获取上报详情
     */
    BizPublicHealthReportVO getReportDetail(Long reportId);

    /**
     * 提交上报
     */
    BizPublicHealthReportVO submitReport(PublicHealthSubmitDTO submitDTO);

    /**
     * 审核上报；{@code auditBy} 为空时取当前登录用户实名
     */
    boolean auditReport(Long reportId, boolean approved, String auditBy, String remark);

    /**
     * 报文预览：按上报类型给出患者、诊断、上报内容分段与缺失项，供人工录入对方系统时照此抄录
     */
    ReportPreviewVO preview(Long reportId);
}
