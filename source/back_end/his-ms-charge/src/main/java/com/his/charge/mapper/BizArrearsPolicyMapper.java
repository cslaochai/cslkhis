package com.his.charge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.charge.entity.BizArrearsPolicy;
import com.his.charge.vo.ArrearsPatientVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 欠费管控 Mapper。
 */
@Mapper
public interface BizArrearsPolicyMapper extends BaseMapper<BizArrearsPolicy> {

    /**
     * 在院欠费患者榜全量（不分页，由 service 内存过滤/排序/分页）。
     *
     * <p>口径必须与 {@code InpatientAccountService.arrearsView} 逐项对应（同一个患者两个页面两个欠费额
     * 就等于没有口径）：已发生 = L1 应收净额（{@code fee_status<>4} 的正负行合计）；
     * 已收 = 账单上直接收的钱（{@code bill_id IS NOT NULL}，收正退负净额）；本系统不设住院预交金，没有院前预存；
     * 已核销 = 欠费处置审批通过并核销落账的金额（{@code apply_status=3}），核销不是收款、不进支付流水，只在这里减。
     * 只列在院（admit_status=1）；欠费 = max(0, 已发生 − 已收 − 已核销) > 0，按欠费额倒序。
     *
     * <p>性能：{@code biz_fee_record} 有 28 万行，聚合列 amount 不在 {@code idx_fee_encounter} 里，
     * 优化器会选它然后逐行回表，实测 4.8s；{@code idx_fee_arrears(encounter_type, del_flag, fee_status,
     * encounter_id, amount)} 是覆盖索引，强制走它后同一聚合 0.5s。**不要删 FORCE INDEX**：不加时优化器
     * 估价两者相同，仍然选回表那条。
     *
     * <p>外层包子查询：保留原结构，防止后续谁把它改回 MP 分页时 join 优化把 LEFT JOIN 删掉。
     */
    @Select("""
            <script>
            SELECT * FROM (
              SELECT a.admission_id AS admissionId, a.admission_no AS admissionNo,
                     a.patient_id AS patientId, p.patient_no AS patientNo,
                     p.patient_name AS patientName, p.gender AS gender, p.age AS age,
                     p.medical_insurance_type AS insuranceType,
                     d.dept_name AS deptName, w.ward_name AS wardName, b.bed_no AS bedNo,
                     e.emp_name AS doctorName,
                     a.diagnosis AS diagnosis, a.admit_time AS admitTime,
                     DATEDIFF(IFNULL(a.discharge_time, NOW()), a.admit_time) + 1 AS inpatientDays,
                     IFNULL(fr.tot, 0) AS chargedAmount,
                     GREATEST(IFNULL(fr.tot, 0) - IFNULL(bc.net, 0) - IFNULL(wo.off, 0), 0) AS arrearsAmount
                FROM biz_admission a
                JOIN biz_patient p ON p.id = a.patient_id AND p.del_flag = 0
                LEFT JOIN sys_department d ON d.id = a.dept_id AND d.del_flag = 0
                LEFT JOIN sys_ward w ON w.ward_id = a.ward_id
                LEFT JOIN sys_bed b ON b.bed_id = a.bed_id AND b.del_flag = 0
                LEFT JOIN sys_employee e ON e.id = a.admit_doctor_id AND e.del_flag = 0
                LEFT JOIN (SELECT encounter_id, SUM(amount) tot FROM biz_fee_record FORCE INDEX(idx_fee_arrears)
                            WHERE del_flag = 0 AND fee_status &lt;&gt; 4 AND encounter_type = 2
                            GROUP BY encounter_id) fr
                       ON fr.encounter_id = a.admission_id
                LEFT JOIN (SELECT encounter_id, SUM(amount) net FROM biz_payment_txn
                            WHERE del_flag = 0 AND txn_status = 1 AND bill_id IS NOT NULL
                              AND encounter_type = 2 GROUP BY encounter_id) bc
                       ON bc.encounter_id = a.admission_id
                LEFT JOIN (SELECT admission_id, SUM(apply_amount) off FROM biz_arrears_disposal
                            WHERE del_flag = 0 AND apply_status = 3
                            GROUP BY admission_id) wo
                       ON wo.admission_id = a.admission_id
               WHERE a.del_flag = 0 AND a.admit_status = 1
            ) t
            WHERE t.arrearsAmount &gt; 0
            ORDER BY t.arrearsAmount DESC
            </script>
            """)
    List<ArrearsPatientVO> selectArrearsBoardList();
}
