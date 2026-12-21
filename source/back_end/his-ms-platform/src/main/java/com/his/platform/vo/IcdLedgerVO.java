package com.his.platform.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 码表全量台账行出参：以院内码表为主体逐条列出，右侧挂已维护的医保对照。
 *
 * <p>「待维护」只回答「今天该先做哪几条」，回答不了「还差多少」；这张台账用 mappingId 是否为空
 * 把缺口落到每一条码上，编码员能直接看出 6 万条码表里还有多少条没有医保码。
 */
@Data
public class IcdLedgerVO implements Serializable {

    /**
     * 码类别：1-诊断 2-手术操作
     */
    private Integer srcKind;

    /**
     * 院内临床码
     */
    private String srcCode;

    /**
     * 院内临床码名称
     */
    private String srcName;

    /**
     * 对照行主键ID，为空表示这条码还没有维护对照
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long mappingId;

    /**
     * 医保版贯标码
     */
    private String ybCode;

    /**
     * 医保码名称
     */
    private String ybName;

    /**
     * 对照关系：1-一对一 2-一对多 3-无对应码
     */
    private Integer relation;

    /**
     * 对照关系文案
     */
    private String relationText;

    /**
     * 确认标志：1-已核对 0-候选待核
     */
    private Integer verified;

    /**
     * 确认标志文案
     */
    private String verifiedText;

    /**
     * 核对人
     */
    private String verifier;

    /**
     * 核对时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime verifyTime;

    /**
     * 备注：官方映射表标「医保灰码」的说明落在这里，详情页要原样给编码员看
     */
    private String remark;
}
