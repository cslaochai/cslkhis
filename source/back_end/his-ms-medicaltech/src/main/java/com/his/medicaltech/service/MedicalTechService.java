package com.his.medicaltech.service;

import com.his.medicaltech.vo.BizReportVO;
import com.baomidou.mybatisplus.extension.service.IService;
import com.his.common.base.PageResult;
import com.his.medicaltech.dto.LabResultSaveDTO;
import com.his.medicaltech.dto.SimInspectionResultDTO;
import com.his.medicaltech.dto.SpecimenLabelPrintDTO;
import com.his.medicaltech.entity.BizInspectionRecord;
import com.his.medicaltech.entity.BizLabResult;
import com.his.medicaltech.entity.BizLaboratoryRecord;
import com.his.medicaltech.entity.BizReport;
import com.his.medicaltech.vo.*;

import java.util.List;

/**
 * 医技服务接口
 */
public interface MedicalTechService extends IService<BizInspectionRecord> {

    /**
     * 查询检查记录列表
     */
    PageResult<BizInspectionRecord> selectInspectionRecordPage(Long patientId, Long inspectionDeptId, int pageNum, int pageSize);

    /**
     * 检查记录分页（出参为渲染行）：按患者与执行科室筛出检查记录。
     * 用于检查工作站的检查记录查询表格。
     */
    PageResult<BizInspectionRecordVO> selectInspectionRecordPageVO(Long patientId, Long inspectionDeptId, int pageNum, int pageSize);

    /**
     * 查询检查记录列表（不分页）
     */
    List<BizInspectionRecord> selectInspectionRecordList(Long patientId, Long inspectionDeptId);

    /**
     * 按患者取全量检查记录（出参为渲染行，不翻页）。
     * 供需要一次看全某患者历次检查的环节取数，如开单前核对该患者已有的检查项目。
     */
    List<BizInspectionRecordVO> selectInspectionRecordListVO(Long patientId, Long inspectionDeptId);

    /**
     * 获取检查记录详情
     */
    InspectionDetailVO getInspectionDetail(Long recordId);

    /**
     * 检查签到
     */
    boolean checkIn(Long recordId);

    /**
     * 开始检查
     */
    boolean startInspection(Long recordId);

    /**
     * 执行检查（**非放射**项目：超声 / 心电 / 内镜 / 其他）。
     *
     * <p>放射类（检查项目字典的项目类型 = 1）从这里被**硬拒绝** ——
     * 它们的报告只能由诊断医师在放射诊断工作站（sql/138）书写，
     * 技师的动作到 {@link #finishShoot(Long)} 为止。
     */
    boolean executeInspection(Long recordId, String executeBy, String resultDescription,
                              String resultConclusion, String suggestions, String pin);

    /**
     * 拍片完成（**放射**项目专用，技师岗的终点，sql/138）。
     *
     * <p>只做三件事：记执行人与执行时间、把记录推进到「已出结果」。
     * **不建报告、不签名** —— 这两件事现在是放射诊断医师的活
     * （{@code RadiologyReportService.submit / audit}）。
     *
     * <p>为什么非要单独一个接口而不是复用 executeInspection 传空内容：
     * 复用就意味着「写结果」这个方法允许传空，那么技师随手点一下也会建出一份空报告，
     * 分岗等于没分。两个动作必须是两个入口，服务端才拦得住。
     *
     * @param recordId 检查记录ID
     * @return true
     * @throws com.his.common.exception.BusinessException 不是放射项目时拒绝（非放射走 executeInspection）
     */
    boolean finishShoot(Long recordId);

    /**
     * 审核检查报告。审核人取自登录态，报告医师与审核医师必须两人（同一员工不得自审）。
     */
    boolean auditInspection(Long recordId, String pin);

    /**
     * 检查报告签名 PDF 验签：重算文件 SHA-256 与落库签名值 + 证书公钥比对。
     */
    com.his.medicaltech.dto.ReportPdfVerifyVO verifyInspectionReportPdf(Long recordId);

    /**
     * 查询检验记录列表
     */
    PageResult<BizLaboratoryRecord> selectLaboratoryRecordPage(Long patientId, Long laboratoryDeptId, int pageNum, int pageSize);

    /**
     * 检验记录分页（出参为渲染行）：按患者与检验科室筛出检验记录。
     * 用于检验工作站的检验记录查询表格。
     */
    PageResult<BizLaboratoryRecordVO> selectLaboratoryRecordPageVO(Long patientId, Long laboratoryDeptId, int pageNum, int pageSize);

    /**
     * 查询检验记录列表（不分页）
     */
    List<BizLaboratoryRecord> selectLaboratoryRecordList(Long patientId, Long laboratoryDeptId);

    /**
     * 按患者取全量检验记录（出参为渲染行，不翻页）。
     * 供医生工作站从检验申请单反查对应检验记录、再打开结果报告的环节取数。
     */
    List<BizLaboratoryRecordVO> selectLaboratoryRecordListVO(Long patientId, Long laboratoryDeptId);

    /**
     * 获取检验记录详情
     */
    LaboratoryDetailVO getLaboratoryDetail(Long recordId);

    /**
     * 整单保存检验结果：把项目结果集连同诊断意见与建议落到检验记录，异常标志与危急值由服务端按参考区间判定。
     * 用于检验工作站的「录入结果」提交。
     */
    boolean saveResult(LabResultSaveDTO labResultSaveDTO);

    /**
     * 接收标本
     */
    boolean receiveSpecimen(Long recordId, String receiveBy);

    /**
     * 录入检验结果
     */
    boolean inputLabResult(Long recordId, String executeBy, List<BizLabResult> results,
                           String diagnosis, String suggestions, String pin);

    /**
     * 审核检验报告。审核人取自登录态，报告医师与审核医师必须两人（同一员工不得自审）。
     */
    boolean auditLaboratory(Long recordId, String pin);

    /**
     * 检验报告签名 PDF 验签：重算文件 SHA-256 与落库签名值 + 证书公钥比对。
     */
    com.his.medicaltech.dto.ReportPdfVerifyVO verifyLaboratoryReportPdf(Long recordId);

    /**
     * 查询报告列表
     */
    PageResult<BizReport> selectReportPage(Long patientId, Integer reportType, Integer reportStatus,
                                           int pageNum, int pageSize);

    /**
     * 报告分页（出参为渲染行）：按患者、报告类型与报告状态检索。
     * 用于报告查询表格，也供患者端「我的报告」列表取数（患者端只查已发布状态）。
     */
    PageResult<BizReportVO> selectReportPageVO(Long patientId, Integer reportType, Integer reportStatus,
                                               int pageNum, int pageSize);

    /**
     * 获取报告详情
     */
    BizReport getReportDetail(Long reportId);

    /**
     * 获取报告详情（含影像帧），报告不存在时返回 null
     */
    BizReportVO getReportDetailVO(Long reportId);

    /**
     * 发布报告
     */
    boolean publishReport(Long reportId, String publishBy);

    // 标本管理

    /**
     * 分页查询标本列表
     */
    PageResult<BizLaboratoryRecord> selectSpecimenPage(Long patientId, Integer recordStatus,
                                                       String keyword, int pageNum, int pageSize);

    /**
     * 标本分页（出参为渲染行）：按患者、单据状态与关键字检索处于采集-接收链路上的标本。
     * 用于标本管理页的标本查询表格。
     */
    PageResult<BizLaboratoryRecordVO> selectSpecimenPageVO(Long patientId, Integer recordStatus,
                                                           String keyword, int pageNum, int pageSize);

    /**
     * 分配标本条码
     */
    boolean assignBarcode(Long recordId, String specimenNo);

    /**
     * 标本采集确认
     */
    boolean sampleSpecimen(Long recordId, String sampleBy);

    /**
     * 标本退回
     */
    boolean rejectSpecimen(Long recordId, String reason);

    /**
     * 标本标签明细：取渲染所需字段与已打印次数。
     * 用于标本管理页「打标签」弹框打开时回显（此时不写台账）。
     */
    SpecimenLabelVO getSpecimenLabel(Long recordId);

    /**
     * 打印标本标签：无码先发码，然后写一次打印台账并返回本次序号。
     * 第 2 次及以后必须带补打原因。
     */
    SpecimenLabelVO printSpecimenLabel(SpecimenLabelPrintDTO printDTO);

    /**
     * 标本统计（各状态数量）
     */
    SpecimenStatsVO getSpecimenStats();

    // 缴费驱动建执行记录（批次E：从 his-charge 迁入）

    /**
     * 按检查申请单**幂等**生成检查记录（患者缴费时调用）。
     *
     * <p>为什么必须幂等：这个动作原先写在 {@code ChargeController.processPayment} 里，
     * 直接 {@code inspectionRecordMapper.insert(record)}，没有任何存在性判断。
     * 实测库中已出现同一个申请ID 挂着 5 条检查记录 ——
     * 收费单被重复结算（退费重缴、重复提交、并发点击）就会多出几条「已登记」的检查记录，
     * 患者去检查科会被叫号两次、结果回填不知道该写哪一条。
     *
     * <p>记录由「已缴费」驱动创建，初始状态固定为 1 已登记。
     *
     * @param applyId 检查申请单 ID
     * @return 检查记录 ID（已存在则返回既有那条的 ID）
     */
    Long ensureInspectionRecordFromApply(Long applyId);

    /**
     * 体检登记下医技执行单（来源=体检，不走申请单与收费）。
     *
     * <p>检查单直接置「已签到」并通知仿真平台开始排队；检验单置「已登记」等检验科采样。
     * 同一体检登记 + 同一目录项目幂等，重复调用返回已有单据。</p>
     *
     * @param dto 体检登记与套餐项目
     * @return 每个项目对应的医技执行单
     */
    List<com.his.spi.vo.CheckupTechVOs.OrderResult> createCheckupTechOrders(com.his.spi.dto.CheckupTechOrderDTO dto);

    /**
     * 医技执行记录快照（体检侧回填结果用，不跨模块查表）。
     *
     * @param techType 1-检验 2-检查
     * @param recordId 医技记录ID
     */
    com.his.spi.vo.CheckupTechVOs.Snapshot getCheckupTechSnapshot(Integer techType, Long recordId);

    /**
     * 作废体检登记下发的医技执行单（登记被删除时调用）。
     *
     * <p>已审核/已发布的不动：报告已经进了患者档案，不能因为体检登记删掉就消失。</p>
     */
    void cancelCheckupTechOrders(Long checkupRecordId, String reason);

    /**
     * 接收仿真平台回传的检查结果：落检查所见 / 结论，记录置「已出结果」，
     * 并建或更新一张「待审核」报告。不签 CA、不自动审核定稿。
     *
     * <p>状态闸门：已审核 / 已发布 / 已取消的记录拒绝覆盖；同一结果重复回调幂等返回。
     *
     * @param dto 仿真平台回传结果
     */
    void applySimInspectionResult(SimInspectionResultDTO dto);

    /**
     * 按检验申请单**幂等**生成检验记录（患者缴费时调用），语义同
     * {@link #ensureInspectionRecordFromApply(Long)}。
     *
     * @param applyId 检验申请单 ID
     * @return 检验记录 ID（已存在则返回既有那条的 ID）
     */
    Long ensureLaboratoryRecordFromApply(Long applyId);

    /**
     * 退费时取消**尚未开始**的检查执行记录（批次E：退费闭环）。
     *
     * <p>原实现退费只改收费单状态，申请单仍停在「已缴费」、执行记录仍是「已登记」——
     * 患者钱退了，检查科的工作台上还挂着他的待检项。
     *
     * @param applyId 检查申请单 ID
     * @param reason  取消原因，写入 {@code cancel_reason}
     * @return true=确实取消了一条记录；false=本来就没有记录（幂等，不报错）
     * @throws com.his.common.exception.BusinessException 记录已开始执行（状态 &ge; 3 检查中）时拒绝退费
     */
    boolean cancelInspectionByApplyId(Long applyId, String reason);

    /**
     * 退费时取消**尚未开始**的检验执行记录，语义同
     * {@link #cancelInspectionByApplyId(Long, String)}。
     *
     * @param applyId 检验申请单 ID
     * @param reason  取消原因
     * @return true=确实取消了一条记录；false=本来就没有记录
     */
    boolean cancelLaboratoryByApplyId(Long applyId, String reason);
}
