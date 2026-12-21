package com.his.platform.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * ICD 医保贯标对照新增/修改入参（新增与修改同一接口，id 为空走新增）。
 */
@Data
public class IcdMappingUpsertDTO implements Serializable {

    /**
     * 主键（为空=新增）
     */
    private Long id;

    /**
     * 码类别：1-诊断 2-手术操作
     */
    @NotNull(message = "码类别不能为空")
    @AllowedValues(values = {"1", "2"}, message = "码类别取值不合法")
    private Integer srcKind;

    /**
     * 临床码
     */
    @NotBlank(message = "临床码不能为空")
    @Size(max = 32, message = "临床码不能超过 32 字")
    private String srcCode;

    /**
     * 医保版贯标码；关系为「无对应码」时可空
     */
    @Size(max = 32, message = "医保码不能超过 32 字")
    private String ybCode;

    /**
     * 对照关系：1-一对一 2-一对多 3-无对应码
     */
    @NotNull(message = "对照关系不能为空")
    @AllowedValues(values = {"1", "2", "3"}, message = "对照关系取值不合法")
    private Integer relation;

    /**
     * 确认标志：1-已核对 0-候选待核（不传按 1，人工录入默认已核对）
     */
    @AllowedValues(values = {"0", "1"}, message = "确认标志取值不合法")
    private Integer verified;

    /**
     * 备注
     */
    @Size(max = 500, message = "备注不能超过 500 字")
    private String remark;
}
