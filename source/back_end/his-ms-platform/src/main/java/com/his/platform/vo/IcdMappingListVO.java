package com.his.platform.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * ICD 医保贯标对照行出参（编码字典页「医保对照」页签）。
 */
@Data
public class IcdMappingListVO implements Serializable {

    /**
     * 主键ID（雪花，字符串下发防前端丢精度）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /**
     * 码类别：1-诊断 2-手术操作
     */
    private Integer srcKind;

    /**
     * 码类别文案
     */
    private String srcKindText;

    /**
     * 临床码
     */
    private String srcCode;

    /**
     * 临床码名称
     */
    private String srcName;

    /**
     * 医保版贯标码
     */
    private String ybCode;

    /**
     * 医保码名称
     */
    private String ybName;

    /**
     * 对照关系：1-一对一 2-一对多 3-无对应码
     */
    private Integer relation;

    /**
     * 对照关系文案
     */
    private String relationText;

    /**
     * 确认标志：1-已核对 0-候选待核
     */
    private Integer verified;

    /**
     * 确认标志文案
     */
    private String verifiedText;

    /**
     * 核对人
     */
    private String verifier;

    /**
     * 核对时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime verifyTime;

    /**
     * 备注
     */
    private String remark;
}
