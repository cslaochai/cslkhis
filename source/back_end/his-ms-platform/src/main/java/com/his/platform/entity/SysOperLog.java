package com.his.platform.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;


/**
 * 操作日志（按月分区，主键 id + oper_time；append-only，无逻辑删除）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_oper_log")
public class SysOperLog extends BaseEntity {

    /** 备注 */
    private String remark;



    /**
     * 业务模块码值（{@link com.his.common.enums.OperModuleEnum#getCode()}），对齐一级业务域
     */
    private String module;

    /**
     * 功能名（Controller 的 Swagger {@code @Tag} 名称，粒度为功能点/流程，不代表模块）
     */
    private String title;

    /**
     * 业务类型（0-其他 1-新增 2-修改 3-删除 4-授权 5-导出 6-导入 7-清空）
     */
    private Integer businessType;

    /**
     * 方法名称（Controller 方法名）
     */
    private String method;

    /**
     * 请求方式（GET/POST/PUT/DELETE）
     */
    private String requestMethod;

    /**
     * 操作人员
     */
    private String operName;

    /**
     * 操作人员ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long operId;

    /**
     * 部门名称
     */
    private String deptName;

    /**
     * 部门ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /**
     * 请求URL
     */
    private String operUrl;

    /**
     * 操作IP
     */
    private String operIp;

    /**
     * 操作地点（内网/外网，不做 IP 库猜测）
     */
    private String operLocation;

    /**
     * 请求参数（密码类字段已打码）
     */
    private String operParam;

    /**
     * 返回参数
     */
    private String jsonResult;

    /**
     * 操作状态（0-正常 1-异常）
     */
    private Integer status;

    /**
     * 错误消息
     */
    private String errorMsg;

    /**
     * 操作时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime operTime;

    /**
     * 请求追踪号（TraceIdFilter 写进 MDC 的 traceId，与字段留痕表同值）
     */
    private String traceId;

    /**
     * 消耗时间（毫秒）
     */
    private Long costTime;
}
