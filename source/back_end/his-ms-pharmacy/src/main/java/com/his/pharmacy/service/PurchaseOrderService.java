package com.his.pharmacy.service;

import com.his.common.base.PageResult;
import com.his.pharmacy.dto.EquipmentAcceptDTO;
import com.his.pharmacy.dto.PurchaseOrderEquipmentUpsertDTO;
import com.his.pharmacy.dto.PurchaseOrderPageQueryDTO;
import com.his.pharmacy.dto.PurchaseOrderUpsertDTO;
import com.his.pharmacy.vo.DrugInboundVO;
import com.his.pharmacy.vo.PurchaseOrderVO;

/**
 * 采购订单服务（药品 / 耗材 / 设备共用单头，按 bizType 分叉）
 */
public interface PurchaseOrderService {

    /** 分页查询（按 bizType 过滤类型；不传=全部） */
    PageResult<PurchaseOrderVO> page(PurchaseOrderPageQueryDTO queryDTO);

    /** 详情（含明细；按 bizType 返回药品明细或设备明细） */
    PurchaseOrderVO getDetailById(Long orderId);

    /** 新增/修改药品采购单（返回主键） */
    Long upsert(PurchaseOrderUpsertDTO dto);

    /** 新增/修改设备采购单（返回主键） */
    Long equipmentUpsert(PurchaseOrderEquipmentUpsertDTO dto);

    /**
     * 审批通过后生成入库单（一张采购单只能有一张未取消的入库单）
     *
     * ⚠ 这里**不动库存**：采购只决定「买什么」，到货验收由入库单记录；
     *   真正的入库（建/加药品批次 + 写库存流水）发生在 /drugInbound/stockIn 上。
     * ⚠ 设备单不走入库单：设备按台建台账，验收即写 sys_equipment，见 acceptEquipment。
     */
    DrugInboundVO generateInbound(Long orderId);

    /**
     * 设备验收：按序列号逐台写设备台账（sys_equipment），推进明细已验收台数
     *
     * @return 本次新建的台账数量
     */
    int acceptEquipment(EquipmentAcceptDTO dto);

    /** 删除（已入库/已验收不可删） */
    void deleteById(Long orderId);

    /**
     * 重新提交审批：给「待审批但没有在跑的流程实例」的订单补发起一轮。
     *
     * <p>为什么需要：审批改成工作流以后，单据状态由流程回写。历史单（接流程之前创建的待审单）、
     * 以及流程实例被终止过的单，approval_status 还是 0，但待办里已经没有任何任务，
     * 页面看着"待审批"，实际谁也没法批——不补这一下就永远卡着。
     */
    void resubmitApproval(Long orderId);
}