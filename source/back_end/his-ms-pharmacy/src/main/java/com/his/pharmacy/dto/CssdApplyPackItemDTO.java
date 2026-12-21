package com.his.pharmacy.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 回收申请里的一只器械包（一次申请可送交多只，各自灭菌方式可不同）。
 */
@Data
public class CssdApplyPackItemDTO implements Serializable {

    /** 器械包名称（从器械包模板目录选，也可临时新增） */
    @NotBlank(message = "器械包名称不能为空")
    private String packName;

    /** 灭菌方式:1-高压蒸汽 2-环氧乙烷 3-低温等离子 */
    @NotNull(message = "请选择灭菌方式")
    @AllowedValues(values = {"1", "2", "3"}, message = "灭菌方式取值不合法")
    private Integer sterilizeMethod;
}
