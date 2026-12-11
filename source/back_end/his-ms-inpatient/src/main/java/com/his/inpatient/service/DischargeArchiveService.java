package com.his.inpatient.service;

import com.his.inpatient.dto.DischargeArchiveDTO;
import com.his.inpatient.vo.DischargeArchiveVO;

/**
 * 出院文书归档：把打印的整页 HTML 落成 PDF，按住院号分目录留存。
 */
public interface DischargeArchiveService {

    /**
     * 归档一份出院文书。
     *
     * @param dto 住院ID、文书名称、整页 HTML
     * @return 落盘结果；PDF 引擎不可用时退回保存 HTML
     */
    DischargeArchiveVO archive(DischargeArchiveDTO dto);
}