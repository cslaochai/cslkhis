package com.his.patient.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 患者主索引条目（P5.1 EMPI）
 */
@Data
public class PatientIndexVO {

    /** 主键ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /**
     * 患者编号
     */
    private String patientNo;
    /**
     * 患者姓名
     */
    private String patientName;
    /**
     * 性别（1-男 2-女 9-未知）
     */
    private Integer gender;
    /**
     * 性别文案
     */
    private String genderText;
    /** 出生日期 */
    private LocalDate birthDate;
    /**
     * 年龄
     */
    private Integer age;
    /** 身份证号 */
    private String idCard;
    /** 联系电话 */
    private String phone;
    /** 家庭住址 */
    private String address;
    /** 医保类型（自费/城镇职工医保/城乡居民医保/公费医疗/商业医疗保险） */
    private String medicalInsuranceType;
    /**
     * 血型
     */
    private String bloodType;
    /**
     * 状态：0-停用 1-启用
     */
    private Integer status;
    /**
     * 死亡标志：0-否 1-是
     */
    private Integer deathFlag;
    /**
     * 死亡时间
     */
    private LocalDateTime deathDate;

    // 主索引归属
    @JsonSerialize(using = ToStringSerializer.class)
    private Long masterId;
    /**
     * 0-正常 1-已并入主档（本档案失效，只在追溯时可见）
     */
    private Integer mergeStatus;
    /** 并入主档的时刻 */
    private LocalDateTime mergeTime;
    /**
     * 自己是影子时，主档的患者号/姓名（便于一眼看出被并到谁名下）
     */
    private String masterNo;
    /** 主档姓名 */
    private String masterName;
    /**
     * 自己是主档时，名下影子档案数量
     */
    private Integer shadowCount;
    /**
     * 详情用：同一主档下的其他档案（"这一串是一个人"）
     */
    private List<PatientSiblingVO> siblingPatients;

    // 档案完整度（关键字段，不含 photo/balance 这类无关字段）
    private Integer completeCount;
    /** 关键字段总数 */
    private Integer totalFieldCount;
    /** 档案完整度（%） */
    private Double completeRate;
    /**
     * 缺失关键字段的中文名列表（不达标要能定位到字段）
     */
    private List<String> missingFields;

    // 关联业务数据量
    private List<DataCountItem> dataCounts;
    /** 关联业务数据总量 */
    private Integer totalDataCount;

    /**
     * 是否可作为被合并方（影子档案不可再被并，影子不能当主档）
     */
    private Boolean canMerge;
    /**
     * 是否可作为主档（同上）
     */
    private Boolean canBeMaster;

    /**
     * 业务数据量单项：key 与 PatientIndexMapper 的 UNION ALL 常量一致
     */
    @Data
    public static class DataCountItem {
        private String key;
        private String label;
        private Integer count;
    }
}
