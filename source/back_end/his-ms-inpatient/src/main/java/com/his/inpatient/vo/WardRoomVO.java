package com.his.inpatient.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 病室（含房间下床位）：病区房间维护页的树形出参
 */
@Data
public class WardRoomVO {

    /**
     * 病室ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /**
     * 病区ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long wardId;

    /**
     * 房间号
     */
    private String roomNo;

    /**
     * 房间名称
     */
    private String roomName;

    /**
     * 房间类型
     */
    private Integer roomType;

    /**
     * 房间类型文案
     */
    private String roomTypeText;

    /**
     * 排序号
     */
    private Integer sortNo;

    /**
     * 状态（0-停用 1-启用）
     */
    private Integer status;

    /**
     * 状态文案
     */
    private String statusText;

    /**
     * 门牌责任医师姓名（房间内在院患者的主管医师/主诊组长去重汇总，非房间存值）
     */
    private List<String> dutyDoctorNames = new ArrayList<>();

    /**
     * 门牌责任医师展示文案（多个用「、」连，空=未指定）
     */
    private String dutyDoctorText;

    /**
     * 门牌责任护士姓名（房间内在院患者的责任护士去重汇总，非房间存值）
     */
    private List<String> dutyNurseNames = new ArrayList<>();

    /**
     * 门牌责任护士展示文案（多个用「、」连，空=未指定）
     */
    private String dutyNurseText;

    /**
     * 备注
     */
    private String remark;

    /**
     * 床位总数（实时统计）
     */
    private Integer bedCount;

    /**
     * 已占用床位数（实时统计）
     */
    private Integer occupiedCount;

    /**
     * 房间内床位
     */
    private List<WardBedVO> beds = new ArrayList<>();
}
