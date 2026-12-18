package com.his.inpatient.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.common.base.Result;
import com.his.common.constant.InpatientOpsRoleConst;
import com.his.inpatient.dto.*;
import com.his.spi.dto.InpatientAdmitDTO;
import com.his.inpatient.service.DischargeArchiveService;
import com.his.inpatient.service.InpatientService;
import com.his.inpatient.vo.*;
import com.his.spi.vo.BedVO;
import com.his.spi.vo.WardVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 住院管理（第 1 期：入出院闭环 + 病案首页）
 */
@Tag(name = "住院管理")
@RestController
@RequestMapping("/patient/inpatient")
@RequiredArgsConstructor
public class InpatientController {

    /**
     * 住院参照数据的读权限持有者：入出院/会诊/手术/转科/输血/摆药 六类页面各自的 list 码任一即可。
     */
    private static final String READERS = "'ipd:inpatient:list', 'ipd:consultation:list', 'ipd:surgery:list', "
            + "'ipd:transfer:list', 'medtech:transfusion:list', 'pharmacy:wardDispense:list'";

    private static final String READ = "hasAnyAuthority(" + READERS + ")";

    /**
     * 在院患者列表额外放开给住院结算页：财务岗只有 ipd:settlement:list，
     * 让它为了列出于院患者去借入出院管理的码，等于把医护岗的入口一并授出去。
     */
    private static final String READ_OR_SETTLEMENT = "hasAnyAuthority(" + READERS + ", 'ipd:settlement:list')";

    /**
     * 病案首页写岗：主管医生（10013）填写，科主任（10037）审核。
     * <p>
     * 三甲口径：首页（含诊断、手术操作、费用归集）归临床科室，病案编码员在病案模块编码、
     * 病区护士站只办入出院、系统管理员只读——后三者都不走这个接口。
     */
    private static final String SUMMARY_WRITE_ROLES = "hasAnyAuthority('ROLE_10013','ROLE_10037')";

    private final InpatientService inpatientService;
    private final DischargeArchiveService dischargeArchiveService;

    /**
     * 住院患者分页：按在院/已出院状态与科室、病区、主管医师、关键字过滤。
     * 用于入出院管理页查询卡；住院结算、会诊与 VTE 监测也复用同一口径取在院名单。
     */
    @PreAuthorize(READ_OR_SETTLEMENT)
    @Operation(summary = "住院列表分页（在院/已出院）")
    @GetMapping("/listPage")
    public Result<IPage<InpatientVO>> listPage(@Valid InpatientPageQueryDTO query) {
        return Result.success(inpatientService.listPage(query));
    }

    /**
     * 本科室在院患者分页：科室由服务端按登录岗位强制收口，不接受前端传科室。
     * 用于医生站与护士站左栏的在院患者列表。
     */
    @Operation(summary = "本科室住院列表分页（医生站/护士站左栏，科室由服务端按登录态强制过滤）")
    @GetMapping("/listMyDeptPage")
    @PreAuthorize("isAuthenticated()")
    public Result<IPage<InpatientVO>> listMyDeptPage(@Valid InpatientPageQueryDTO query) {
        return Result.success(inpatientService.listMyDeptPage(query));
    }

    /**
     * 住院全量详情：入院信息、病案首页、诊断明细与手术明细一次取齐。
     * 用于入出院管理页的住院详情弹框，也作为病案首页编辑的回显数据源。
     */
    @PreAuthorize(READ)
    @Operation(summary = "住院详情（入院信息+病案首页+诊断明细+手术明细）")
    @GetMapping("/detail")
    public Result<InpatientDetailVO> detail(@RequestParam Long admissionId) {
        return Result.success(inpatientService.detail(admissionId));
    }

    /**
     * 出院打印附加数据：主管医生签名笔迹 + 本次住院已发布检查/检验报告。
     * 出院记录、诊断证明、出院证打印时引用，避免前端拿不到签名图与报告结论。
     */
    @PreAuthorize(READ)
    @Operation(summary = "出院打印附加数据（医生签名+检查检验报告）")
    @GetMapping("/discharge/printMeta")
    public Result<DischargePrintMetaVO> printMeta(@RequestParam Long admissionId) {
        return Result.success(inpatientService.printMeta(admissionId));
    }

    /**
     * 住院腕带打印明细：姓名/性别年龄/住院号/科室床号/血型/过敏史，条码码值取住院号。
     * 腕带是入科后佩戴的身份标识，只在住院侧出，门诊与急诊分诊不打印。
     * <p>查看按读权限放开（列表能看到患者就该能核对腕带内容），出纸另按护理岗收口。
     */
    @PreAuthorize(READ)
    @Operation(summary = "住院腕带打印明细")
    @GetMapping("/wristband/getDetailById")
    public Result<WristbandVO> getWristband(@RequestParam Long admissionId) {
        return Result.success(inpatientService.getWristband(admissionId));
    }

    /**
     * 打印住院腕带：写 sys_print_record 台账，第 2 次起必须填补打原因。
     * <p>腕带是身份核对物不是临床结论：入出院处办入院时出纸、护理单元补打都算正常作业，
     * 因此只要求写权限码，不按岗位再收一道（出纸不改病情也不动钱）。
     */
    @PreAuthorize("hasAuthority('ipd:inpatient:edit')")
    @Operation(summary = "打印住院腕带")
    @PostMapping("/wristband/print")
    public Result<WristbandVO> printWristband(@RequestBody @Valid WristbandPrintDTO dto) {
        return Result.success(inpatientService.printWristband(dto));
    }

    /**
     * 住院规模统计：在院、今日入出院、待收治住院证与床位占用及使用率。
     * 用于入出院管理页顶部统计卡片。
     */
    @PreAuthorize(READ)
    @Operation(summary = "住院统计卡片")
    @GetMapping("/stats")
    public Result<InpatientStatsVO> stats() {
        return Result.success(inpatientService.stats());
    }

    /**
     * 病区清单及其实时床位数。
     * 用于入出院管理页与床位中心的病区筛选下拉，也供病区维度的护理统计按病区取数。
     */
    @PreAuthorize(READ)
    @Operation(summary = "病区列表（床位数实时取自床位表）")
    @GetMapping("/ward/list")
    public Result<List<WardVO>> listWards() {
        return Result.success(inpatientService.listWards());
    }

    /**
     * 床位清单：可按病区、科室与床位状态过滤，用于挑出可用床位。
     * 用于入院登记分床、科内换床与转科申请里选目标床位。
     */
    @PreAuthorize(READ)
    @Operation(summary = "床位列表（床位图/选床）")
    @GetMapping("/bed/list")
    public Result<List<BedVO>> listBeds(@RequestParam(required = false) Long wardId,
                                        @RequestParam(required = false) Long deptId,
                                        @RequestParam(required = false) Integer bedStatus) {
        return Result.success(inpatientService.listBeds(wardId, deptId, bedStatus));
    }

    /**
     * 病区床位图：一床一卡（含空床），科室边界由服务端按登录态收口。
     * <p>方法级注解必须写 —— 本类没有类级兜底，漏一行就退化成「任何登录用户都能拉全院床位图」，
     * 而读侧的科室收口只在这条链路上做，接口本身不再有任何闸门。
     */
    @Operation(summary = "病区床位图（住院患者总览，按登录岗位科室收口）")
    @GetMapping("/bedMap")
    // 顶栏「监控大屏」里的病区患者监护对所有登录岗位开放（wall 观察台，护士/医生/行政都能抬头看一眼），
    // 所以入口权限收到「登录即可」；数据边界不在这里，deptScopeService.resolveDeptId 仍按当前岗位科室收口，
    // 非住院岗位只会看到自己科室的床位（通常为空），不存在借这个口子拉全院。
    @PreAuthorize("isAuthenticated()")
    public Result<BedMapVO> bedMap(@Valid BedMapQueryDTO query) {
        return Result.success(inpatientService.bedMap(query));
    }

    /**
     * 入院登记：按门诊住院证建立住院记录、分床并占用所选床位，返回入院ID文本。
     * 用于入出院管理页「入院登记」弹框的收治提交。
     */
    @PreAuthorize("hasAuthority('ipd:inpatient:edit')")
    @Operation(summary = "入院登记（分床并占用床位）")
    @PostMapping("/admit")
    public Result<String> admit(@Valid @RequestBody InpatientAdmitDTO dto) {
        // 雪花ID 超过 JS 的 2^53，直接返回 Long 会在浏览器端被静默截断（2100945558440022068 → ...0022000），
        // 前端拿这个 ID 回头查详情/换床/出院必然「入院记录不存在」。统一以字符串出参。
        return Result.success("入院登记成功", String.valueOf(inpatientService.admit(dto)));
    }

    /**
     * 换床：把在院患者从当前床位移到同科室的空床，两侧床位占用与病区统计同步更新。
     * 用于入出院管理页的「换床」弹框；跨科移动属转科流程，不经本接口。
     * <p>床位作业归护理单元；管理员持码但不代办（{@link InpatientOpsRoleConst#BED_OPS_ROLES}）。
     */
    @PreAuthorize("hasAuthority('ipd:inpatient:edit') and " + InpatientOpsRoleConst.BED_OPS_EXPR)
    @Operation(summary = "换床（限同一科室内部）")
    @PostMapping("/transfer")
    public Result<Void> transfer(@RequestBody @Valid InpatientTransferDTO dto) {
        inpatientService.transfer(dto);
        return Result.success("换床成功", null);
    }

    /**
     * 出院办理：核对结算与出院方式一致性后结束住院、释放床位并登记出院。
     * 用于入出院管理页的「出院办理」弹框。
     * <p>出院是医师开单动作：只给医师岗，管理员与护士站不出现（{@link InpatientOpsRoleConst#DISCHARGE_ROLES}）；
     * Service 内再按「主管医师本人 / 科主任代办」收一道归属。
     */
    @PreAuthorize("hasAuthority('ipd:inpatient:edit') and " + InpatientOpsRoleConst.DISCHARGE_EXPR)
    @Operation(summary = "出院办理（释放床位并回写病案首页）")
    @PostMapping("/discharge")
    public Result<Void> discharge(@RequestBody @Valid InpatientDischargeDTO dto) {
        inpatientService.discharge(dto);
        return Result.success("出院办理成功", null);
    }

    /**
     * 补办医保入院登记：在院且无就医登记号时重跑 2401，参保与待遇核验通过后回填登记号；
     * 不通过抛业务异常，不回填。对应真实医院出入院处的「补办医保登记」窗口动作。
     */
    @PreAuthorize("hasAuthority('ipd:inpatient:edit')")
    @Operation(summary = "补办医保入院登记（重跑 2401 回填登记号）")
    @PostMapping("/insurance/register")
    public Result<String> reAdmitInsurance(@RequestParam Long admissionId) {
        return Result.success("医保登记成功", inpatientService.reAdmitInsurance(admissionId));
    }

    /**
     * 保存病案首页：连同诊断与手术明细整表覆盖，返回保存后的住院详情。
     * 用于入出院管理页病案首页编辑弹框的提交。
     */
    @PreAuthorize("hasAnyAuthority('ipd:inpatient:add','ipd:inpatient:edit') and " + SUMMARY_WRITE_ROLES)
    @Operation(summary = "保存病案首页（含诊断/手术明细，整表替换）")
    @PostMapping("/summary/save")
    public Result<InpatientDetailVO> saveSummary(@RequestBody @Valid InpatientSummaryUpsertDTO dto) {
        return Result.success("病案首页已保存", inpatientService.saveSummary(dto));
    }

    /**
     * 出院文书归档：打印时把同一份整页 HTML 落成 PDF，按住院号分目录留存。
     * 用于出院办理各单据的「打印即存档」，保证纸面与存档版式一致。
     */
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "归档出院文书（打印时留存 PDF）")
    @PostMapping("/discharge/archive")
    public Result<DischargeArchiveVO> archiveDischargeDoc(@RequestBody @Valid DischargeArchiveDTO dto) {
        return Result.success(dischargeArchiveService.archive(dto));
    }
}
