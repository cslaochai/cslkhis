package com.his.platform.mapper;

import com.his.platform.vo.SimClinicRosterVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 仿真实验室门诊花名册只读查询。
 */
@Mapper
public interface SimRosterMapper {

    /**
     * 门诊科室下持 10013（医生）岗位且在职、有登录账号的员工，每人一行，连带本科室首个诊室。
     * 一行 = 一位可出诊医生；诊室只取启用诊室里 id 最小的那个，避免「医生×诊室」把花名册翻几倍。
     */
    @Select("""
            SELECT p.dept_id AS deptId, d.dept_name AS deptName,
                   p.employee_id AS doctorId, e.emp_name AS doctorName, u.user_name AS username,
                   r.id AS roomId, r.name AS roomName
            FROM sys_employee_post p
            JOIN sys_user u ON u.emp_id = p.employee_id AND u.status = 1 AND u.del_flag = 0
            JOIN sys_employee e ON e.id = p.employee_id AND e.status = 1 AND e.del_flag = 0
                AND e.employment_status = 1
            JOIN sys_role ro ON ro.id = p.role_id AND ro.role_code = '10013'
            JOIN sys_department d ON d.id = p.dept_id AND d.node_type = '2' AND d.status = 1
                AND d.del_flag = 0 AND FIND_IN_SET('1', d.dept_type)
            LEFT JOIN sys_clinic_room r ON r.id = (
                SELECT r2.id FROM sys_clinic_room r2
                WHERE r2.dept_id = p.dept_id AND r2.status = 1 AND r2.del_flag = 0
                ORDER BY r2.id LIMIT 1)
            WHERE e.dept_id = p.dept_id
            ORDER BY p.dept_id, p.employee_id
            """)
    List<SimClinicRosterVO> listDoctorClinics();

    /**
     * 各科室持 10020（门诊分诊护士）岗位的登录账号，每科取首条。
     */
    @Select("""
            SELECT p.dept_id AS deptId, u.user_name AS triageUsername
            FROM sys_employee_post p
            JOIN sys_user u ON u.emp_id = p.employee_id AND u.status = 1 AND u.del_flag = 0
            JOIN sys_role ro ON ro.id = p.role_id AND ro.role_code = '10020'
            ORDER BY p.dept_id, p.employee_id
            """)
    List<SimClinicRosterVO> listTriage();
}
