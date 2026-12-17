package com.his.platform.service;

import com.his.platform.dto.EmployeeQualificationBatchUpsertDTO;
import com.his.platform.dto.EmployeeQualificationRenewalDTO;
import com.his.platform.dto.EmployeeQualificationUpsertDTO;
import com.his.platform.vo.EmployeeQualificationRenewalVO;
import com.his.platform.vo.EmployeeQualificationVO;

import java.util.List;

/**
 * 员工资格证书服务
 */
public interface EmployeeQualificationService {

    /**
     * 某员工的证书列表（按类型、发证日期排序）
     */
    List<EmployeeQualificationVO> listByEmployee(Long employeeId);

    /**
     * 新增或修改一本证书。
     * 同（员工, 类型, 编号）唯一，重复提交直接业务异常，不依赖撞库报 500。
     */
    void upsert(EmployeeQualificationUpsertDTO upsertDTO);

    /**
     * 批量保存一个人的多本证书：整批一个事务，任一条撞车（重复/不存在）整批回滚，
     * 报错带上是哪一本，避免「存了一半」没人知道。
     */
    void batchUpsert(EmployeeQualificationBatchUpsertDTO batchDTO);

    /**
     * 删除一本证书（本表无 del_flag，物理删）
     */
    void deleteById(Long id);

    /**
     * 换证登记：更新证书当前信息，并写入一条旧值→新值的换证留痕。
     */
    void renew(EmployeeQualificationRenewalDTO renewalDTO);

    /**
     * 某本证书的换证记录（按时间倒序）
     */
    List<EmployeeQualificationRenewalVO> listRenewals(Long qualificationId);

    /**
     * 扫描临期/已过期证书，按科室汇总发站内信给医务科或护理部（按证书×阶段×有效期幂等）。
     *
     * @return 本次新纳入预警的证书数
     */
    int notifyExpiring();
}
