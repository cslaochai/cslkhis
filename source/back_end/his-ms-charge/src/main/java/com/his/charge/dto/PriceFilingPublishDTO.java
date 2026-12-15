package com.his.charge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

/**
 * 备案件公示入参：公示期不足 7 个工作日的由服务端拦下，前端不要自己算工作日。
 */
@Data
public class PriceFilingPublishDTO {

    /**
     * 备案件 ID
     */
    @NotNull(message = "备案件不能为空")
    private Long id;

    /**
     * 公示渠道
     */
    @NotBlank(message = "公示渠道不能为空")
    private String publishChannel;

    /**
     * 公示开始日
     */
    @NotNull(message = "公示开始日不能为空")
    private LocalDate publishStart;

    /**
     * 公示结束日
     */
    @NotNull(message = "公示结束日不能为空")
    private LocalDate publishEnd;

    /**
     * 公示快照地址
     */
    private String attachmentUrl;
}