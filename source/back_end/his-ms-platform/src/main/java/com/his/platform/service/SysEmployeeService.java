package com.his.platform.service;

import com.his.common.base.PageResult;
import com.his.platform.dto.EmployeeLeaveDTO;
import com.his.platform.dto.EmployeePostDTO;
import com.his.platform.dto.EmployeeQueryDTO;
import com.his.platform.dto.EmployeeUpsertDTO;
import com.his.platform.vo.EmployeeVO;

import java.util.List;

/** 员工档案服务：医护员工名册的查询、维护与岗位联动（角色×科室）的业务收口。 */
public interface SysEmployeeService {

    /**
     * 员工档案分页：按姓名、员工类型筛选，科室条件按当前岗位的数据范围收口，敏感字段脱敏后输出。
     * 用于「员工管理」页查询卡与名册表格。
     */
    PageResult<EmployeeVO> listPage(EmployeeQueryDTO queryDTO);

    /**
     * 员工下拉候选：一次取全量不分页，结果按主键升序（与排班记录里存的员工标识同一套顺序）。
     * 用于排班面板名册与手术、麻醉、预约、值班、转诊等页面选「哪位员工」的下拉。
     *
     * @param queryDTO onlyScheduled=true 时口径切为「区间内已排班的人」，科室条件改按排班的出诊科室过滤
     */
    List<EmployeeVO> selectList(EmployeeQueryDTO queryDTO);

    /**
     * 编辑表单的回显数据源，**不脱敏**：前端整对象回写时脱敏值会把真号洗成星号（不可逆数据损坏）。
     * 列表与下拉是另两个口径，只有那两个才脱敏。
     */
    EmployeeVO getInfo(Long id);

    /**
     * 取当前登录员工的档案详情（含签名笔迹），供结诊处方签名、检查检验报告审核引用笔迹。
     * 从登录态取 employeeId，不收参数；取不到登录员工时返回 null（患者账号等场景）。
     */
    EmployeeVO currentInfo();

    /**
     * @return 面向用户的操作结果文案（新增/修改两条路文案不同）
     */
    String upsert(EmployeeUpsertDTO upsertDTO);

    /**
     * 办理离职/退休：终止任职关系、停用账号、吊销有效签名证书，并通知医务科备案。
     *
     * <p>与「停用账号」分开：停用只改 status，不调本方法，也不会动证书。
     *
     * @return 面向用户的操作结果文案
     */
    String leave(EmployeeLeaveDTO leaveDTO);

    /**
     * 删除员工档案，并连带清空该员工的全部岗位（角色×科室）配置。
     * 用于「员工管理」页操作列的删除动作。
     */
    void delete(Long id);

    /**
     * 独立保存某员工的岗位（岗位调配弹框专用）：只整体替换岗位，不碰档案其他字段。
     *
     * @param employeeId 员工ID
     * @param posts      岗位列表；空集合 = 显式清空
     * @return 排班影响提示（被移出/失效的科室里还挂着未来排班）；无影响返回 null
     */
    String savePosts(Long employeeId, List<EmployeePostDTO> posts);

    /**
     * 独立维护某员工的签名笔迹（签名笔迹弹框专用）：只更新 sign_image，不碰其他字段。
     *
     * @param employeeId 员工ID
     * @param signImage base64 PNG；空串 = 清除笔迹
     */
    void saveSignImage(Long employeeId, String signImage);
}
