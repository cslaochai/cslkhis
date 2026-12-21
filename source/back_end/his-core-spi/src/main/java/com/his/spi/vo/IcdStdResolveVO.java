package com.his.spi.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 临床码 → 医保贯标码的解析结果（跨模块出参）。
 *
 * <p>三个结论对应三个动作，调用方必须按 {@code state} 分支，不得自行判断列表长度：
 * 确定→自动换码；多选→让编码员选；无对应/未维护→拦截，不许默认放行。
 */
@Data
public class IcdStdResolveVO implements Serializable {

    /**
     * 解析状态：1-确定 2-多选 3-无对应码 4-未维护
     */
    private Integer state;

    /**
     * 解析状态文案（直接可用于报错提示）
     */
    private String stateText;

    /**
     * 临床码
     */
    private String srcCode;

    /**
     * 医保贯标码（仅 state=1 时非空）
     */
    private String ybCode;

    /**
     * 医保目录名称（仅 state=1 时非空）。清单与报文里的诊断/手术名称必须用它，
     * 临床名称进报文会被医保端判「编码与名称不符」。
     */
    private String ybName;

    /**
     * 候选医保码（state=2 时为全部候选；其余为空列表）
     */
    private List<String> candidates;
}
