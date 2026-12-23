package com.his.operation.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 临床规则详情出参：主档字段 + 词表清单。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class QcRuleDetailVO extends QcRuleListVO implements Serializable {

    /**
     * 词表清单（按 sortOrder 升序，含停用词，便于维护页回显）
     */
    private List<QcRuleTermVO> terms;

    /**
     * 创建人
     */
    private String createBy;

    /**
     * 创建时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}