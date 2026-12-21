package com.his.patient.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.constant.DictTypeConst;
import com.his.common.exception.BusinessException;
import com.his.common.enums.CheckupAbnormalFlagEnum;
import com.his.common.enums.CheckupItemSourceEnum;
import com.his.patient.constant.CheckupFlowConst;
import com.his.spi.dto.FlowStartRequestDTO;
import com.his.spi.service.FlowFacadeService;
import com.his.spi.service.MedicalItemCatalogFacadeService;
import com.his.spi.service.MedicalTechFacadeService;
import com.his.spi.dto.CheckupTechOrderDTO;
import com.his.spi.vo.CheckupTechVOs;
import com.his.spi.service.RedisSequenceService;
import com.his.spi.service.TreatmentItemCatalogFacadeService;
import com.his.spi.vo.ItemCatalogVO;
import com.his.spi.vo.LabItemDetailVO;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.patient.dto.CheckupDTO;
import com.his.patient.entity.*;
import com.his.common.enums.CheckupStatusEnum;
import com.his.common.enums.CheckupPackageReviewStatusEnum;
import com.his.patient.mapper.*;
import com.his.patient.service.CheckupReportService;
import com.his.patient.service.CheckupService;
import com.his.patient.support.CheckupPublicHealthSupport;
import com.his.patient.vo.CheckupVO;
import com.his.common.entity.CurrentUser;
import com.his.spi.service.DictCacheService;
import com.his.spi.service.DeptScopeService;
import com.his.common.utils.UserUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 体检服务（套餐 / 登记 / 结果 / 总检）。
 */
@Service
@RequiredArgsConstructor
public class CheckupServiceImpl extends ServiceImpl<BizCheckupRecordMapper, BizCheckupRecord> implements CheckupService {

    private final DictCacheService dictCacheService;

    private final RedisSequenceService redisSequenceService;

    private final SysCheckupPackageMapper sysCheckupPackageMapper;

    private final SysCheckupPackageItemMapper sysCheckupPackageItemMapper;

    private final BizCheckupRecordMapper bizCheckupRecordMapper;

    private final BizCheckupResultMapper bizCheckupResultMapper;

    private final BizPatientMapper bizPatientMapper;

    private final DeptScopeService deptScopeService;

    private final MedicalItemCatalogFacadeService medicalItemCatalogFacadeService;

    private final TreatmentItemCatalogFacadeService treatmentItemCatalogFacadeService;

    private final CheckupReportService checkupReportService;

    private final CheckupTechSyncService checkupTechSyncService;

    private final MedicalTechFacadeService medicalTechFacadeService;

    private final FlowFacadeService flowFacadeService;

    @Override
    public List<ItemCatalogVO> selectItemList(Integer itemSource, String keyword) {
        List<ItemCatalogVO> out = new ArrayList<>();
        out.addAll(medicalItemCatalogFacadeService.listItems(itemSource, keyword));
        if (itemSource == null || itemSource == CheckupItemSourceEnum.GENERAL.getCode()) {
            out.addAll(treatmentItemCatalogFacadeService.listItems(keyword));
        }
        return out;
    }

    @Transactional(rollbackFor = Exception.class)
    public CheckupVO.PackageVO savePackage(CheckupDTO.PackageSave dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        String name = dto.getPackageName().trim();
        Long dupId = sysCheckupPackageMapper.selectIdByNameIncludeDeleted(name);
        if (dupId != null && !Objects.equals(dupId, dto.getId())) {
            throw new BusinessException("套餐名称已存在：" + name);
        }
        SysCheckupPackage p;
        boolean update = dto.getId() != null;
        if (update) {
            p = sysCheckupPackageMapper.selectById(dto.getId());
            if (p == null || p.getDelFlag() != null && p.getDelFlag() == 1) {
                throw new BusinessException("套餐不存在或已删除");
            }
            // 状态机：待审核期间价格与明细锁定，要改先撤回（撤回是 package:add 持有人的动作）
            if (isPending(p)) {
                throw new BusinessException("套餐正在审核中，请先撤回审核再修改");
            }
        } else {
            p = new SysCheckupPackage();
            p.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
            p.setCreateBy(operatorUser.getRealName());
        }
        p.setPackageName(name);
        p.setGenderLimit(dto.getGenderLimit() == null ? 0 : dto.getGenderLimit());
        p.setPrice(dto.getPrice());
        if (dto.getFloorRate() != null) {
            p.setFloorRate(dto.getFloorRate());
        }
        p.setDescription(dto.getDescription());
        p.setStatus(dto.getStatus() == null ? p.getStatus() : dto.getStatus());
        p.setRemark(dto.getRemark());
        // 状态机：任何价格/明细改动都回到草稿，重新走提交 → 审批；已生效套餐在改价审批期间不参与新登记
        p.setReviewStatus(CheckupPackageReviewStatusEnum.DRAFT.getCode());
        p.setUpdateBy(operatorUser.getRealName());
        if (update) {
            sysCheckupPackageMapper.updateById(p);
        } else {
            sysCheckupPackageMapper.insert(p);
        }
        // 明细整单替换（逻辑删旧行）。
        // 必须走 delete(wrapper)：del_flag 带 @TableLogic，updateById 生成的 SET 不会带上该列
        // （旧写法 setDelFlag(1) + updateById 静默 0 行，旧明细仍留在世，每保存一次明细翻倍，
        //   原价合计随之虚高，改价会被价格底线误挡）。
        sysCheckupPackageItemMapper.delete(new LambdaQueryWrapper<SysCheckupPackageItem>()
                .eq(SysCheckupPackageItem::getPackageId, p.getId()));
        // 明细只认项目目录：名称/编码/价格/参考范围一律按目录回填，手填值不采用
        Map<String, ItemCatalogVO> catalog = loadItemCatalog();
        BigDecimal total = BigDecimal.ZERO;
        int sort = 0;
        for (CheckupDTO.PackageSave.Item item : dto.getItems()) {
            ItemCatalogVO catalogItem = catalog.get(itemKey(item.getItemSource(), item.getItemId()));
            if (catalogItem == null) {
                throw new BusinessException("所选项目不存在或已停用，请重新选择");
            }
            SysCheckupPackageItem it = new SysCheckupPackageItem();
            it.setPackageId(p.getId());
            it.setItemSource(catalogItem.getItemSource());
            it.setItemId(catalogItem.getId());
            it.setItemCode(catalogItem.getItemCode());
            it.setItemName(catalogItem.getItemName());
            // 套餐分项分类与项目来源一一对应（1-检验 2-检查 3-一般）
            it.setItemType(catalogItem.getItemSource());
            it.setRefStandard(catalogItem.getRefStandard());
            it.setAmount(catalogItem.getPrice() == null ? BigDecimal.ZERO : catalogItem.getPrice());
            it.setSortOrder(sort++);
            it.setDelFlag(0);
            it.setCreateBy(operatorUser.getRealName());
            sysCheckupPackageItemMapper.insert(it);
            total = total.add(it.getAmount());
        }
        // 定价收口：原价=明细合计快照；套餐价不得高于原价、不得低于价格底线（原价×最低折扣率）
        BigDecimal price = p.getPrice() == null ? total : p.getPrice();
        BigDecimal floorRate = p.getFloorRate() == null ? BigDecimal.ONE : p.getFloorRate();
        if (total.signum() > 0) {
            if (price.signum() <= 0) {
                throw new BusinessException("套餐价必须大于 0");
            }
            if (price.compareTo(total) > 0) {
                throw new BusinessException("套餐价 ¥" + price.toPlainString() + " 高于项目原价合计 ¥"
                        + total.toPlainString() + "，套餐价不能高于原价");
            }
            BigDecimal floorPrice = total.multiply(floorRate).setScale(2, RoundingMode.HALF_UP);
            if (price.compareTo(floorPrice) < 0) {
                throw new BusinessException("套餐价 ¥" + price.toPlainString() + " 低于价格底线 ¥"
                        + floorPrice.toPlainString() + "（最低折扣率 "
                        + floorRate.multiply(new BigDecimal("100")).stripTrailingZeros().toPlainString()
                        + "%），请调价或先下调价格底线");
            }
            p.setDiscountRate(price.divide(total, 4, RoundingMode.HALF_UP));
        } else {
            p.setDiscountRate(BigDecimal.ONE);
        }
        p.setPrice(price);
        p.setListPrice(total);
        p.setFloorRate(floorRate);
        sysCheckupPackageMapper.updateById(p);
        return toPackageVo(p);
    }

    /**
     * 目录项键：项目来源 + 目录项目ID。套餐明细必须精确指向某一张目录表的某一条记录，
     * 只按名称或只按ID都会撞号（三张目录表 ID 各自从 1 起）。
     */
    private String itemKey(Integer itemSource, Long itemId) {
        return itemSource + ":" + itemId;
    }

    /**
     * 一次性取检验/检查/一般三段目录并按「来源+ID」建索引，保存套餐时逐条校验用。
     */
    private Map<String, ItemCatalogVO> loadItemCatalog() {
        List<ItemCatalogVO> all = selectItemList(null, null);
        Map<String, ItemCatalogVO> map = new HashMap<>();
        for (ItemCatalogVO c : all) {
            map.put(itemKey(c.getItemSource(), c.getId()), c);
        }
        return map;
    }

    public IPage<CheckupVO.PackageVO> packagePage(CheckupDTO.PackageQuery dto) {
        LambdaQueryWrapper<SysCheckupPackage> qw = new LambdaQueryWrapper<SysCheckupPackage>()
                .like(TextUtil.hasText(dto.getKeyword()), SysCheckupPackage::getPackageName, TextUtil.trimToEmpty(dto.getKeyword()))
                .eq(dto.getStatus() != null, SysCheckupPackage::getStatus, dto.getStatus())
                .eq(dto.getReviewStatus() != null, SysCheckupPackage::getReviewStatus, dto.getReviewStatus())
                .orderByDesc(SysCheckupPackage::getId);
        IPage<SysCheckupPackage> page = sysCheckupPackageMapper.selectPage(Page.of(dto.getPageNum(), dto.getPageSize()), qw);
        // 整页只拉一次目录，逐套餐比对快照原价与当前目录价合计
        Map<String, ItemCatalogVO> catalog = loadItemCatalog();
        return page.convert(p -> toPackageVo(p, catalog));
    }

    public CheckupVO.PackageVO getPackage(Long id) {
        SysCheckupPackage p = sysCheckupPackageMapper.selectById(id);
        if (p == null || p.getDelFlag() != null && p.getDelFlag() == 1) {
            throw new BusinessException("套餐不存在或已删除");
        }
        return toPackageVo(p);
    }

    // 套餐定价审核状态机

    /**
     * 提交审核：草稿/已驳回 → 待审核。提交即锁定价格与明细，登记侧仍不可选（要等审批生效）。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public CheckupVO.PackageVO submitReview(Long id) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        SysCheckupPackage p = requirePackage(id);
        Integer reviewStatus = p.getReviewStatus();
        if (reviewStatus != null && reviewStatus == CheckupPackageReviewStatusEnum.PENDING.getCode()) {
            throw new BusinessException("套餐已在审核中，请勿重复提交");
        }
        if (reviewStatus != null && reviewStatus == CheckupPackageReviewStatusEnum.EFFECTIVE.getCode()) {
            throw new BusinessException("套餐已生效，如需改价请先编辑保存（会自动回到草稿）");
        }
        if (p.getStatus() == null || p.getStatus() != 1) {
            throw new BusinessException("请先启用套餐再提交审核");
        }
        // 网关变量在清审批痕迹之前取：从未提交/审批过的算新套餐，让利额 = 原价合计 − 套餐价
        boolean firstSubmit = p.getSubmitTime() == null && p.getApproveTime() == null;
        BigDecimal listPrice = p.getListPrice() == null ? BigDecimal.ZERO : p.getListPrice();
        BigDecimal price = p.getPrice() == null ? BigDecimal.ZERO : p.getPrice();
        BigDecimal discountAmount = listPrice.subtract(price).max(BigDecimal.ZERO);
        p.setReviewStatus(CheckupPackageReviewStatusEnum.PENDING.getCode());
        p.setSubmitBy(operatorUser.getRealName());
        p.setSubmitTime(TimeUtil.nowSeconds());
        p.setApproveBy(null);
        p.setApproveTime(null);
        p.setApproveOpinion(null);
        p.setUpdateBy(operatorUser.getRealName());
        // 显式置空上一轮审批三列（updateById 默认跳过 null，旧意见会赖在待审单上）
        sysCheckupPackageMapper.update(null, new LambdaUpdateWrapper<SysCheckupPackage>()
                .eq(SysCheckupPackage::getId, p.getId())
                .set(SysCheckupPackage::getReviewStatus, p.getReviewStatus())
                .set(SysCheckupPackage::getSubmitBy, p.getSubmitBy())
                .set(SysCheckupPackage::getSubmitTime, p.getSubmitTime())
                .set(SysCheckupPackage::getApproveBy, null)
                .set(SysCheckupPackage::getApproveTime, null)
                .set(SysCheckupPackage::getApproveOpinion, null)
                .set(SysCheckupPackage::getUpdateBy, p.getUpdateBy()));
        // 进工作流：物价审核（财务科负责人 role:10058）→ 网关（新套餐 或 让利额>2000 加院领导 role:10029）→ 结束
        // 审批动作在统一待办，流程终态由 CheckupPackageFlowResultHandler 回写 review_status / 审批痕迹
        FlowStartRequestDTO request = new FlowStartRequestDTO();
        request.setFlowCode(CheckupFlowConst.CHECKUP_PACKAGE_PRICE);
        request.setBizType(CheckupFlowConst.CHECKUP_PACKAGE_PRICE);
        request.setBusinessId(String.valueOf(p.getId()));
        request.setVariableJson("{\"" + CheckupFlowConst.IS_NEW_VAR + "\":" + (firstSubmit ? 1 : 0)
                + ",\"" + CheckupFlowConst.DISCOUNT_AMOUNT_VAR + "\":" + discountAmount.toPlainString() + "}");
        request.setStartedByUserId(operatorUser.getEmployeeId());
        request.setStartedByName(operatorUser.getRealName());
        flowFacadeService.startForBusiness(request);
        return toPackageVo(p);
    }

    /**
     * 撤回审核：待审核 → 草稿，仅提交人本人可撤回；同时终止工作流里在跑的实例（待办一并取消）。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public CheckupVO.PackageVO withdrawReview(Long id) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        SysCheckupPackage p = requirePackage(id);
        if (p.getReviewStatus() == null
                || p.getReviewStatus() != CheckupPackageReviewStatusEnum.PENDING.getCode()) {
            throw new BusinessException("套餐不在待审核状态，无法撤回");
        }
        if (p.getSubmitBy() != null && !p.getSubmitBy().equals(operatorUser.getRealName())) {
            throw new BusinessException("只有提交人本人可以撤回审核");
        }
        p.setReviewStatus(CheckupPackageReviewStatusEnum.DRAFT.getCode());
        p.setSubmitBy(null);
        p.setSubmitTime(null);
        p.setUpdateBy(operatorUser.getRealName());
        sysCheckupPackageMapper.update(null, new LambdaUpdateWrapper<SysCheckupPackage>()
                .eq(SysCheckupPackage::getId, p.getId())
                .set(SysCheckupPackage::getReviewStatus, p.getReviewStatus())
                .set(SysCheckupPackage::getSubmitBy, null)
                .set(SysCheckupPackage::getSubmitTime, null)
                .set(SysCheckupPackage::getUpdateBy, p.getUpdateBy()));
        flowFacadeService.cancelRunning(CheckupFlowConst.CHECKUP_PACKAGE_PRICE, String.valueOf(p.getId()),
                "提交人撤回审核");
        return toPackageVo(p);
    }

    private SysCheckupPackage requirePackage(Long id) {
        SysCheckupPackage p = sysCheckupPackageMapper.selectById(id);
        if (p == null || p.getDelFlag() != null && p.getDelFlag() == 1) {
            throw new BusinessException("套餐不存在或已删除");
        }
        return p;
    }

    private boolean isPending(SysCheckupPackage p) {
        return p.getReviewStatus() != null && p.getReviewStatus() == CheckupPackageReviewStatusEnum.PENDING.getCode();
    }

    // 登记 / 结果 / 总检

    /**
     * 停用套餐：已停用不可再用于新登记
     */
    @Transactional(rollbackFor = Exception.class)
    public void disablePackage(Long id) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        SysCheckupPackage p = sysCheckupPackageMapper.selectById(id);
        if (p == null || p.getDelFlag() != null && p.getDelFlag() == 1) {
            throw new BusinessException("套餐不存在或已删除");
        }
        // 状态机：只有已生效套餐谈得上停用；草稿/待审/驳回本就不可用于登记
        if (p.getReviewStatus() == null
                || p.getReviewStatus() != CheckupPackageReviewStatusEnum.EFFECTIVE.getCode()) {
            throw new BusinessException("套餐未生效，无需停用");
        }
        p.setStatus(0);
        p.setUpdateBy(operatorUser.getRealName());
        sysCheckupPackageMapper.updateById(p);
    }

    @Transactional(rollbackFor = Exception.class)
    public CheckupVO.RecordVO createRecord(CheckupDTO.RecordCreate dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        SysCheckupPackage p = sysCheckupPackageMapper.selectById(dto.getPackageId());
        if (p == null || p.getDelFlag() != null && p.getDelFlag() == 1) {
            throw new BusinessException("套餐不存在或已删除");
        }
        if (p.getStatus() == null || p.getStatus() != 1) {
            throw new BusinessException("套餐已停用，不能用于新登记");
        }
        // 状态机：未审批生效的套餐不参与登记（草稿/待审/驳回一律拦截）
        if (p.getReviewStatus() == null
                || p.getReviewStatus() != CheckupPackageReviewStatusEnum.EFFECTIVE.getCode()) {
            throw new BusinessException("套餐未通过定价审核，不能用于体检登记");
        }
        BizPatient patient = bizPatientMapper.selectById(dto.getPatientId());
        if (patient == null) {
            throw new BusinessException("体检人不存在");
        }
        if (p.getGenderLimit() != null && p.getGenderLimit() > 0
                && patient.getGender() != null && !patient.getGender().equals(p.getGenderLimit())) {
            throw new BusinessException("套餐性别限制：该套餐仅适用于" + dictCacheService.getDicDataLabel(DictTypeConst.GENDER, p.getGenderLimit()));
        }
        assertNoActiveRecord(patient);
        BizCheckupRecord r = new BizCheckupRecord();
        r.setRecordNo(redisSequenceService.generateCheckupRecordNo());
        r.setDeptId(operatorUser.getDeptId());
        r.setPatientId(patient.getId());
        r.setPatientName(patient.getPatientName());
        r.setGender(patient.getGender());
        r.setAge(patient.getAge());
        r.setPhone(patient.getPhone());
        r.setPersonType(dto.getPersonType() == null ? 1 : dto.getPersonType());
        r.setPackageId(p.getId());
        r.setPackageName(p.getPackageName());
        r.setTotalAmount(p.getPrice());
        r.setCheckupDate(dto.getCheckupDate());
        r.setRecordStatus(CheckupStatusEnum.REGISTERED.getCode());
        r.setCreateBy(operatorUser.getRealName());
        r.setRemark(dto.getRemark());
        bizCheckupRecordMapper.insert(r);
        // 按套餐项目预生成结果空行
        List<SysCheckupPackageItem> items = sysCheckupPackageItemMapper.selectList(
                new LambdaQueryWrapper<SysCheckupPackageItem>()
                        .eq(SysCheckupPackageItem::getPackageId, p.getId())
                        .eq(SysCheckupPackageItem::getDelFlag, 0)
                        .orderByAsc(SysCheckupPackageItem::getSortOrder)
                        .orderByAsc(SysCheckupPackageItem::getId));
        if (items.isEmpty()) {
            throw new BusinessException("套餐没有可用项目，请先维护套餐明细");
        }
        // 检验组合展开到单项：血常规 15 项、肝功能九项 9 项……报告与结果录入都按单项走；
        // 组合没有维护明细（尿常规、空腹血糖等）时按「组合即单项」生成一行
        Map<Long, List<LabItemDetailVO>> labDetails = loadLabDetails(items);
        for (SysCheckupPackageItem item : items) {
            List<LabItemDetailVO> details = Objects.equals(CheckupItemSourceEnum.LABORATORY.getCode(), item.getItemSource())
                    ? labDetails.getOrDefault(item.getItemId(), List.of())
                    : List.of();
            if (!details.isEmpty()) {
                for (LabItemDetailVO d : details) {
                    BizCheckupResult res = new BizCheckupResult();
                    res.setRecordId(r.getId());
                    res.setItemSource(item.getItemSource());
                    res.setItemId(item.getItemId());
                    res.setItemCode(d.getItemCode());
                    res.setItemName(d.getItemName());
                    res.setGroupName(item.getItemName());
                    res.setItemType(item.getItemType());
                    res.setRefStandard(d.getReferenceRange());
                    res.setUnit(d.getUnit());
                    res.setAbnormalFlag(0);
                    res.setCreateBy(operatorUser.getRealName());
                    bizCheckupResultMapper.insert(res);
                }
                continue;
            }
            BizCheckupResult res = new BizCheckupResult();
            res.setRecordId(r.getId());
            res.setItemSource(item.getItemSource());
            res.setItemId(item.getItemId());
            res.setItemCode(item.getItemCode());
            res.setItemName(item.getItemName());
            res.setGroupName(item.getItemName());
            res.setItemType(item.getItemType());
            res.setRefStandard(item.getRefStandard());
            res.setUnit(null);
            res.setAbnormalFlag(0);
            res.setCreateBy(operatorUser.getRealName());
            bizCheckupResultMapper.insert(res);
        }
        // B 期：套餐里的检验/检查项目直接下医技执行单，结果由医技审核后回填，
        // 体检侧不再手工重录一遍；一般检查（itemSource=3）仍由体检医生录。
        createTechOrders(r, items, operatorUser);
        return toRecordVo(r, false);
    }

    /**
     * 同一体检人只能有一条在办体检单。
     *
     * <p>登记按钮重复点、前台换了个套餐又登一遍、昨天登了今天再登，出来的都是两张单子，
     * 且都挂在同一个患者身上——页面上看就是「同一个人两条一模一样的体检登记」。
     * 真实体检中心的做法是「一人一单，复查开新的体检周期」，所以这里按状态收口：
     * 已出报告(4)的历史单不拦（隔年体检、复查都要能再登记），其余状态一律拦下。</p>
     */
    private void assertNoActiveRecord(BizPatient patient) {
        List<BizCheckupRecord> active = bizCheckupRecordMapper.selectList(
                new LambdaQueryWrapper<BizCheckupRecord>()
                        .eq(BizCheckupRecord::getPatientId, patient.getId())
                        .eq(BizCheckupRecord::getDelFlag, 0)
                        .ne(BizCheckupRecord::getRecordStatus, CheckupStatusEnum.REPORTED.getCode())
                        .orderByDesc(BizCheckupRecord::getId));
        if (active.isEmpty()) {
            return;
        }
        BizCheckupRecord exist = active.get(0);
        String date = exist.getCheckupDate() == null ? "" : "，体检日期 " + exist.getCheckupDate();
        throw new BusinessException("该体检人已有未出报告的体检登记（" + exist.getRecordNo() + date
                + "，当前" + CheckupStatusEnum.getLabelOrUnknown(exist.getRecordStatus())
                + "），请继续这一单，或删除后再重新登记");
    }

    /**
     * 套餐检验/检查项目 → 医技执行单，并把回执挂到对应结果行。
     *
     * <p>一个检验组合（如血常规）只下一张执行单，组合内的单项结果行共享同一条医技记录，
     * 回填时按检验明细编码逐行匹配。</p>
     */
    private void createTechOrders(BizCheckupRecord record, List<SysCheckupPackageItem> items, CurrentUser operator) {
        List<Long> recordIds = List.of(record.getId());
        List<BizCheckupResult> rows = bizCheckupResultMapper.selectList(new LambdaQueryWrapper<BizCheckupResult>()
                .in(BizCheckupResult::getRecordId, recordIds)
                .eq(BizCheckupResult::getDelFlag, 0));

        List<CheckupTechOrderDTO.Item> techItems = new ArrayList<>();
        for (SysCheckupPackageItem item : items) {
            if (item.getItemId() == null || item.getItemSource() == null) {
                continue;
            }
            if (!Objects.equals(item.getItemSource(), CheckupItemSourceEnum.LABORATORY.getCode())
                    && !Objects.equals(item.getItemSource(), CheckupItemSourceEnum.INSPECTION.getCode())) {
                continue;
            }
            CheckupTechOrderDTO.Item techItem = new CheckupTechOrderDTO.Item();
            techItem.setItemSource(item.getItemSource());
            techItem.setItemId(item.getItemId());
            techItem.setItemCode(item.getItemCode());
            techItem.setItemName(item.getItemName());
            techItem.setPrice(item.getAmount());
            techItems.add(techItem);
        }
        Map<String, CheckupTechVOs.OrderResult> orders = new HashMap<>();
        if (!techItems.isEmpty()) {
            CheckupTechOrderDTO dto = new CheckupTechOrderDTO();
            dto.setCheckupRecordId(record.getId());
            dto.setPatientId(record.getPatientId());
            dto.setPatientName(record.getPatientName());
            dto.setGender(record.getGender());
            dto.setAge(record.getAge());
            dto.setCheckupDate(record.getCheckupDate());
            dto.setApplyDeptName("体检中心");
            dto.setApplyDoctorName(operator.getRealName());
            dto.setItems(techItems);
            for (CheckupTechVOs.OrderResult order : medicalTechFacadeService.createCheckupTechOrders(dto)) {
                orders.put(order.getItemSource() + ":" + order.getItemId(), order);
            }
        }

        for (BizCheckupResult row : rows) {
            row.setResultSource(1);
            row.setPublicHealthFlag(CheckupPublicHealthSupport.isPublicHealth(row.getItemCode(), row.getItemName()) ? 1 : 0);
            CheckupTechVOs.OrderResult order = orders.get(row.getItemSource() + ":" + row.getItemId());
            if (order != null) {
                row.setTechRecordId(order.getTechRecordId());
                row.setTechRecordNo(order.getTechRecordNo());
                row.setTechRecordType(order.getTechRecordType());
                row.setTechRecordStatus(order.getTechRecordStatus());
            }
            bizCheckupResultMapper.updateById(row);
        }
    }

    /**
     * 一次取齐套餐里全部检验组合的单项明细（按组合ID分组）；无检验项时不发请求。
     */
    private Map<Long, List<LabItemDetailVO>> loadLabDetails(List<SysCheckupPackageItem> items) {
        List<Long> labIds = items.stream()
                .filter(it -> Objects.equals(CheckupItemSourceEnum.LABORATORY.getCode(), it.getItemSource()))
                .map(SysCheckupPackageItem::getItemId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (labIds.isEmpty()) {
            return Map.of();
        }
        return medicalItemCatalogFacadeService.listLaboratoryDetails(labIds).stream()
                .collect(Collectors.groupingBy(LabItemDetailVO::getLaboratoryItemId));
    }

    public IPage<CheckupVO.RecordVO> recordPage(CheckupDTO.RecordQuery dto) {
        LambdaQueryWrapper<BizCheckupRecord> qw = new LambdaQueryWrapper<BizCheckupRecord>()
                .and(TextUtil.hasText(dto.getKeyword()), w -> w
                        .like(BizCheckupRecord::getPatientName, TextUtil.trimToEmpty(dto.getKeyword()))
                        .or().like(BizCheckupRecord::getRecordNo, TextUtil.trimToEmpty(dto.getKeyword())))
                .eq(dto.getRecordStatus() != null, BizCheckupRecord::getRecordStatus, dto.getRecordStatus())
                .eq(dto.getPersonType() != null, BizCheckupRecord::getPersonType, dto.getPersonType())
                .eq(dto.getCheckupDate() != null, BizCheckupRecord::getCheckupDate, dto.getCheckupDate());
        // 只看有异常/待查：结果明细里存在标志非 0 的行（静态子查询，不接收入参）
        if (Boolean.TRUE.equals(dto.getAbnormalOnly())) {
            qw.inSql(BizCheckupRecord::getId,
                    "SELECT record_id FROM biz_checkup_result WHERE del_flag = 0 AND abnormal_flag <> 0");
        }
        // 报告状态过滤：登记状态与报告状态是两套口径，列表要能单独按「待审核/已退回」筛
        if (dto.getReportStatus() != null) {
            qw.inSql(BizCheckupRecord::getId,
                    "SELECT record_id FROM biz_checkup_report WHERE del_flag = 0 AND report_status = "
                            + dto.getReportStatus());
        }
        // 受限岗位按授权科室行级收口；全院角色（data_scope=1）不收口
        if (deptScopeService.isScoped()) {
            qw.in(BizCheckupRecord::getDeptId, deptScopeService.allowedDeptIds());
        }
        qw.orderByDesc(BizCheckupRecord::getCheckupDate)
                .orderByDesc(BizCheckupRecord::getId);
        IPage<BizCheckupRecord> page = bizCheckupRecordMapper.selectPage(Page.of(dto.getPageNum(), dto.getPageSize()), qw);
        // 列表行上的项目数/异常数/待查数按明细现算：已出报告的记录用来决定「查看报告」是否带异常标记
        List<Long> recordIds = page.getRecords().stream().map(BizCheckupRecord::getId).collect(Collectors.toList());
        Map<Long, List<BizCheckupResult>> resultsByRecord = new HashMap<>();
        if (!recordIds.isEmpty()) {
            resultsByRecord = bizCheckupResultMapper.selectList(new LambdaQueryWrapper<BizCheckupResult>()
                            .in(BizCheckupResult::getRecordId, recordIds)
                            .eq(BizCheckupResult::getDelFlag, 0))
                    .stream().collect(Collectors.groupingBy(BizCheckupResult::getRecordId));
        }
        Map<Long, List<BizCheckupResult>> grouped = resultsByRecord;
        return page.convert(r -> {
            CheckupVO.RecordVO vo = fillResultCounts(toRecordVo(r, false), grouped.getOrDefault(r.getId(), List.of()));
            checkupReportService.fillRecord(vo, r);
            return vo;
        });
    }

    @Override
    public CheckupVO.RecordVO getReport(Long recordId) {
        BizCheckupRecord r = bizCheckupRecordMapper.selectById(recordId);
        if (r == null || r.getDelFlag() != null && r.getDelFlag() == 1) {
            throw new BusinessException("体检登记不存在或已删除");
        }
        deptScopeService.assertDeptAccessible(r.getDeptId());
        if (r.getRecordStatus() != CheckupStatusEnum.REPORTED.getCode()) {
            throw new BusinessException("该体检尚未出具报告");
        }
        return toRecordVo(r, true);
    }

    public IPage<CheckupVO.RecordVO> myRecords(Long patientId, int pageNum, int pageSize) {
        if (patientId == null) {
            return Page.of(pageNum, pageSize);
        }
        LambdaQueryWrapper<BizCheckupRecord> qw = new LambdaQueryWrapper<BizCheckupRecord>()
                .eq(BizCheckupRecord::getPatientId, patientId)
                .eq(BizCheckupRecord::getDelFlag, 0)
                .orderByDesc(BizCheckupRecord::getCheckupDate)
                .orderByDesc(BizCheckupRecord::getId);
        IPage<BizCheckupRecord> page = bizCheckupRecordMapper.selectPage(Page.of(pageNum, pageSize), qw);
        return page.convert(r -> toRecordVo(r, false));
    }

    public CheckupVO.RecordVO getRecord(Long id) {
        BizCheckupRecord r = bizCheckupRecordMapper.selectById(id);
        if (r == null || r.getDelFlag() != null && r.getDelFlag() == 1) {
            throw new BusinessException("体检登记不存在或已删除");
        }
        deptScopeService.assertDeptAccessible(r.getDeptId());
        // 打开详情先拉一次医技结果：检技审核过的结论在这里落到体检结果行
        checkupTechSyncService.syncRecord(r.getId());
        r = bizCheckupRecordMapper.selectById(r.getId());
        return toRecordVo(r, true);
    }

    /**
     * 单项结果录入：已出报告（4）禁改；录入时状态 1/2 → 2
     */
    @Transactional(rollbackFor = Exception.class)
    public CheckupVO.ResultVO saveResult(CheckupDTO.ResultSave dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizCheckupResult res = bizCheckupResultMapper.selectById(dto.getResultId());
        if (res == null || res.getDelFlag() != null && res.getDelFlag() == 1) {
            throw new BusinessException("结果行不存在或已删除");
        }
        BizCheckupRecord r = bizCheckupRecordMapper.selectById(res.getRecordId());
        if (r == null || r.getDelFlag() != null && r.getDelFlag() == 1) {
            throw new BusinessException("体检登记不存在或已删除");
        }
        deptScopeService.assertDeptAccessible(r.getDeptId());
        if (r.getRecordStatus() == CheckupStatusEnum.REPORTED.getCode()) {
            throw new BusinessException("已出报告，结果禁止修改");
        }
        res.setResultValue(dto.getResultValue());
        res.setAbnormalFlag(dto.getAbnormalFlag() == null ? 0 : dto.getAbnormalFlag());
        res.setSummaryText(dto.getSummaryText());
        res.setCheckerName(dto.getCheckerName());
        res.setResultTime(TimeUtil.nowSeconds());
        res.setResultSource(1);
        // 防疫/传染病项目打标：签发时无有效报卡会被硬拦，不能靠医生记得
        res.setPublicHealthFlag(CheckupPublicHealthSupport.isPublicHealth(res.getItemCode(), res.getItemName()) ? 1 : 0);
        res.setUpdateBy(operatorUser.getRealName());
        bizCheckupResultMapper.updateById(res);
        if (r.getRecordStatus() == CheckupStatusEnum.REGISTERED.getCode()) {
            r.setRecordStatus(CheckupStatusEnum.IN_PROGRESS.getCode());
            r.setUpdateBy(operatorUser.getRealName());
            bizCheckupRecordMapper.updateById(r);
        }
        // 结果录齐即推进到 3-待总检（并补报告草稿），不再依赖有人打开详情页
        checkupReportService.markFinishedIfComplete(r, operatorUser.getRealName());
        return toResultVo(res);
    }

    /**
     * 总检提交：写结论/建议 → 报告进入待审核，由另一名医师终审签发。
     *
     * <p>这里不再直接把登记置 4——「结果齐」和「报告已出」是两件事，中间的审核环节不能省。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public CheckupVO.RecordVO conclude(CheckupDTO.Conclusion dto) {
        BizCheckupRecord r = bizCheckupRecordMapper.selectById(dto.getRecordId());
        if (r == null || r.getDelFlag() != null && r.getDelFlag() == 1) {
            throw new BusinessException("体检登记不存在或已删除");
        }
        deptScopeService.assertDeptAccessible(r.getDeptId());
        return checkupReportService.submit(dto);
    }

    /**
     * 开始体检：1 → 2（仅推进状态）
     */
    @Transactional(rollbackFor = Exception.class)
    public void startCheckup(Long recordId) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizCheckupRecord r = bizCheckupRecordMapper.selectById(recordId);
        if (r == null || r.getDelFlag() != null && r.getDelFlag() == 1) {
            throw new BusinessException("体检登记不存在或已删除");
        }
        deptScopeService.assertDeptAccessible(r.getDeptId());
        if (r.getRecordStatus() != CheckupStatusEnum.REGISTERED.getCode()) {
            throw new BusinessException("只有已登记状态可以开始体检");
        }
        r.setRecordStatus(CheckupStatusEnum.IN_PROGRESS.getCode());
        r.setUpdateBy(operatorUser.getRealName());
        bizCheckupRecordMapper.updateById(r);
    }

    // 转换

    /**
     * 删除登记：仅 1 已登记可删；软删
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteRecord(Long recordId) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizCheckupRecord r = bizCheckupRecordMapper.selectById(recordId);
        if (r == null || r.getDelFlag() != null && r.getDelFlag() == 1) {
            throw new BusinessException("体检登记不存在或已删除");
        }
        deptScopeService.assertDeptAccessible(r.getDeptId());
        if (r.getRecordStatus() != CheckupStatusEnum.REGISTERED.getCode()) {
            throw new BusinessException("已开始的体检登记不能删除");
        }
        r.setDelFlag(1);
        r.setUpdateBy(operatorUser.getRealName());
        bizCheckupRecordMapper.updateById(r);
        // 联动的医技执行单同步作废，不留孤儿单据占着检查/检验工作站的队列
        medicalTechFacadeService.cancelCheckupTechOrders(recordId, "体检登记删除");
    }

    private CheckupVO.PackageVO toPackageVo(SysCheckupPackage p) {
        return toPackageVo(p, loadItemCatalog());
    }

    /**
     * 套餐转 VO，并按「项目目录实时价」比对快照：算出当前目录价合计与是否过期。
     * 套餐明细金额/原价是保存时的快照，目录调价不回刷，所以每次查看都现算一遍给前端提示。
     */
    private CheckupVO.PackageVO toPackageVo(SysCheckupPackage p, Map<String, ItemCatalogVO> catalog) {
        CheckupVO.PackageVO vo = new CheckupVO.PackageVO();
        vo.setId(p.getId());
        vo.setPackageName(p.getPackageName());
        vo.setPackageCode(p.getPackageCode());
        vo.setGenderLimit(p.getGenderLimit());
        vo.setPrice(p.getPrice());
        vo.setListPrice(p.getListPrice());
        vo.setDiscountRate(p.getDiscountRate());
        vo.setFloorRate(p.getFloorRate());
        if (p.getListPrice() != null && p.getFloorRate() != null) {
            vo.setFloorPrice(p.getListPrice().multiply(p.getFloorRate()).setScale(2, RoundingMode.HALF_UP));
        }
        vo.setDescription(p.getDescription());
        vo.setStatus(p.getStatus());
        vo.setReviewStatus(p.getReviewStatus() == null
                ? CheckupPackageReviewStatusEnum.DRAFT.getCode() : p.getReviewStatus());
        vo.setReviewStatusText(CheckupPackageReviewStatusEnum.getLabel(vo.getReviewStatus()));
        vo.setSubmitBy(p.getSubmitBy());
        vo.setSubmitTime(p.getSubmitTime());
        vo.setApproveBy(p.getApproveBy());
        vo.setApproveTime(p.getApproveTime());
        vo.setApproveOpinion(p.getApproveOpinion());
        vo.setEffective(vo.getReviewStatus() == CheckupPackageReviewStatusEnum.EFFECTIVE.getCode()
                && p.getStatus() != null && p.getStatus() == 1);
        vo.setRemark(p.getRemark());
        List<SysCheckupPackageItem> itemRows = sysCheckupPackageItemMapper.selectList(new LambdaQueryWrapper<SysCheckupPackageItem>()
                .eq(SysCheckupPackageItem::getPackageId, p.getId())
                .eq(SysCheckupPackageItem::getDelFlag, 0)
                .orderByAsc(SysCheckupPackageItem::getSortOrder)
                .orderByAsc(SysCheckupPackageItem::getId));
        BigDecimal currentTotal = BigDecimal.ZERO;
        boolean outdated = false;
        List<CheckupVO.PackageItemVO> itemVos = new ArrayList<>(itemRows.size());
        for (SysCheckupPackageItem it : itemRows) {
            CheckupVO.PackageItemVO iv = new CheckupVO.PackageItemVO();
            iv.setId(it.getId());
            iv.setItemSource(it.getItemSource());
            iv.setItemId(it.getItemId());
            iv.setItemCode(it.getItemCode());
            iv.setItemName(it.getItemName());
            iv.setItemType(it.getItemType());
            iv.setRefStandard(it.getRefStandard());
            iv.setAmount(it.getAmount());
            ItemCatalogVO c = it.getItemSource() == null || it.getItemId() == null ? null
                    : catalog.get(itemKey(it.getItemSource(), it.getItemId()));
            if (c == null) {
                // 目录项已停用/删除：快照金额照计，但必须提示原价已过期
                outdated = true;
                currentTotal = currentTotal.add(it.getAmount() == null ? BigDecimal.ZERO : it.getAmount());
                iv.setAmountChanged(true);
            } else {
                BigDecimal cur = c.getPrice() == null ? BigDecimal.ZERO : c.getPrice();
                iv.setCurrentAmount(cur);
                boolean changed = it.getAmount() == null || it.getAmount().compareTo(cur) != 0;
                iv.setAmountChanged(changed);
                if (changed) {
                    outdated = true;
                }
                currentTotal = currentTotal.add(cur);
            }
            itemVos.add(iv);
        }
        currentTotal = currentTotal.setScale(2, RoundingMode.HALF_UP);
        vo.setCurrentListPrice(currentTotal);
        vo.setItems(itemVos);
        // 明细逐项没变但原价快照本身与合计对不上（历史脏数据），同样算过期
        BigDecimal snapshotTotal = vo.getListPrice() == null ? BigDecimal.ZERO : vo.getListPrice();
        if (snapshotTotal.compareTo(currentTotal) != 0) {
            outdated = true;
        }
        vo.setPriceOutdated(outdated);
        return vo;
    }

    private CheckupVO.RecordVO toRecordVo(BizCheckupRecord r, boolean withResults) {
        CheckupVO.RecordVO vo = new CheckupVO.RecordVO();
        vo.setId(r.getId());
        vo.setRecordNo(r.getRecordNo());
        vo.setPatientId(r.getPatientId());
        vo.setPatientName(r.getPatientName());
        vo.setGender(r.getGender());
        vo.setAge(r.getAge());
        vo.setPhone(r.getPhone());
        vo.setPersonType(r.getPersonType());
        vo.setPackageId(r.getPackageId());
        vo.setPackageName(r.getPackageName());
        vo.setTotalAmount(r.getTotalAmount());
        vo.setCheckupDate(r.getCheckupDate());
        vo.setRecordStatus(r.getRecordStatus());
        vo.setConclusion(r.getConclusion());
        vo.setDoctorName(r.getDoctorName());
        vo.setReportTime(r.getReportTime());
        vo.setRemark(r.getRemark());
        if (withResults) {
            vo.setResults(bizCheckupResultMapper.selectList(new LambdaQueryWrapper<BizCheckupResult>()
                            .eq(BizCheckupResult::getRecordId, r.getId())
                            .eq(BizCheckupResult::getDelFlag, 0)
                            .orderByAsc(BizCheckupResult::getItemType)
                            .orderByAsc(BizCheckupResult::getId))
                    .stream().map(this::toResultVo).collect(Collectors.toList()));
            checkupReportService.fillRecord(vo, r);
        }
        return vo;
    }

    /**
     * 体检登记列表行：项目数/异常数/待查数在内存里按该记录的结果行现算
     */
    private CheckupVO.RecordVO fillResultCounts(CheckupVO.RecordVO vo, List<BizCheckupResult> results) {
        // 组数 = 套餐项目数：检验组合拆单项后行数会变多，列表要同时给出「几组 / 几项」
        vo.setGroupCount((int) results.stream()
                .map(it -> TextUtil.hasText(it.getGroupName()) ? it.getGroupName() : it.getItemName())
                .filter(Objects::nonNull)
                .distinct()
                .count());
        vo.setItemCount(results.size());
        vo.setAbnormalCount((int) results.stream()
                .filter(it -> Objects.equals(it.getAbnormalFlag(), CheckupAbnormalFlagEnum.ABNORMAL.getCode()))
                .count());
        vo.setPendingCount((int) results.stream()
                .filter(it -> Objects.equals(it.getAbnormalFlag(), CheckupAbnormalFlagEnum.PENDING.getCode()))
                .count());
        return vo;
    }

    private CheckupVO.ResultVO toResultVo(BizCheckupResult res) {
        CheckupVO.ResultVO vo = new CheckupVO.ResultVO();
        vo.setId(res.getId());
        vo.setItemSource(res.getItemSource());
        vo.setItemId(res.getItemId());
        vo.setItemCode(res.getItemCode());
        vo.setItemName(res.getItemName());
        vo.setGroupName(res.getGroupName());
        vo.setItemType(res.getItemType());
        vo.setRefStandard(res.getRefStandard());
        vo.setUnit(res.getUnit());
        vo.setResultValue(res.getResultValue());
        vo.setAbnormalFlag(res.getAbnormalFlag());
        vo.setSummaryText(res.getSummaryText());
        vo.setCheckerName(res.getCheckerName());
        vo.setResultTime(res.getResultTime());
        vo.setTechRecordId(res.getTechRecordId());
        vo.setTechRecordType(res.getTechRecordType());
        vo.setTechRecordNo(res.getTechRecordNo());
        vo.setTechRecordStatus(res.getTechRecordStatus());
        vo.setResultSource(res.getResultSource());
        vo.setPublicHealthFlag(res.getPublicHealthFlag());
        return vo;
    }

    /**
     * 总检前置校验复用：全部明细已录（resultValue 非空）才算 3 已完成 —— 在读接口里顺带判定并落状态
     */
    public CheckupVO.RecordVO refreshFinishStatus(Long recordId) {
        BizCheckupRecord r = bizCheckupRecordMapper.selectById(recordId);
        if (r == null || r.getDelFlag() != null && r.getDelFlag() == 1) {
            throw new BusinessException("体检登记不存在或已删除");
        }
        deptScopeService.assertDeptAccessible(r.getDeptId());
        checkupTechSyncService.syncRecord(recordId);
        r = bizCheckupRecordMapper.selectById(recordId);
        return toRecordVo(r, true);
    }
}


