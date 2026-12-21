package com.his.clinical.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 当前登录人「能不能做慢病认定」的自检结果（医生工作站/急诊医生站就地建档前的准入提示）。
 *
 * <p>只回答资格，不代替服务端校验：upsert / review 仍会各自复核一遍，
 * 因为前端拿到的结果可能已经过期（职称刚改、科室刚调）。
 */
@Data
public class ChronicEnrollQualificationVO {

    /**
     * 是否具备认定资格（职称达标即 true；专科不对口不阻断，只体现在 regularDiseaseCodes 里）
     */
    private Boolean qualified;

    /**
     * 当前职称码（sys_hospital_title，如 201）
     */
    private String titleCode;

    /**
     * 职称文案（如「主治（主管）医师」）
     */
    private String titleLabel;

    /**
     * 本科室诊疗科目（去点格式，如 0304；未维护为空串）
     */
    private String subjectCode;

    /**
     * 本科室名称
     */
    private String deptName;

    /**
     * 本科室常规可认定的病种 ICD-10 清单（前端据此给病种下拉打「本科室常规」标）
     */
    private List<String> regularDiseaseCodes = new ArrayList<>();

    /**
     * 不具备资格时的原因文案；具备资格为空
     */
    private String reason;
}
