package com.his.charge.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 人工对照入参（已存在旧对照则为换对照/覆盖）。
 */
@Data
public class YbMapDTO {

    /**
     * 院内项目类型（1-药品 2-诊疗项目 3-检验项目 4-耗材 5-检查项目 6-账单项目）
     */
    @NotNull(message = "项目类型不能为空")
    @AllowedValues(values = {"1", "2", "3", "4", "5", "6"}, message = "院内项目类型不合法")
    private Integer itemType;

    /**
     * 院内项目ID（1~5 传字典主键；6-账单项目无字典主键，固定传 0）
     */
    @NotNull(message = "院内项目ID不能为空")
    private Long itemId;

    /**
     * 院内项目编码（仅 6-账单项目必填：字典外编码只能按编码定位）
     */
    private String itemCode;

    /**
     * 医保目录ID
     */
    @NotNull(message = "医保目录ID不能为空")
    private Long catalogId;

    /**
     * 条件必填：6-账单项目没有字典主键，必须带院内编码才能定位到具体项目。
     * 用 @AssertTrue 收口（§4.3 条件必填的 DTO 化做法），不写进 service 判空。
     */
    @JsonIgnore
    @AssertTrue(message = "账单项目的院内编码不能为空")
    public boolean isItemCodePresent() {
        return itemType == null || itemType != 6 || (itemCode != null && !itemCode.isBlank());
    }
}
