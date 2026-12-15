package com.his.spi.service;

import com.his.common.base.PageResult;
import com.his.spi.dto.CheckupTechOrderDTO;
import com.his.spi.vo.AiReportVO;
import com.his.spi.vo.CheckupTechVOs;
import com.his.spi.vo.ExecStatusVO;
import com.his.spi.vo.InspectionRecordBriefVO;
import com.his.spi.vo.LabItemVO;
import com.his.spi.vo.LabResultBriefVO;
import com.his.spi.vo.LaboratoryRecordBriefVO;

import java.time.LocalDate;
import java.util.List;

/**
 * 医技域对外提供的端口（依赖倒置，实现落在 his-medicaltech）：
 * 检查/检验记录与结果查询、缴费推进、执行进度查询。
 */
public interface MedicalTechFacadeService {

    /**
     * 某患者某就诊日的检验记录。
     *
     * @param patientId 患者ID（可空，返回空列表）
     * @param visitDate 就诊日期（可空 = 不限日期）
     */
    List<LaboratoryRecordBriefVO> listLaboratoryRecords(Long patientId, LocalDate visitDate);

    /**
     * 某患者某就诊日的检验结果项。
     *
     * <p>实现方内部按「记录 → 结果项」两段查：结果项挂在检验记录下，
     * 收费域不该知道这张父子关系，所以对外是一次平铺查询。</p>
     */
    List<LabResultBriefVO> listLabResults(Long patientId, LocalDate visitDate);

    /**
     * 某患者某就诊日的检查记录。
     */
    List<InspectionRecordBriefVO> listInspections(Long patientId, LocalDate visitDate);

    /**
     * 缴费成功后按检查申请单幂等创建执行记录（已存在则什么都不做）。
     *
     * @param applyId 检查申请单ID
     */
    void ensureInspectionRecordFromApply(Long applyId);

    /**
     * 缴费成功后按检验申请单幂等创建执行记录（已存在则什么都不做）。
     *
     * @param applyId 检验申请单ID
     */
    void ensureLaboratoryRecordFromApply(Long applyId);

    /**
     * 退费撤销：把该申请单下还没开始的检查执行记录置取消。
     *
     * <p>已经做过的检查不靠退费抹平 —— 能不能撤由医技域判断，
     * 撤不了就保持原样，收费域不重复这套判定。</p>
     *
     * @param applyId 检查申请单ID
     * @param reason  撤销原因（落审计）
     */
    void cancelInspectionByApplyId(Long applyId, String reason);

    /**
     * 退费撤销：把该申请单下还没开始的检验执行记录置取消。
     *
     * @param applyId 检验申请单ID
     * @param reason  撤销原因（落审计）
     */
    void cancelLaboratoryByApplyId(Long applyId, String reason);

    // 申请单执行进度（结果回显到医生站）

    /**
     * 批量查询检查申请单的执行进度。
     *
     * @param applyIds 检查申请单 ID 集合（可为空）
     * @return 与入参对应的执行进度；没有执行记录的申请单不会有返回项
     */
    List<ExecStatusVO> listInspectionExecStatus(List<Long> applyIds);

    /**
     * 批量查询检验申请单的执行进度，语义同 {@link #listInspectionExecStatus(List)}。
     *
     * @param applyIds 检验申请单 ID 集合（可为空）
     * @return 执行进度列表
     */
    List<ExecStatusVO> listLaboratoryExecStatus(List<Long> applyIds);

    /**
     * 按检验项目 ID 取开单用的项目快照（编码/名称/科室/价格/标本类型）。
     *
     * @param itemId 检验项目 ID（可空）
     * @return 项目不存在时返回 {@code null}，报错文案由开单方自己决定
     */
    LabItemVO findLabItem(Long itemId);

    /**
     * 按检查项目 ID 取开单用的项目快照（编码/名称/归属科室/价格），语义同 {@link #findLabItem(Long)}。
     *
     * <p>检查项目与检验项目是两张字典表，但开单方要抄的快照列一致，所以共用同一个出参类型。</p>
     *
     * @param itemId 检查项目 ID（可空）
     * @return 项目不存在时返回 {@code null}，报错文案由开单方自己决定
     */
    LabItemVO findInspectionItem(Long itemId);

    /**
     * 患者端「我的报告」分页：只查已发布报告，按患者ID + 报告类型过滤。
     *
     * @param patientId 患者ID（为空返回空页）
     * @param reportType 报告类型（1-检查 2-检验；为空 = 全部）
     * @param pageNum    页码（从 1 开始）
     * @param pageSize   每页条数
     * @return 已发布报告分页；归属校验由调用方在登录态上收口
     */
    PageResult<AiReportVO> myPublishedReportPage(Long patientId, Integer reportType, int pageNum, int pageSize);

    /**
     * 患者端报告详情：按报告ID取单份已发布报告（正文/结论/建议/发布时间/归属患者）。
     *
     * @param reportId 报告ID
     * @return 报告不存在或未发布时返回 {@code null}，报错文案由调用方决定
     */
    AiReportVO getPublishedReportDetail(Long reportId);

    /**
     * 某患者一段时间内已发布的检查/检验报告，按发布时间升序。
     *
     * <p>供出院记录、病历打印引用「做了哪些检查、结论是什么」；只返回已发布报告，
     * 草稿/待审核/已作废不进入打印。</p>
     *
     * @param patientId 患者ID（为空返回空列表）
     * @param start     起始时间（含，可为空）
     * @param end       截止时间（含，可为空）
     */
    List<AiReportVO> listPublishedReports(Long patientId, java.time.LocalDateTime start, java.time.LocalDateTime end);

    /**
     * 体检登记时按套餐项目生成医技执行单（来源=体检，不走申请单/收费）。
     *
     * <p>检查单直接置「已签到」并向仿真平台下发 ASSIGNED/ARRIVED，由设备出结果；
     * 检验单置「已登记」，等待检验科采样、录结果、审核。返回套餐项目与执行记录的对应关系，
     * 体检侧据此把结果行挂到医技记录上。</p>
     *
     * @param dto 体检登记与项目清单（空清单返回空）
     * @return 每个项目的执行记录映射
     */
    List<CheckupTechVOs.OrderResult> createCheckupTechOrders(CheckupTechOrderDTO dto);

    /**
     * 取医技执行记录快照，供体检结果回填与报告取数。
     *
     * @param techRecordType 1-检验 2-检查
     * @param techRecordId   执行记录ID
     * @return 记录不存在返回 {@code null}
     */
    CheckupTechVOs.Snapshot getCheckupTechSnapshot(Integer techRecordType, Long techRecordId);

    /**
     * 作废体检登记下发的医技执行单（体检登记被删除时调用）。
     *
     * <p>只取消还没出结果的单据；已出结果/已审核的保留，避免删登记连带抹掉患者档案里的报告。</p>
     *
     * @param checkupRecordId 体检登记ID
     * @param reason          取消原因
     */
    void cancelCheckupTechOrders(Long checkupRecordId, String reason);
}
