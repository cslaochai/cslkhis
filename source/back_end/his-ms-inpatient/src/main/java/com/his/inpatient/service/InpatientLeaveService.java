package com.his.inpatient.service;

import com.his.common.base.PageResult;
import com.his.inpatient.dto.InpatientLeaveDTO;
import com.his.inpatient.vo.InpatientLeaveVO;

import java.util.List;

/**
 * 住院患者请假离院（申请 → 医师审批 → 离院登记 → 回院销假，菜单 320）。
 */
public interface InpatientLeaveService {

    /**
     * 请假台账分页：按患者、请假类型与状态、科室、申请日期区间筛。
     * 用于「患者请假离院」页查询卡。
     */
    PageResult<InpatientLeaveVO.Row> listPage(InpatientLeaveDTO.PageQuery query);

    /**
     * 单张请假单详情：含审批签名证据摘要与当前可用动作标记，联系电话已脱敏。
     * 用于「患者请假离院」页详情弹框、编辑回显与打印前的取数。
     */
    InpatientLeaveVO.Detail getDetailById(Long id);

    /**
     * 开单底稿：按住院记录带出患者快照与在途请假单张数，快照由服务端重查不采信前端传入。
     * 用于新建请假申请时填充表单抬头。
     */
    InpatientLeaveVO.Base base(Long admissionId);

    /**
     * 在院患者候选及其在途请假状态，支持关键字过滤与条数上限。
     * 用于「患者请假离院」页顶部的在院患者横幅。
     */
    List<InpatientLeaveVO.Inpatient> inpatients(String keyword, Integer limit);

    /**
     * 请假业务计数：待审批、已批准、已拒绝、已取消。
     * 用于「患者请假离院」页顶部统计卡。
     */
    InpatientLeaveVO.Stats stats();

    /**
     * 填写/修改申请单（仅待审批可改；一般项目服务端重查快照）
     */
    Long upsert(InpatientLeaveDTO.Upsert dto);

    /**
     * 审批：allow=true 批准（当前登录医师电子签名锁定）；allow=false 拒绝（必填理由）
     *
     * @param pin 签名人本次输入的 PIN（软签二次确认，明文不入库；仅批准分支用得上）
     */
    void approve(InpatientLeaveDTO.Approve dto, String pin);

    /**
     * 取消（仅待审批/已批准；必填原因）
     */
    void cancel(InpatientLeaveDTO.Cancel dto);

    /**
     * 登记离院（已批准 → 已离院）：患者凭批准单外出，登记实际离院时间
     */
    void checkOut(InpatientLeaveDTO.CheckOut dto);

    /**
     * 登记回院（已离院 → 已返回）：回院销假闭环，登记实际返回时间与返回情况
     */
    void checkIn(InpatientLeaveDTO.CheckIn dto);

    /**
     * 备案单打印计数（已批准可打印）
     */
    void print(InpatientLeaveDTO.Print dto);

    /**
     * 扫描「已离院且超过预计返回时间（含登记宽限）仍未销假」的请假单，向患者科室护理岗
     * 投递逾期核实待办（按时窗节流）。由定时触发器调用，也可供内部补跑。
     *
     * @return 本轮实际新投递的消息条数
     */
    int scanOverdueLeaves();
}
