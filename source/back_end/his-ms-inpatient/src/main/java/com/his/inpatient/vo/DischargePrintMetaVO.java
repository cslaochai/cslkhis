package com.his.inpatient.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.util.List;

/**
 * 出院打印附加数据：主管医生签名笔迹 + 本次住院已发布的检查/检验报告。
 *
 * <p>出院记录、诊断证明、出院证打印时引用；报告只取已发布，草稿/未审核不打印。</p>
 */
@Data
public class DischargePrintMetaVO {

    /**
     * 主管医生ID（住院记录上的接诊/主管医生）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long attendingDoctorId;

    /**
     * 主管医生姓名
     */
    private String attendingDoctorName;

    /**
     * 主管医生签名笔迹（base64 PNG dataURL；未维护时为 null）
     */
    private String attendingDoctorSignature;

    /**
     * 本次住院期间已发布的检查/检验报告
     */
    private List<com.his.spi.vo.AiReportVO> reports;
}