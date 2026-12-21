package com.his.charge.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.his.charge.dto.ArrearsDisposalPageQueryDTO;
import com.his.charge.dto.ArrearsDisposalUpsertDTO;
import com.his.charge.entity.BizArrearsDisposal;
import com.his.charge.vo.ArrearsDisposalVO;
import com.his.common.base.PageResult;

/**
 * 欠费处置服务：申请（挂账/救助基金/院内减免）→ 两级审批 → 核销落账。
 */
public interface ArrearsDisposalService extends IService<BizArrearsDisposal> {

    /**
     * 申请台账分页（按申请时间倒序）。
     */
    PageResult<ArrearsDisposalVO> listPage(ArrearsDisposalPageQueryDTO query);

    /**
     * 申请单详情（台账行与统一待办「单据」共用）。
     */
    ArrearsDisposalVO getDetailById(Long id);

    /**
     * 发起处置申请：校验在院、按欠费口径重算欠费额、防重复在途，落库后提交审批。
     */
    ArrearsDisposalVO create(ArrearsDisposalUpsertDTO dto);

    /**
     * 核销落账（审批通过后由财务科执行）：这一行的金额从此从欠费口径扣减。
     */
    boolean writeOff(Long id);

    /**
     * 作废（待审批 / 待核销可作废），同时终止在跑的审批实例。
     */
    boolean discard(Long id, String reason);
}
