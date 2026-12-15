package com.his.platform.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * ICD-9-CM-3 手术编码行出参（编码字典页「手术操作」页签）。
 */
@Data
public class Icd9cm3ListVO implements Serializable {

    /**
     * 主键ID（雪花，字符串下发防前端丢精度）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /**
     * 手术操作编码
     */
    private String opCode;

    /**
     * 手术操作名称
     */
    private String opName;

    /**
     * 章节
     */
    private Integer opCategory;

    /**
     * 编码口径：1-医保版贯标码 0-历史缩写码
     */
    private Integer codeStd;

    /**
     * 编码口径文案
     */
    private String codeStdText;

    /**
     * 排序
     */
    private Integer sortOrder;

    /**
     * 状态：1-正常 0-停用
     */
    private Integer status;

    /**
     * 状态文案
     */
    private String statusText;

    /**
     * 备注
     */
    private String remark;

    /**
     * 更新时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
