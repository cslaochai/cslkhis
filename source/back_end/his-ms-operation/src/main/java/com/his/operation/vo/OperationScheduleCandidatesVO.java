package com.his.operation.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 排台弹框的人员候选：按申请单的申请科室 + 术式级别 + 技术授权收口。
 *
 * <ul>
 *   <li>主刀：申请科室医生岗 + 手术授权等级 ≥ 手术级别（含限定术式校验）；</li>
 *   <li>助手：申请科室医生岗 + 有效手术授权（任意等级，可多选）；</li>
 *   <li>麻醉：角色 10041 麻醉医师 + 麻醉授权等级 ≥ 手术级别；</li>
 *   <li>护士：角色 10042 手术室护士（在职且岗位有效）。</li>
 * </ul>
 */
@Data
public class OperationScheduleCandidatesVO implements Serializable {

    /**
     * 主刀医师候选
     */
    private List<OperationStaffOptionVO> surgeons;

    /**
     * 助手候选
     */
    private List<OperationStaffOptionVO> assistants;

    /**
     * 麻醉医师候选
     */
    private List<OperationStaffOptionVO> anesthetists;

    /**
     * 巡回/洗手护士候选
     */
    private List<OperationStaffOptionVO> nurses;
}