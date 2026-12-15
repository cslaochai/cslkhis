package com.his.clinical.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * 慢病档案复审（续期）入参。
 */
@Data
public class ChronicReviewDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 档案ID
     */
    @NotNull(message = "档案ID不能为空")
    private Long recordId;

    /**
     * 复审后有效期截止日；不传按复审日 +12 个月
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate validTo;
}
