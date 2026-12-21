package com.his.platform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 医保对照批量导入入参。
 *
 * <p>为什么是文本而不是 multipart：医保局下发的对照表是 dbf/xlsx，编码员导出成 CSV 后
 * 由前端读成文本一次提交，省掉服务端文件落盘与格式解析；格式只有「临床码,医保码[,关系]」三列。
 */
@Data
public class IcdMappingImportDTO implements Serializable {

    /**
     * 码类别：1-诊断 2-手术（IcdCodeKindEnum）
     */
    @NotNull(message = "码类别不能为空")
    private Integer srcKind;

    /**
     * 对照文本，每行「临床码,医保码[,关系]」，逗号或制表符分隔，可带表头
     */
    @NotBlank(message = "导入内容不能为空")
    private String content;

    /**
     * 未写关系列时的默认对照关系，缺省 1（一对一）
     */
    private Integer relationDefault;
}
