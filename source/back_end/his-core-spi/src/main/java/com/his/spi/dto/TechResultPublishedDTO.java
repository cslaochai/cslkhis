package com.his.spi.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 医技结果发布通知（进程内事务事件载荷，不是 HTTP 入参）。
 *
 * <p>医技审核/发布落库成功后发一次，体检、门诊、住院各自按 {@code techRecordId}
 * 找到自己挂的那几张结果行回填。事件只带「哪一张单发布了」，不带结果内容：
 * 各消费方的回填口径不一样（检验按明细编码逐行匹配，检查按结论整行落），
 * 把结果塞进来，这个契约就得取所有消费方口径的并集。
 *
 * <p>发布方与消费方仍然只依赖本契约（his-core-spi），医技不需要 import 任何业务模块。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TechResultPublishedDTO implements Serializable {

    /** 1-检验 2-检查 */
    private Integer techRecordType;

    /** 检验记录ID / 检查记录ID */
    private Long techRecordId;
}
