package com.his.inpatient.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.inpatient.dto.*;
import com.his.inpatient.entity.BizInpatientRecord;
import com.his.inpatient.vo.InpatientRecordVO;
import com.his.inpatient.vo.InpatientRecordDetailVO;
import com.his.inpatient.vo.InpatientRecordLogVO;
import com.his.inpatient.vo.RecordQualityStatVO;
import com.his.common.vo.CodeOptionVO;

import java.util.List;

/**
 * 住院病历文书服务（P2）。
 */
public interface InpatientRecordService {

    /**
     * 新增 / 修改病历文书
     *
     * @return 保存后的完整详情（创建类接口必须回传 VO）
     */
    InpatientRecordDetailVO save(InpatientRecordUpsertDTO dto);

    /**
     * 文书详情（含结构化要素逐项明细）
     */
    InpatientRecordDetailVO detail(Long id);

    /**
     * 文书分页（列表行不带长文本）
     */
    IPage<InpatientRecordVO> listPage(InpatientRecordPageQueryDTO query);

    /**
     * 提交（批量；草稿 → 已提交，记录 submitTime 与书写医生）
     *
     * @param dto  提交入参
     * @param pin 签名人本次输入的 PIN（软签二次确认，明文不入库）
     * @return 实际提交份数
     */
    int submit(InpatientRecordSubmitDTO dto, String pin);

    /**
     * 归档（批量；已提交 → 已归档。归档是单向门，归档说明必填）
     *
     * @param dto  归档入参
     * @param pin 签名人本次输入的 PIN（软签二次确认，明文不入库）
     * @return 实际归档份数
     */
    int archive(InpatientRecordArchiveDTO dto, String pin);

    /**
     * 出院记录 / 死亡记录上级审签：书写医师签名后，由主治医师及以上职称的上级医师复核签名。
     *
     * <p>审签不阻塞结算与打印（真实流程是出院即给患者出院小结、归档前完成科内审签），
     * 但审签前病历完整性不达标，病案室归档时应提示。
     *
     * @param dto 审签入参（文书ID + 客户端IP + 可选意见）
     * @param pin 签名人本次输入的 PIN（明文不入库）
     */
    void seniorReview(InpatientRecordSeniorReviewDTO dto, String pin);

    /**
     * 修改日志分页（可按单据查，也可按入院查"这次住院所有文书的修改轨迹"）
     */
    IPage<InpatientRecordLogVO> logPage(InpatientRecordLogPageQueryDTO query);

    /**
     * 某份文书的全部修改日志（按时间升序，不分页）
     */
    List<InpatientRecordLogVO> logList(Integer docType, Long recordId);

    /**
     * 结构化率统计（总体 + 分组 + 逐要素 + 逐份文书）
     */
    RecordQualityStatVO qualityStat(Long admissionId);

    /**
     * 病历文书类型下拉
     */
    List<CodeOptionVO> typeOptions();

    /**
     * 文书状态下拉
     */
    List<CodeOptionVO> statusOptions();

    /**
     * 临床闭环（手术、输血等）回写正式文书。正文由发起方组装，本方法只负责病历号取号与落库
     * —— 病历号是病历文书的编号，取号规则归本服务，不许第二个地方再抄一份。
     *
     * @return 落库后的病历（含ID与病历号，供发起单据回指）
     */
    BizInpatientRecord appendClosedLoopRecord(BizInpatientRecord record);

    /**
     * 超时草稿催办扫描：超过规范时限仍为草稿的住院文书，催书写医生补写提交（24h 判重）。
     *
     * @param limit 单批上限
     * @return 本轮实际发送催办条数
     */
    int remindOverdueDrafts(int limit);

    /**
     * 「应建而未建」出院记录扫描：出院满 24 小时、该住院一份出院记录都没有的病例，
     * 催主管医师补写并签名（24h 判重，出院记录签名后闭环），并在病案质控落一张 F08 时限缺陷单。
     *
     * <p>与 {@link #remindOverdueDrafts} 分工：那份管「草稿挂着不提交」，这份管「整份没写」。
     *
     * @param limit 单批上限
     * @return 本轮实际发送催办条数
     */
    int remindMissingDischargeRecords(int limit);
}
