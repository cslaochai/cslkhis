package com.his.platform.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.his.common.base.PageResult;
import com.his.platform.dto.PermApplyApproveDTO;
import com.his.platform.dto.PermApplyPageQueryDTO;
import com.his.platform.dto.PermApplyUpsertDTO;
import com.his.platform.entity.SysPermApply;
import com.his.platform.vo.PermApplyDetailVO;
import com.his.platform.vo.PermApplyEmployeeVO;
import com.his.platform.vo.PermApplyListVO;

import java.util.List;

/**
 * 权限申请（临时授权）服务。
 *
 * <p>全流程：科室负责人发起 → 信息科审批 → 审批通过落一条临时岗位（带失效日期）
 * → 到期前 3 天提醒 → 到期由定时任务自动回收 → 全程留申请单与日志。
 * 「权限」在本系统的落点是岗位（角色 × 科室），所以授权/回收都作用在 {@code sys_employee_post}。
 */
public interface SysPermApplyService extends IService<SysPermApply> {

    /**
     * 分页：scope=ALL/PENDING（待我审批）/MINE（我发起的）/EXPIRING（30 天内到期）。
     */
    PageResult<PermApplyListVO> listPage(PermApplyPageQueryDTO queryDTO);

    /**
     * 申请单详情（含理由、审批意见、回收时间）。
     */
    PermApplyDetailVO getDetailById(Long id);

    /**
     * 申请弹框的员工候选：按申请人科室收口，审批岗可见全院。
     */
    List<PermApplyEmployeeVO> selectEmployeeCandidates(String keyword);

    /**
     * 提交申请：落单 + 通知审批人。
     *
     * @return 申请单ID
     */
    Long submit(PermApplyUpsertDTO upsertDTO);

    /**
     * 审批：通过则落临时岗位并立即生效；驳回必须写意见。
     */
    void approve(PermApplyApproveDTO approveDTO);

    /**
     * 撤销/回收：待审批 → 申请人撤销；已生效 → 有审批权的人提前回收（下线临时岗位）。
     */
    void revoke(Long id);

    /**
     * 到期回收（定时）：失效日期已过的申请单下线岗位、回写状态并通知双方。
     *
     * @return 本次回收条数
     */
    int expireAndRecycle();

    /**
     * 到期提醒（定时）：3 天内到期且未提醒过的申请单，提醒申请人与被授权人。
     *
     * @return 本次提醒条数
     */
    int remindExpiring();
}