package com.his.pharmacy.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.base.PageResult;
import com.his.common.constant.DictTypeConst;
import com.his.common.enums.PurchaseBizTypeEnum;
import com.his.common.exception.BusinessException;
import com.his.common.entity.CurrentUser;
import com.his.spi.dto.EquipmentRegisterDTO;
import com.his.spi.dto.FlowStartRequestDTO;
import com.his.spi.service.EquipmentRegisterService;
import com.his.spi.service.FlowFacadeService;
import com.his.spi.service.RedisSequenceService;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.pharmacy.constant.PharmacyFlowConst;
import com.his.pharmacy.dto.*;
import com.his.pharmacy.entity.BizPurchaseOrder;
import com.his.pharmacy.entity.BizPurchaseOrderDetail;
import com.his.pharmacy.entity.BizPurchaseOrderEquipmentDetail;
import com.his.pharmacy.entity.SysSupplier;
import com.his.pharmacy.mapper.BizDrugInboundMapper;
import com.his.pharmacy.mapper.BizPurchaseOrderDetailMapper;
import com.his.pharmacy.mapper.BizPurchaseOrderEquipmentDetailMapper;
import com.his.pharmacy.mapper.BizPurchaseOrderMapper;
import com.his.pharmacy.mapper.SysSupplierMapper;
import com.his.pharmacy.service.DrugInboundService;
import com.his.pharmacy.service.PurchaseOrderService;
import com.his.pharmacy.vo.DrugInboundVO;
import com.his.pharmacy.vo.PurchaseOrderDetailVO;
import com.his.pharmacy.vo.PurchaseOrderEquipmentItemVO;
import com.his.pharmacy.vo.PurchaseOrderVO;
import com.his.spi.service.DictCacheService;
import com.his.common.utils.UserUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 采购订单服务实现
 */
@Service
@RequiredArgsConstructor
public class PurchaseOrderServiceImpl extends ServiceImpl<BizPurchaseOrderMapper, BizPurchaseOrder>
        implements PurchaseOrderService {
    private final DictCacheService dictCacheService;

    private final BizPurchaseOrderMapper bizPurchaseOrderMapper;
    private final BizPurchaseOrderDetailMapper bizPurchaseOrderDetailMapper;
    private final BizPurchaseOrderEquipmentDetailMapper bizPurchaseOrderEquipmentDetailMapper;
    private final SysSupplierMapper sysSupplierMapper;
    private final BizDrugInboundMapper bizDrugInboundMapper;
    private final DrugInboundService drugInboundService;
    private final RedisSequenceService redisSequenceService;
    private final EquipmentRegisterService equipmentRegisterService;
    private final FlowFacadeService flowFacadeService;

    private static String emptyToNull(String s) {
        return TextUtil.hasText(s) ? s.trim() : null;
    }

    @Override
    public PageResult<PurchaseOrderVO> page(PurchaseOrderPageQueryDTO queryDTO) {
        Page<PurchaseOrderVO> page = bizPurchaseOrderMapper.selectOrderPage(
                new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize()),
                queryDTO.getBizType(),
                emptyToNull(queryDTO.getOrderNo()),
                queryDTO.getSupplierId(),
                queryDTO.getApprovalStatus(),
                queryDTO.getInboundDone(),
                emptyToNull(queryDTO.getDateStart()),
                emptyToNull(queryDTO.getDateEnd()));
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), page.getRecords());
    }

    @Override
    public PurchaseOrderVO getDetailById(Long orderId) {
        PurchaseOrderVO vo = bizPurchaseOrderMapper.selectOrderById(orderId);
        if (vo == null) {
            throw new BusinessException("采购订单不存在或已删除");
        }
        // 明细按类型分表：药品要批号效期，设备要类别/序列号/验收进度，两边字段对不上，不能塞同一个 items
        if (PurchaseBizTypeEnum.isEquipment(vo.getBizType())) {
            vo.setEquipmentItems(bizPurchaseOrderEquipmentDetailMapper.selectByOrder(orderId));
        } else {
            vo.setItems(bizPurchaseOrderDetailMapper.selectDetailWithDrug(orderId));
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long upsert(PurchaseOrderUpsertDTO dto) {
        SysSupplier supplier = sysSupplierMapper.selectById(dto.getSupplierId());
        if (supplier == null) {
            throw new BusinessException("供应商不存在或已删除");
        }
        if (supplier.getStatus() == null || supplier.getStatus() != 1) {
            throw new BusinessException("供应商「" + supplier.getSupplierName() + "」已停用，不能下单");
        }

        List<BizPurchaseOrderDetail> details = buildDetails(dto.getItems());
        BigDecimal total = details.stream()
                .map(BizPurchaseOrderDetail::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        String operator = UserUtils.getCurrentUser().getRealName();
        LocalDateTime orderTime = TimeUtil.toSeconds((dto.getOrderTime() != null ? dto.getOrderTime() : LocalDateTime.now()));

        if (dto.getOrderId() == null) {
            BizPurchaseOrder entity = new BizPurchaseOrder();
            entity.setOrderNo(redisSequenceService.generatePurchaseNo());
            entity.setBizType(PurchaseBizTypeEnum.DRUG.getCode());
            entity.setSupplierId(dto.getSupplierId());
            entity.setOrderTime(orderTime);
            entity.setTotalAmount(total);
            entity.setApprovalStatus(0);
            entity.setRemark(dto.getRemark());
            entity.setCreateBy(operator);
            entity.setUpdateBy(operator);
            if (!this.save(entity)) {
                throw new BusinessException("新增采购订单失败");
            }
            insertDetails(entity.getOrderId(), details, operator);
            submitApprovalFlow(entity.getOrderId(), total);
            return entity.getOrderId();
        }

        BizPurchaseOrder exist = this.getById(dto.getOrderId());
        if (exist == null) {
            throw new BusinessException("采购订单不存在或已删除");
        }
        if (PurchaseBizTypeEnum.isEquipment(exist.getBizType())) {
            throw new BusinessException("这是设备采购单，请从设备采购入口修改");
        }
        assertOrderEditable(exist);
        // 修改 = 重新提交：审批状态回到待审批，并清空上一轮审批人。
        // ⚠ MP 的 updateById 会跳过 null 字段，所以这里用 UpdateWrapper 显式 set（否则 approverId 清不掉）
        this.lambdaUpdate()
                .eq(BizPurchaseOrder::getOrderId, exist.getOrderId())
                .set(BizPurchaseOrder::getSupplierId, dto.getSupplierId())
                .set(BizPurchaseOrder::getOrderTime, orderTime)
                .set(BizPurchaseOrder::getTotalAmount, total)
                .set(BizPurchaseOrder::getRemark, dto.getRemark())
                .set(BizPurchaseOrder::getApprovalStatus, 0)
                .set(BizPurchaseOrder::getApproverId, null)
                .set(BizPurchaseOrder::getUpdateBy, operator)
                .update();
        // 明细全量替换：物理删旧（表上 UK 不含 del_flag，逻辑删会撞键）
        bizPurchaseOrderDetailMapper.deleteByOrderIdPhysically(exist.getOrderId());
        insertDetails(exist.getOrderId(), details, operator);
        submitApprovalFlow(exist.getOrderId(), total);
        return exist.getOrderId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long equipmentUpsert(PurchaseOrderEquipmentUpsertDTO dto) {
        SysSupplier supplier = sysSupplierMapper.selectById(dto.getSupplierId());
        if (supplier == null) {
            throw new BusinessException("供应商不存在或已删除");
        }
        if (supplier.getStatus() == null || supplier.getStatus() != 1) {
            throw new BusinessException("供应商「" + supplier.getSupplierName() + "」已停用，不能下单");
        }

        List<BizPurchaseOrderEquipmentDetail> details = buildEquipmentDetails(dto.getItems());
        BigDecimal total = details.stream()
                .map(BizPurchaseOrderEquipmentDetail::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        String operator = UserUtils.getCurrentUser().getRealName();
        LocalDateTime orderTime = TimeUtil.toSeconds(dto.getOrderTime() != null ? dto.getOrderTime() : LocalDateTime.now());

        if (dto.getOrderId() == null) {
            BizPurchaseOrder entity = new BizPurchaseOrder();
            entity.setOrderNo(redisSequenceService.generatePurchaseNo());
            entity.setBizType(PurchaseBizTypeEnum.EQUIPMENT.getCode());
            entity.setSupplierId(dto.getSupplierId());
            entity.setOrderTime(orderTime);
            entity.setTotalAmount(total);
            entity.setApprovalStatus(0);
            entity.setRemark(dto.getRemark());
            entity.setCreateBy(operator);
            entity.setUpdateBy(operator);
            if (!this.save(entity)) {
                throw new BusinessException("新增设备采购订单失败");
            }
            insertEquipmentDetails(entity.getOrderId(), details, operator);
            submitApprovalFlow(entity.getOrderId(), total);
            return entity.getOrderId();
        }

        BizPurchaseOrder exist = this.getById(dto.getOrderId());
        if (exist == null) {
            throw new BusinessException("采购订单不存在或已删除");
        }
        if (!PurchaseBizTypeEnum.isEquipment(exist.getBizType())) {
            throw new BusinessException("这是药品采购单，请从药品采购入口修改");
        }
        assertOrderEditable(exist);
        // 已验收过就不能再改明细：改数量/型号会让已建的台账失去对应单据行（台账只认 detailId）
        if (bizPurchaseOrderEquipmentDetailMapper.sumReceivedByOrder(exist.getOrderId()) > 0) {
            throw new BusinessException("订单已有设备验收，不能修改明细；如确需调整请作废该单另开新单");
        }
        this.lambdaUpdate()
                .eq(BizPurchaseOrder::getOrderId, exist.getOrderId())
                .set(BizPurchaseOrder::getSupplierId, dto.getSupplierId())
                .set(BizPurchaseOrder::getOrderTime, orderTime)
                .set(BizPurchaseOrder::getTotalAmount, total)
                .set(BizPurchaseOrder::getRemark, dto.getRemark())
                .set(BizPurchaseOrder::getApprovalStatus, 0)
                .set(BizPurchaseOrder::getApproverId, null)
                .set(BizPurchaseOrder::getUpdateBy, operator)
                .update();
        bizPurchaseOrderEquipmentDetailMapper.deleteByOrderIdPhysically(exist.getOrderId());
        insertEquipmentDetails(exist.getOrderId(), details, operator);
        submitApprovalFlow(exist.getOrderId(), total);
        return exist.getOrderId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int acceptEquipment(EquipmentAcceptDTO dto) {
        BizPurchaseOrder order = bizPurchaseOrderMapper.selectByIdForUpdate(dto.getOrderId());
        if (order == null) {
            throw new BusinessException("采购订单不存在或已删除");
        }
        if (!PurchaseBizTypeEnum.isEquipment(order.getBizType())) {
            throw new BusinessException("只有设备采购单需要验收；药品/耗材请走入库单");
        }
        if (order.getApprovalStatus() == null || order.getApprovalStatus() != 1) {
            throw new BusinessException("只有审批通过的采购订单才能验收（当前审批："
                    + dictCacheService.getDicDataLabel(DictTypeConst.PURCHASE_APPROVAL_STATUS, order.getApprovalStatus()) + "）");
        }
        SysSupplier supplier = sysSupplierMapper.selectById(order.getSupplierId());
        String supplierName = supplier != null ? supplier.getSupplierName() : null;
        LocalDate today = LocalDate.now();

        // 一批序列号里不许重复：同一台机器贴两个号，台账会凭空多出一台
        Set<String> serialSeen = new HashSet<>();
        int created = 0;
        for (EquipmentAcceptItemDTO item : dto.getItems()) {
            BizPurchaseOrderEquipmentDetail detail = bizPurchaseOrderEquipmentDetailMapper.selectById(item.getDetailId());
            if (detail == null || !order.getOrderId().equals(detail.getOrderId())) {
                throw new BusinessException("验收明细不属于该采购订单（明细#" + item.getDetailId() + "）");
            }
            int received = detail.getReceivedQty() == null ? 0 : detail.getReceivedQty();
            int qty = item.getSerialNos().size();
            if (received + qty > detail.getQuantity()) {
                throw new BusinessException("「" + detail.getEquipmentName() + "」超出采购数量：采购 "
                        + detail.getQuantity() + " 台，已验收 " + received + " 台，本次录入 " + qty + " 台");
            }
            for (String raw : item.getSerialNos()) {
                String serialNo = TextUtil.hasText(raw) ? raw.trim() : null;
                if (serialNo == null) {
                    throw new BusinessException("设备序列号不能为空");
                }
                if (!serialSeen.add(serialNo)) {
                    throw new BusinessException("序列号「" + serialNo + "」在本批次里重复录入");
                }
                EquipmentRegisterDTO register = new EquipmentRegisterDTO();
                register.setEquipmentName(detail.getEquipmentName());
                register.setBrand(detail.getBrand());
                register.setModel(detail.getModel());
                register.setCategory(detail.getCategory());
                register.setSerialNo(serialNo);
                register.setDeptId(detail.getDeptId());
                register.setDeptName(detail.getDeptName());
                register.setSupplierId(order.getSupplierId());
                register.setSupplierName(supplierName);
                register.setPurchasePrice(detail.getUnitPrice());
                register.setPurchaseDate(today);
                register.setPurchaseOrderId(order.getOrderId());
                register.setPurchaseDetailId(detail.getId());
                register.setRemark("由采购订单 " + order.getOrderNo() + " 验收建档（保修 "
                        + (detail.getWarrantyMonths() == null ? "-" : detail.getWarrantyMonths()) + " 个月）");
                equipmentRegisterService.registerFromPurchase(register);
                created++;
            }
            // 条件更新（带余量）返回 0 = 期间被别的请求抢先验收，整笔回滚，杜绝超收
            if (bizPurchaseOrderEquipmentDetailMapper.increaseReceived(detail.getId(), qty) != 1) {
                throw new BusinessException("「" + detail.getEquipmentName() + "」验收进度已被更新，请刷新后重试");
            }
        }
        return created;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DrugInboundVO generateInbound(Long orderId) {
        // 行锁：防并发对同一张订单生成两张入库单
        BizPurchaseOrder order = bizPurchaseOrderMapper.selectByIdForUpdate(orderId);
        if (order == null) {
            throw new BusinessException("采购订单不存在或已删除");
        }
        if (PurchaseBizTypeEnum.isEquipment(order.getBizType())) {
            throw new BusinessException("设备采购单不生成入库单：设备按台验收建档，请使用「验收」");
        }
        if (order.getApprovalStatus() == null || order.getApprovalStatus() != 1) {
            throw new BusinessException("只有审批通过的采购订单才能生成入库单（当前审批：" + dictCacheService.getDicDataLabel(DictTypeConst.PURCHASE_APPROVAL_STATUS, order.getApprovalStatus()) + "）");
        }

        List<PurchaseOrderDetailVO> details = bizPurchaseOrderDetailMapper.selectDetailWithDrug(orderId);
        if (details.isEmpty()) {
            throw new BusinessException("订单没有明细，不能生成入库单");
        }

        SysSupplier supplier = sysSupplierMapper.selectById(order.getSupplierId());
        String supplierName = supplier != null ? supplier.getSupplierName() : null;

        DrugInboundCreateDTO dto = new DrugInboundCreateDTO();
        dto.setInboundType(1); // 1-采购入库
        dto.setPurchaseOrderId(order.getOrderId());
        dto.setPurchaseOrderNo(order.getOrderNo());
        dto.setSupplier(supplierName);
        dto.setRemark("由采购订单 " + order.getOrderNo() + " 生成");
        dto.setItems(details.stream().map(d -> {
            DrugInboundItemDTO item = new DrugInboundItemDTO();
            item.setDrugId(d.getDrugId());
            item.setBatchNo(d.getBatchNo());
            item.setProductionDate(d.getProductionDate());
            item.setExpiryDate(d.getExpiryDate());
            item.setQuantity(d.getQuantity());
            item.setCostPrice(d.getUnitPrice());
            return item;
        }).toList());

        // 「同一采购订单只能有一张未取消的入库单」的校验在入库单侧（它才知道自己有没有单）
        return drugInboundService.createInbound(dto);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteById(Long orderId) {
        BizPurchaseOrder order = this.getById(orderId);
        if (order == null) {
            throw new BusinessException("采购订单不存在或已删除");
        }
        if (PurchaseBizTypeEnum.isEquipment(order.getBizType())) {
            if (bizPurchaseOrderEquipmentDetailMapper.sumReceivedByOrder(orderId) > 0) {
                throw new BusinessException("订单已有设备验收，台账已建，不能删除；请作废设备台账后另开新单");
            }
            bizPurchaseOrderEquipmentDetailMapper.deleteByOrderIdPhysically(orderId);
            terminateApprovalFlow(orderId, "采购订单已删除");
            if (!this.removeById(orderId)) {
                throw new BusinessException("删除采购订单失败");
            }
            return;
        }
        if (bizDrugInboundMapper.countActiveByPurchaseOrder(orderId) > 0) {
            throw new BusinessException("订单已生成入库单，不能删除（删除会留下孤儿入库单）；请先取消入库单");
        }
        bizPurchaseOrderDetailMapper.deleteByOrderIdPhysically(orderId);
        terminateApprovalFlow(orderId, "采购订单已删除");
        if (!this.removeById(orderId)) {
            throw new BusinessException("删除采购订单失败");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resubmitApproval(Long orderId) {
        BizPurchaseOrder order = this.getById(orderId);
        if (order == null) {
            throw new BusinessException("采购订单不存在或已删除");
        }
        if (!Objects.equals(0, order.getApprovalStatus())) {
            throw new BusinessException("只有待审批的订单可以重新提交，当前状态：" + order.getApprovalStatus());
        }
        if (PurchaseBizTypeEnum.isEquipment(order.getBizType())) {
            if (bizPurchaseOrderEquipmentDetailMapper.sumReceivedByOrder(orderId) > 0) {
                throw new BusinessException("订单已有设备验收，不能再走审批");
            }
        } else if (bizDrugInboundMapper.countActiveByPurchaseOrder(orderId) > 0) {
            throw new BusinessException("订单已生成入库单，不能再走审批");
        }
        // 引擎侧 startForBusiness 会先终止该单在跑的旧实例，所以这里天然幂等；重复点=重开一轮
        submitApprovalFlow(orderId, order.getTotalAmount());
    }

    /**
     * 提交采购审批：走工作流引擎（科主任 → 金额网关 → 院领导），不再由页面直接改审批状态。
     * <p>改单 = 重新提交：引擎侧会先终止该单在跑的旧实例，同一单不会挂两条待办。
     * <p>发起人取当前登录人（不是原下单人），因为「不能审批自己发起的流程」判的是提交这个动作。
     */
    private void submitApprovalFlow(Long orderId, BigDecimal totalAmount) {
        CurrentUser user = UserUtils.getCurrentUser();
        FlowStartRequestDTO request = new FlowStartRequestDTO();
        request.setFlowCode(PharmacyFlowConst.PURCHASE_ORDER);
        request.setBizType(PharmacyFlowConst.PURCHASE_ORDER);
        request.setBusinessId(String.valueOf(orderId));
        // 金额是网关分档的唯一依据（≤5 万科主任审完即过，>5 万加院领导）
        request.setVariableJson("{\"totalAmount\":" + totalAmount.toPlainString() + "}");
        request.setStartedByUserId(user.getEmployeeId() != null ? user.getEmployeeId() : user.getUserId());
        request.setStartedByName(user.getRealName());
        flowFacadeService.startForBusiness(request);
    }

    /**
     * 单据删除时终止在跑的审批实例，避免待办里留下点进去查不到单据的任务。
     */
    private void terminateApprovalFlow(Long orderId, String reason) {
        flowFacadeService.cancelRunning(PharmacyFlowConst.PURCHASE_ORDER, String.valueOf(orderId), reason);
    }

    /**
     * 明细校验 + 金额重算
     */
    private List<BizPurchaseOrderDetail> buildDetails(List<PurchaseOrderDetailUpsertDTO> items) {
        List<BizPurchaseOrderDetail> list = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (PurchaseOrderDetailUpsertDTO i : items) {
            String batchNo = i.getBatchNo() == null ? "" : i.getBatchNo().trim();
            String key = i.getDrugId() + "|" + batchNo;
            if (!seen.add(key)) {
                throw new BusinessException("同一张订单里，同一药品同一批号只能出现一次（药品#" + i.getDrugId() + "，批号 " + batchNo + "）");
            }
            if (bizPurchaseOrderDetailMapper.countDrugById(i.getDrugId()) == 0) {
                throw new BusinessException("药品不存在或已停用，请从药品字典重新选择（药品#" + i.getDrugId() + "）");
            }
            if (i.getProductionDate() != null && i.getExpiryDate() != null
                    && i.getExpiryDate().isBefore(i.getProductionDate())) {
                throw new BusinessException("有效期不能早于生产日期（药品#" + i.getDrugId() + "，批号 " + batchNo + "）");
            }
            BizPurchaseOrderDetail d = new BizPurchaseOrderDetail();
            d.setDrugId(i.getDrugId());
            d.setQuantity(i.getQuantity());
            d.setUnitPrice(i.getUnitPrice());
            d.setAmount(i.getQuantity().multiply(i.getUnitPrice()).setScale(2, RoundingMode.HALF_UP));
            d.setBatchNo(batchNo);
            d.setProductionDate(i.getProductionDate());
            d.setExpiryDate(i.getExpiryDate());
            d.setRemark(i.getRemark());
            list.add(d);
        }
        return list;
    }

    private void insertDetails(Long orderId, List<BizPurchaseOrderDetail> details, String operator) {
        for (BizPurchaseOrderDetail d : details) {
            d.setId(null);
            d.setOrderId(orderId);
            d.setCreateBy(operator);
            d.setUpdateBy(operator);
            bizPurchaseOrderDetailMapper.insert(d);
        }
    }

    /**
     * 改单闸门（审批通过 / 已生成入库单都不许改）
     */
    private void assertOrderEditable(BizPurchaseOrder order) {
        if (order.getApprovalStatus() != null && order.getApprovalStatus() == 1) {
            throw new BusinessException("订单已审批通过，不能修改；确需修改请先驳回");
        }
        if (bizDrugInboundMapper.countActiveByPurchaseOrder(order.getOrderId()) > 0) {
            throw new BusinessException("订单已生成入库单，不能修改；如入库单有误请先取消");
        }
    }

    /**
     * 设备明细校验 + 金额重算（同型号同名称在一张单里只允许一行）
     */
    private List<BizPurchaseOrderEquipmentDetail> buildEquipmentDetails(List<PurchaseOrderEquipmentItemUpsertDTO> items) {
        List<BizPurchaseOrderEquipmentDetail> list = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (PurchaseOrderEquipmentItemUpsertDTO i : items) {
            String name = i.getEquipmentName().trim();
            String model = i.getModel() == null ? "" : i.getModel().trim();
            String key = name + "|" + model;
            if (!seen.add(key)) {
                throw new BusinessException("同一张订单里，同名称同型号的设备只能出现一次（" + name + " " + model + "）");
            }
            BizPurchaseOrderEquipmentDetail d = new BizPurchaseOrderEquipmentDetail();
            d.setEquipmentName(name);
            d.setBrand(i.getBrand());
            d.setModel(model);
            d.setCategory(i.getCategory());
            d.setQuantity(i.getQuantity());
            d.setUnitPrice(i.getUnitPrice());
            d.setAmount(i.getUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity())).setScale(2, RoundingMode.HALF_UP));
            d.setReceivedQty(0);
            d.setDeptId(i.getDeptId());
            d.setDeptName(i.getDeptName());
            d.setWarrantyMonths(i.getWarrantyMonths());
            d.setRemark(i.getRemark());
            list.add(d);
        }
        return list;
    }

    private void insertEquipmentDetails(Long orderId, List<BizPurchaseOrderEquipmentDetail> details, String operator) {
        for (BizPurchaseOrderEquipmentDetail d : details) {
            d.setId(null);
            d.setOrderId(orderId);
            d.setCreateBy(operator);
            d.setUpdateBy(operator);
            bizPurchaseOrderEquipmentDetailMapper.insert(d);
        }
    }
}