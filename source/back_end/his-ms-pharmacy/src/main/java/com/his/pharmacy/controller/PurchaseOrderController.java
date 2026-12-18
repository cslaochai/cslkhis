package com.his.pharmacy.controller;

import com.his.common.base.PageResult;
import com.his.common.base.Result;
import com.his.pharmacy.dto.EquipmentAcceptDTO;
import com.his.pharmacy.dto.PurchaseInboundDTO;
import com.his.pharmacy.dto.PurchaseOrderEquipmentUpsertDTO;
import com.his.pharmacy.dto.PurchaseOrderPageQueryDTO;
import com.his.pharmacy.dto.PurchaseOrderUpsertDTO;
import com.his.pharmacy.service.PurchaseOrderService;
import com.his.pharmacy.vo.DrugInboundVO;
import com.his.pharmacy.vo.PurchaseOrderVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * 采购订单控制器：向供应商下单、审批、转入库（药品）/验收建档（设备）的接口入口。
 *
 * 药品采购与设备采购共用「一个菜单、一个列表」，按 biz_type 分类型、权限也分：
 * 药房走 pharmacy:purchase:*，设备科走 asset:equipment:*（设备科没有药品权限，不能因为点开同一个菜单被 403 挡住）。
 */
@Tag(name = "采购订单（药品/设备）")
@RestController
@RequestMapping("/purchase")
@RequiredArgsConstructor
public class PurchaseOrderController {

    private final PurchaseOrderService purchaseOrderService;

    /**
     * 采购订单分页：按类型、订单号、供应商、审批状态、是否已入库与下单日期区间翻页。
     * 用于「供应链管理 → 采购订单」页查询卡；bizType 由页面类型页签传（1-药品 3-设备）。
     */
    @PreAuthorize("hasAnyAuthority('pharmacy:purchase:list','asset:equipment:list')")
    @Operation(summary = "分页查询采购订单")
    @PostMapping("/listPage")
    public Result<PageResult<PurchaseOrderVO>> listPage(@Valid @RequestBody PurchaseOrderPageQueryDTO queryDTO) {
        return Result.success(purchaseOrderService.page(queryDTO));
    }

    /**
     * 采购订单详情：主单连同明细（药品明细或设备明细）一起返回。
     * 用于采购订单详情弹框，也是编辑弹框与「转入库单 / 验收」前的取数口。
     * <p>workflow:biz:read 是「审批人看单」码：院领导只在统一待办里审 5 万以上的单，
     * 不持有供应链菜单，详情接口不能只认采购/设备岗的 list 码。</p>
     */
    @PreAuthorize("hasAnyAuthority('pharmacy:purchase:list','asset:equipment:list','workflow:biz:read')")
    @Operation(summary = "获取采购订单详情（含明细）")
    @GetMapping("/getDetailById")
    public Result<PurchaseOrderVO> getDetailById(@RequestParam Long orderId) {
        return Result.success(purchaseOrderService.getDetailById(orderId));
    }

    /**
     * 新增或修改药品采购订单：主单与明细一次覆盖保存，改单等于重新提交（审批状态回到待审批）。
     * 已审批通过或已转入库单的订单改不动，只能先驳回或取消入库单。
     */
    @PreAuthorize("hasAuthority('pharmacy:purchase:add')")
    @Operation(summary = "新增/修改药品采购订单（含明细）")
    @PostMapping("/upsert")
    public Result<PurchaseOrderVO> upsert(@Valid @RequestBody PurchaseOrderUpsertDTO upsertDTO) {
        Long orderId = purchaseOrderService.upsert(upsertDTO);
        return Result.success(purchaseOrderService.getDetailById(orderId));
    }

    /**
     * 新增或修改设备采购订单：设备按台采购，明细记名称/型号/类别/台数/单价/拟用科室/保修。
     * 已验收过的订单不许改明细（台账只认明细行）。
     */
    @PreAuthorize("hasAuthority('asset:equipment:add')")
    @Operation(summary = "新增/修改设备采购订单（含明细）")
    @PostMapping("/equipmentUpsert")
    public Result<PurchaseOrderVO> equipmentUpsert(@Valid @RequestBody PurchaseOrderEquipmentUpsertDTO upsertDTO) {
        Long orderId = purchaseOrderService.equipmentUpsert(upsertDTO);
        return Result.success(purchaseOrderService.getDetailById(orderId));
    }

    /**
     * 由药品采购订单转生成入库单：照订单明细复制出待审核的入库行，一张订单只允许一张未取消的入库单。
     * 本接口不碰任何库位库存，真正建批次入库在入库单审核后的入库环节。设备单不允许走这里。
     */
    @PreAuthorize("hasAuthority('pharmacy:purchase:add')")
    @Operation(summary = "由采购订单生成入库单（审批通过后；本接口不动库存）")
    @PostMapping("/generateInbound")
    public Result<DrugInboundVO> generateInbound(@Valid @RequestBody PurchaseInboundDTO inboundDTO) {
        return Result.success(purchaseOrderService.generateInbound(inboundDTO.getOrderId()));
    }

    /**
     * 重新提交审批：给「待审批但待办里没有任务」的单据补发起一轮审批。
     * 用于接流程之前产生的历史待审单，或流程实例被终止后需要重新走审批的单。
     */
    @PreAuthorize("hasAuthority('pharmacy:purchase:add')")
    @Operation(summary = "重新提交审批（补发流程实例）")
    @PostMapping("/resubmitApproval")
    public Result<Void> resubmitApproval(@RequestParam Long orderId) {
        purchaseOrderService.resubmitApproval(orderId);
        return Result.success();
    }

    /**
     * 设备验收：按序列号逐台建设备台账（sys_equipment），一台一行；推进明细已验收台数。
     * 设备不走入库单，也没有批次/效期；物流设备（类别 8）建档时同步物联网接入台账。
     */
    @PreAuthorize("hasAuthority('asset:equipment:add')")
    @Operation(summary = "设备验收（按序列号建台账）")
    @PostMapping("/acceptEquipment")
    public Result<Integer> acceptEquipment(@Valid @RequestBody EquipmentAcceptDTO acceptDTO) {
        return Result.success(purchaseOrderService.acceptEquipment(acceptDTO));
    }

    /**
     * 删除采购订单：主单与明细一并移除；已生成未取消入库单（药品）或已验收（设备）的删不掉。
     */
    @PreAuthorize("hasAnyAuthority('pharmacy:purchase:delete','asset:equipment:add')")
    @Operation(summary = "删除采购订单")
    @DeleteMapping("/deleteById")
    public Result<Void> deleteById(@RequestParam Long orderId) {
        purchaseOrderService.deleteById(orderId);
        return Result.success();
    }
}