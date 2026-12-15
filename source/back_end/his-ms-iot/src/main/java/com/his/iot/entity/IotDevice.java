package com.his.iot.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 物联网设备档案（biz_iot_device）。
 * <p>
 * 这是设备科台账：设备编号/类型/位置/启停，<b>不承载"现在挂在谁身上"</b>——绑定关系在
 * {@link IotDeviceBind}（biz_iot_device_bind）。档案表的 bind_type/bind_id 是历史遗留列，新代码不读不写。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_iot_device")
public class IotDevice extends BaseEntity {

    /**
     * 设备编号（MQTT 主题里的设备标识，扫码扫到的就是它）
     */
    private String deviceNo;

    /**
     * 设备类型：coldchain/infusion/asset/env/gas/bed/dialysis/cabinet/uv/robot
     */
    private String deviceType;

    /**
     * 供电方式（411 补列）：mains 插电 / mains_backup 插电+后备电池 / battery 电池·换电 / battery_dock 电池·回桩充电。
     * <p>
     * 台账只标"怎么供电"，实时电量和低电提醒走遥测与告警，不在这里存快照值。
     */
    private String powerType;

    /**
     * 设备名称
     */
    private String deviceName;

    /**
     * 归属科室ID（台账登记用，不随患者转科变化）。数据权限按此列 IN 授权科室集合收口
     */
    private Long deptId;

    /**
     * 归属科室名称（台账登记用，不随患者转科变化）
     */
    private String deptName;

    /**
     * 安装位置
     */
    private String location;

    /**
     * 点位层级：1-区域报警 2-终端监测（仅 device_type=gas）。见 GasPointLevelEnum。
     */
    private Integer pointLevel;

    /**
     * 气体区域类型：1-手术部 2-重症医学科 3-抢救室 4-麻醉恢复室 5-内镜中心 6-产房
     * 7-新生儿科 8-血液透析 9-介入导管室 10-高压氧 11-普通病区（仅 device_type=gas）。见 GasAreaTypeEnum。
     */
    private Integer areaType;

    /**
     * 手术间ID（sys_operation_room.id）：区域点为空，终端点指明挂在哪一间
     */
    private Long roomId;

    /**
     * 点位位号：区域点是支路覆盖的手术间/床位区间（OR01-OR04、ICU-01~12），终端点是吊塔/治疗带位号
     */
    private String pointNo;

    /**
     * 气源支路：该点位取自哪条二级减压箱出口/立管，报警时用来判断是全院掉压还是单支路故障
     */
    private String supplySource;

    /**
     * 固定安装床位号（床垫/在床监测类设备专用，其他类型为空）。
     * 床垫跟床走、不跟患者走：患者转床由 ADT 换床，设备绑定关系不动。
     */
    private String bedNo;

    /**
     * 资产台账绑定的设备台账ID（asset 标签类与 robot 物流机器人共用）。设备台账在 platform 模块，
     * 本模块只存外键，展示时由前端调设备台账接口补编码/维保，不跨模块查表。
     */
    private Long equipmentId;

    /**
     * 启用状态（1-启用 0-停用）
     */
    private Integer enabled;

    /**
     * 删除标志（0-正常 1-删除）
     */
    @TableLogic
    private Integer delFlag;
}
