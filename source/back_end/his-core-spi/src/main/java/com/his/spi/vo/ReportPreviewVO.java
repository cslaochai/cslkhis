package com.his.spi.vo;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 对外上报报文的只读预览：面向上报目标方的字段分段 + 明细表 + 缺失项提醒。
 * 前端据此渲染分段表格并拼出可复制的等宽全文，后端不再另存一份展示文本。
 */
@Data
@NoArgsConstructor
public class ReportPreviewVO implements Serializable {

    /**
     * 目标方码值（ReportTargetEnum）
     */
    private Integer targetCode;

    /**
     * 目标方名称
     */
    private String targetLabel;

    /**
     * 报文标题（如「传染病报告卡」「居民死亡医学证明」）
     */
    private String title;

    /**
     * 业务单号
     */
    private String bizNo;

    /**
     * 上报方式码值（ReportChannelModeEnum）
     */
    private Integer channelMode;

    /**
     * 上报方式名称
     */
    private String channelModeLabel;

    /**
     * 报文头字段
     */
    private List<ReportFieldVO> head = new ArrayList<>();

    /**
     * 分段
     */
    private List<ReportSectionVO> sections = new ArrayList<>();

    /**
     * 明细表
     */
    private List<ReportTableVO> tables = new ArrayList<>();

    /**
     * 缺失项提醒（缺 ICD、超时限、根本死因为空等），空列表表示无阻断项
     */
    private List<String> gaps = new ArrayList<>();

    /**
     * 提交提示：告诉操作员报文要带到哪个系统、录完回来登记什么
     */
    private String submitHint;
}
