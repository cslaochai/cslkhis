package com.his.inpatient.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.inpatient.dto.DischargeCertificateIssueDTO;
import com.his.inpatient.dto.DischargeCertificatePageQueryDTO;
import com.his.inpatient.dto.DischargeCertificatePrintDTO;
import com.his.inpatient.dto.DischargeCertificateVoidDTO;
import com.his.inpatient.vo.DischargeCertificateVO;

import java.util.List;

/**
 * 出院证明服务（诊断证明 / 出院证）。
 */
public interface DischargeCertificateService {

    /**
     * 开具证明：出证即留痕，病房信息按开证时点快照。
     */
    DischargeCertificateVO issue(DischargeCertificateIssueDTO dto);

    /**
     * 证明详情。
     */
    DischargeCertificateVO detail(Long id);

    /**
     * 证明分页。
     */
    IPage<DischargeCertificateVO> listPage(DischargeCertificatePageQueryDTO query);

    /**
     * 某次住院的全部证明（出院办理页取回显）。
     */
    List<DischargeCertificateVO> listByAdmission(Long admissionId);

    /**
     * 作废证明：只改状态不删行，作废原因必填。
     */
    DischargeCertificateVO voidCert(DischargeCertificateVoidDTO dto);

    /**
     * 打印证明：写打印台账，返回本次打印序号。
     */
    DischargeCertificateVO print(DischargeCertificatePrintDTO dto);
}