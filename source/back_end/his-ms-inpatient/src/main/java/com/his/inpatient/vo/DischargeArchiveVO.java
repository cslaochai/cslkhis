package com.his.inpatient.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 出院文书归档结果：返回落盘路径，前端提示用。
 */
@Data
public class DischargeArchiveVO implements Serializable {

    /** 是否生成了 PDF（false 表示只留了 HTML） */
    private Boolean pdf;

    /** 相对 his.upload.base-dir 的路径 */
    private String path;

    /** 绝对路径，方便本机直接打开文件夹 */
    private String absolutePath;
}