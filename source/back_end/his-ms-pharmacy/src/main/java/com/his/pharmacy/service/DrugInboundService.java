package com.his.pharmacy.service;

import com.his.common.base.PageResult;
import com.his.pharmacy.dto.DrugInboundCancelDTO;
import com.his.pharmacy.dto.DrugInboundCreateDTO;
import com.his.pharmacy.dto.DrugInboundIdDTO;
import com.his.pharmacy.dto.DrugInboundPageQueryDTO;
import com.his.pharmacy.vo.DrugInboundVO;

/**
 * 药品入库单服务
 */
public interface DrugInboundService {

    /** 分页查询 */
    PageResult<DrugInboundVO> page(DrugInboundPageQueryDTO queryDTO);

    /** 详情（含明细） */
    DrugInboundVO getDetailById(Long inboundId);

    /** 生成入库单（采购订单审批通过后调用；生成即发起审核流程，审核在统一待办处理） */
    DrugInboundVO createInbound(DrugInboundCreateDTO dto);

    /**
     * 重新提交审批：被审批驳回（4-已取消 且原因为「审批驳回：…」）的入库单置回待审核并重开一轮流程。
     *
     * @param inboundId 入库单ID
     */
    void resubmitApproval(Long inboundId);

    /** 入库（2→3）：按明细建/加药品批次并写库存流水 */
    DrugInboundVO stockIn(DrugInboundIdDTO dto);

    /** 取消（1/2→4） */
    void cancel(DrugInboundCancelDTO dto);

    /** 删除（已入库不可删） */
    void deleteById(Long inboundId);
}
