package com.his.pharmacy.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 回收申请里的一只器械包（一次申请可送交多只，同一行包名可展开成多只）。
 *
 * <p>灭菌方式不在申请端填：护士只报「哪些包、各几只」，灭菌方式是供应室推进到灭菌节点时
 * 与锅次/批次一起定的（见 {@code CssdDTO.Advance#sterilizeMethod}）。
 */
@Data
public class CssdApplyPackItemDTO implements Serializable {

    /** 器械包名称（从器械包模板目录选，也可临时新增） */
    @NotBlank(message = "器械包名称不能为空")
    private String packName;

    /** 灭菌方式:1-高压蒸汽 2-环氧乙烷 3-低温等离子；申请端不传，留空表示待供应室在灭菌节点确定 */
    @AllowedValues(values = {"1", "2", "3"}, message = "灭菌方式取值不合法")
    private Integer sterilizeMethod;
}
