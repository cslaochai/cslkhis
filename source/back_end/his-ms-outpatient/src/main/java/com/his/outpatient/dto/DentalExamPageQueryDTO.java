package com.his.outpatient.dto;

import com.his.common.base.PageParam;
import com.his.common.validation.AllowedValues;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 口腔牙位检查单分页查询入参。
 *
 * <p>日期是 {@code yyyy-MM-dd} 文本：{@code exam_time} 是 datetime，只传日期时 service 会把结束日补成
 * {@code 23:59:59}，否则当天下午的单子会被静默滤掉。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DentalExamPageQueryDTO extends PageParam implements Serializable {

    private String patientName;

    private String examNo;

    private Long patientId;

    private Long deptId;

    /**
     * 状态（1-草稿 2-已确认）；不传 = 全部
     */
    @AllowedValues(values = {"1", "2"}, message = "检查单状态取值不合法")
    private Integer status;

    /**
     * 检查日期起（yyyy-MM-dd）
     */
    private String startDate;

    /**
     * 检查日期止（yyyy-MM-dd）
     */
    private String endDate;
}
