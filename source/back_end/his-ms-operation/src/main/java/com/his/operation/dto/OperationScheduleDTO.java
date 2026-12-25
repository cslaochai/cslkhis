package com.his.operation.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 排台入参：手术室把申请单落到"哪个手术间 + 哪个时段 + 谁主刀"。
 */
@Data
public class OperationScheduleDTO implements Serializable {

    /**
     * 手术申请单ID（必填）
     */
    @NotNull(message = "手术申请单ID不能为空")
    private Long applyId;

    /**
     * 手术间（必填）
     */
    @NotBlank(message = "手术间不能为空")
    private String operationRoom;

    /**
     * 计划开始时间（必填）。
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @NotNull(message = "计划开始/结束时间不能为空（没有时段的排台等于没排）")
    private LocalDateTime plannedStartTime;

    /**
     * 计划结束时间（必填，必须晚于开始时间）
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @NotNull(message = "计划开始/结束时间不能为空（没有时段的排台等于没排）")
    private LocalDateTime plannedEndTime;

    /**
     * 主刀医师ID（必填，员工ID）
     */
    @NotNull(message = "主刀医师不能为空（排台的核心是定人）")
    private Long surgeonId;

    /**
     * 助手员工ID列表（多选；三、四级手术必填，一、二级允许单人主刀。姓名快照由后端按ID回填）
     */
    private List<Long> assistantIds;

    /**
     * 助手姓名（历史兜底：未传 assistantIds 时按文本保存，多人逗号分隔）
     */
    private String assistantName;

    /**
     * 麻醉医师ID（可空 = 未指定；急诊台与局麻台允许空，其余定版前必须指派）
     */
    private Long anesthetistId;

    /**
     * 巡回护士ID（员工ID，必填）：手术安全核查要求手术室护士在岗，任何台次都不允许空着开台
     */
    @NotNull(message = "巡回护士不能为空（手术安全核查要求手术室护士在场）")
    private Long circulatingNurseId;

    /**
     * 洗手（器械）护士ID（员工ID，必填）
     */
    @NotNull(message = "洗手（器械）护士不能为空（器械清点由洗手护士与巡回护士共同完成）")
    private Long scrubNurseId;

    /**
     * 排台备注
     */
    private String scheduleRemark;
}
