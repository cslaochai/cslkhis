package com.his.clinical.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.his.common.base.PageResult;
import com.his.clinical.dto.PublicHealthCandidateQueryDTO;
import com.his.clinical.dto.PublicHealthSubmitDTO;
import com.his.clinical.entity.BizPublicHealthReport;
import com.his.clinical.vo.BizPublicHealthReportVO;
import com.his.clinical.vo.PublicHealthCandidateVO;
import com.his.spi.vo.ReportPreviewVO;

import java.util.List;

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

    /**
     * 慢病应报候选：门诊病历里命中慢病口径（高血压/2型糖尿病/1型糖尿病）、且尚未建过上报行的记录
     */
    PageResult<PublicHealthCandidateVO> listCandidate(PublicHealthCandidateQueryDTO queryDTO);

    /**
     * 候选批量转上报：按病历回查患者与诊断，逐条生成「慢性病」类型的待审核上报行
     *
     * @return 实际新建的上报条数（已报过、病历不存在的会跳过）
     */
    int batchSubmitCandidate(List<Long> recordIds);
}
