package com.his.operation.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 临床规则启停入参。
 *
 * <p>规则不做物理删除：规则编码是各实现类的寻址键，删掉会让对应校验静默失效
 * （医生照常开单，规则一声不响），因此只提供启停，历史痕留在主档里。
 */
@Data
public class QcRuleStatusUpsertDTO implements Serializable {

    /**
     * 规则主键
     */
    @NotNull(message = "规则ID不能为空")
    private Long id;

    /**
     * 目标状态（1-启用 0-停用）
     */
    @NotNull(message = "状态不能为空")
    @AllowedValues(values = {"0", "1"}, message = "状态取值不合法")
    private Integer status;
}