package com.his.charge.controller;

import com.his.common.base.PageResult;
import com.his.common.base.Result;
import com.his.charge.dto.PolicyPriceChangeDTO;
import com.his.charge.dto.PolicyPriceStatusDTO;
import com.his.charge.dto.PriceChangeDTO;
import com.his.charge.dto.PriceFilingPublishDTO;
import com.his.charge.dto.PriceFilingQueryDTO;
import com.his.charge.dto.PriceFilingUpsertDTO;
import com.his.charge.dto.PriceFloatApplyDTO;
import com.his.charge.dto.PriceFloatAuditDTO;
import com.his.charge.dto.PriceFloatQueryDTO;
import com.his.charge.dto.PriceFloatRangeDTO;
import com.his.charge.dto.PriceHistoryPageQueryDTO;
import com.his.charge.dto.PricePageQueryDTO;
import com.his.charge.service.ChargePolicyPriceService;
import com.his.charge.service.PriceFilingService;
import com.his.charge.service.PriceFloatService;
import com.his.charge.service.PriceService;
import com.his.charge.vo.PolicyPriceAdminVO;
import com.his.charge.vo.PriceChangeHistoryVO;
import com.his.charge.vo.PriceFilingVO;
import com.his.charge.vo.PriceFloatApplyVO;
import com.his.charge.vo.PriceItemVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 价格管理控制器
 */
@Tag(name = "价格管理")
@RestController
@RequestMapping("/system/price")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('finance:price:list')")
public class PriceController {

    private final PriceService priceService;
    private final ChargePolicyPriceService chargePolicyPriceService;
    private final PriceFloatService priceFloatService;
    private final PriceFilingService priceFilingService;

    /**
     * 按项目类型分页查询价表行：关键字命中项目编码或名称，可按启停状态过滤。
     * 用于价格管理页各类型页签下的价表列表与查询卡。
     */
    @Operation(summary = "分页查询价格（按项目类型）")
    @PostMapping("/listPage")
    public Result<PageResult<PriceItemVO>> listPage(@Valid @RequestBody PricePageQueryDTO queryDTO) {
        return Result.success(priceService.listPage(queryDTO));
    }

    /**
     * 调价：不是直接改价，而是发起一张「直接调价单」，按幅度命中审批层级，
     * 审批通过后才回写价表并写调价历史。返回单号（字符串，避免雪花 ID 到 JS 丢精度）。
     */
    @PreAuthorize("hasAuthority('finance:price:edit')")
    @Operation(summary = "发起调价单（审批通过后生效）")
    @PostMapping("/changePrice")
    public Result<String> changePrice(@Valid @RequestBody PriceChangeDTO changeDTO) {
        Long applyId = priceFloatService.saveDirect(changeDTO.getItemType(), changeDTO.getItemId(),
                changeDTO.getNewPrice(), changeDTO.getBasisDoc(), changeDTO.getReason());
        return Result.success(String.valueOf(applyId));
    }

    /**
     * 调价历史分页：按项目类型与关键字收口，时间倒序。
     * 用于价格管理页「调价历史」页签的追溯查询。
     */
    @Operation(summary = "分页查询调价历史")
    @PostMapping("/historyListPage")
    public Result<PageResult<PriceChangeHistoryVO>> historyListPage(@Valid @RequestBody PriceHistoryPageQueryDTO queryDTO) {
        return Result.success(priceService.historyListPage(queryDTO));
    }

    /**
     * 五类价表（药品、耗材、检查、检验、治疗）行数的合计数。
     * 用于价格管理页进入时读取价表规模。
     */
    @Operation(summary = "价表总条数（5 类合计）")
    @GetMapping("/summary")
    public Result<Long> summary() {
        return Result.success(priceService.countAll());
    }

    // ---------- 政策价（诊查费等政策类项目，价格权威在 sys_charge_policy_price） ----------

    /**
     * 政策价列表：全部政策 × 档位平铺，政策内按档位码排。
     * 用于价格管理页「政策价」页签列表。
     */
    @Operation(summary = "政策价列表（政策×档位）")
    @GetMapping("/policyList")
    public Result<List<PolicyPriceAdminVO>> policyList() {
        return Result.success(chargePolicyPriceService.listAdmin());
    }

    /**
     * 政策价调价：更新全额（可选加收额），写调价历史（itemType=POLICY）。
     * 运行时取价每次实时查库，保存即生效。
     */
    @PreAuthorize("hasAuthority('finance:price:edit')")
    @Operation(summary = "政策价调价（更新价格并记录调价历史）")
    @PostMapping("/policyChangePrice")
    public Result<PolicyPriceAdminVO> policyChangePrice(@Valid @RequestBody PolicyPriceChangeDTO changeDTO) {
        return Result.success(chargePolicyPriceService.changePrice(changeDTO));
    }

    /**
     * 政策价档位启停：停用后运行时按「缺行」降级（急诊不记账不拦人、门诊回退枚举兜底价）。
     */
    @PreAuthorize("hasAuthority('finance:price:edit')")
    @Operation(summary = "政策价档位启停")
    @PostMapping("/policyChangeStatus")
    public Result<Void> policyChangeStatus(@Valid @RequestBody PolicyPriceStatusDTO statusDTO) {
        chargePolicyPriceService.changeStatus(statusDTO);
        return Result.success();
    }

    // ---------- 政府指导价浮动定价（省定基准 → 院内浮动 → 审批生效，sql/523） ----------

    /**
     * 浮动定价申请单分页：可按项目类型、状态、单号/项目关键字过滤。
     * 用于价格管理页「浮动定价」页签列表与待审批单跟踪。
     */
    @Operation(summary = "浮动定价申请单分页")
    @PostMapping("/floatListPage")
    public Result<PageResult<PriceFloatApplyVO>> floatListPage(@Valid @RequestBody PriceFloatQueryDTO queryDTO) {
        return Result.success(priceFloatService.listPage(queryDTO));
    }

    /**
     * 浮动定价申请单详情：含区间上下界与浮动幅度，供审批人核对是否越权。
     * <p>workflow:biz:read 是「审批人看单」码：院领导只在统一待办里审超 5% 幅度的调价单，
     * 不持有收费与结算菜单，详情接口不能只认物价岗的 list 码。</p>
     */
    @PreAuthorize("hasAnyAuthority('finance:price:list','workflow:biz:read')")
    @Operation(summary = "浮动定价申请单详情")
    @GetMapping("/floatDetail/{id}")
    public Result<PriceFloatApplyVO> floatDetail(@PathVariable Long id) {
        return Result.success(priceFloatService.detail(id));
    }

    /**
     * 保存浮动定价草稿：服务端按价表现值取基准价与区间做校验，超区间直接拒收。
     */
    @PreAuthorize("hasAuthority('finance:price:edit')")
    @Operation(summary = "保存浮动定价草稿")
    @PostMapping("/floatSave")
    public Result<String> floatSave(@Valid @RequestBody PriceFloatApplyDTO applyDTO) {
        // 雪花 ID 超出 JS 安全整数范围，出参一律转字符串，避免前端拿到被截断的 ID
        return Result.success(String.valueOf(priceFloatService.save(applyDTO)));
    }

    /**
     * 提交审批：草稿 → 待审批。
     */
    @PreAuthorize("hasAuthority('finance:price:edit')")
    @Operation(summary = "提交浮动定价审批")
    @PostMapping("/floatSubmit")
    public Result<Void> floatSubmit(@RequestParam Long id) {
        priceFloatService.submit(id);
        return Result.success();
    }

    /**
     * 撤回：草稿 / 待审批 → 已撤回，价格不变。
     */
    @PreAuthorize("hasAuthority('finance:price:edit')")
    @Operation(summary = "撤回浮动定价申请")
    @PostMapping("/floatWithdraw")
    public Result<Void> floatWithdraw(@RequestParam Long id) {
        priceFloatService.withdraw(id);
        return Result.success();
    }

    /**
     * 审批：通过则回写执行价并写调价历史，驳回则不动价格（驳回必须填意见）。
     */
    @PreAuthorize("hasAuthority('finance:price:approve')")
    @Operation(summary = "浮动定价审批")
    @PostMapping("/floatAudit")
    public Result<Void> floatAudit(@Valid @RequestBody PriceFloatAuditDTO auditDTO) {
        priceFloatService.audit(auditDTO);
        return Result.success();
    }

    /**
     * 维护价格属性与浮动区间：物价员按省级价格文件录入基准价、上下浮动幅度。
     */
    @PreAuthorize("hasAuthority('finance:price:edit')")
    @Operation(summary = "维护价格属性与浮动区间")
    @PostMapping("/floatRange")
    public Result<Void> floatRange(@Valid @RequestBody PriceFloatRangeDTO rangeDTO) {
        priceFloatService.saveFloatRange(rangeDTO);
        return Result.success();
    }

    /**
     * 待审批单据数：价格页页签角标用，审批岗登录即可见有多少单在等。
     */
    @Operation(summary = "待审批调价单数")
    @GetMapping("/floatPendingCount")
    public Result<Long> floatPendingCount() {
        return Result.success(priceFloatService.countPending());
    }

    // ---------- 市场调节价备案与公示（体检套餐等，sql/523） ----------

    /**
     * 备案件分页：可按标的类型、状态、件号/标的关键字过滤。
     */
    @Operation(summary = "市场调节价备案件分页")
    @PostMapping("/filingListPage")
    public Result<PageResult<PriceFilingVO>> filingListPage(@Valid @RequestBody PriceFilingQueryDTO queryDTO) {
        return Result.success(priceFilingService.listPage(queryDTO));
    }

    /**
     * 备案件详情。
     */
    @Operation(summary = "市场调节价备案件详情")
    @GetMapping("/filingDetail/{id}")
    public Result<PriceFilingVO> filingDetail(@PathVariable Long id) {
        return Result.success(priceFilingService.detail(id));
    }

    /**
     * 备案登记：录入机关回执（备案机关、编号、日期），自动锁价 12 个月。
     */
    @PreAuthorize("hasAuthority('finance:price:edit')")
    @Operation(summary = "市场调节价备案登记")
    @PostMapping("/filingSave")
    public Result<String> filingSave(@Valid @RequestBody PriceFilingUpsertDTO upsertDTO) {
        // 同上：主键以字符串出参
        return Result.success(String.valueOf(priceFilingService.save(upsertDTO)));
    }

    /**
     * 公示：登记渠道与公示期，服务端校验不少于 7 个工作日。
     */
    @PreAuthorize("hasAuthority('finance:price:edit')")
    @Operation(summary = "市场调节价公示")
    @PostMapping("/filingPublish")
    public Result<Void> filingPublish(@Valid @RequestBody PriceFilingPublishDTO publishDTO) {
        priceFilingService.publish(publishDTO);
        return Result.success();
    }

    /**
     * 公示期满置生效：未过公示期不允许生效。
     */
    @PreAuthorize("hasAuthority('finance:price:edit')")
    @Operation(summary = "备案件公示期满生效")
    @PostMapping("/filingEffect")
    public Result<Void> filingEffect(@RequestParam Long id) {
        priceFilingService.effect(id);
        return Result.success();
    }

    /**
     * 作废备案件：价格调整或套餐下线时置为失效。
     */
    @PreAuthorize("hasAuthority('finance:price:edit')")
    @Operation(summary = "备案件作废")
    @PostMapping("/filingExpire")
    public Result<Void> filingExpire(@RequestParam Long id,
                                     @RequestParam(required = false) String remark) {
        priceFilingService.expire(id, remark);
        return Result.success();
    }
}
