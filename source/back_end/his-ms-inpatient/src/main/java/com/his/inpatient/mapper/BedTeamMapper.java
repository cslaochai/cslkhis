package com.his.inpatient.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.inpatient.dto.BedTeamQueryDTO;
import com.his.inpatient.dto.MedGroupPageQueryDTO;
import com.his.inpatient.vo.BedTeamDefaultVO;
import com.his.inpatient.vo.BedTeamRowVO;
import com.his.inpatient.vo.MedGroupVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 医护包床配置查询 Mapper（列名已按 docs/01-初始化DDL 逐表核对）
 */
@Mapper
public interface BedTeamMapper {

    /**
     * 医疗组分页（带包干床数）。窄查询：bedIds 不在这里查，编辑回显另走 selectGroupDetail。
     */
    @Select("""
            <script>
            SELECT g.id            AS id,
                   g.group_code    AS groupCode,
                   g.group_name    AS groupName,
                   g.dept_id       AS deptId,
                   g.dept_name     AS deptName,
                   g.ward_id       AS wardId,
                   g.ward_name     AS wardName,
                   g.leader_id   AS chiefDoctorId,
                   g.leader_name AS chiefDoctorName,
                   g.status        AS status,
                   g.remark        AS remark,
                   (SELECT COUNT(1) FROM sys_med_group_bed b
                     WHERE b.group_id = g.id AND b.del_flag = 0 AND b.status = 1) AS bedCount
              FROM sys_med_group g
             WHERE g.del_flag = 0
             <if test="q.wardId != null and q.wardId != 0">
               AND g.ward_id = #{q.wardId}
             </if>
             <if test="q.deptId != null and q.deptId != 0">
               AND g.dept_id = #{q.deptId}
             </if>
             <if test="q.status != null">
               AND g.status = #{q.status}
             </if>
             <if test="q.keyword != null and q.keyword != ''">
               AND (g.group_code LIKE CONCAT('%', #{q.keyword}, '%')
                    OR g.group_name LIKE CONCAT('%', #{q.keyword}, '%')
                    OR g.leader_name LIKE CONCAT('%', #{q.keyword}, '%'))
             </if>
             ORDER BY g.ward_id, g.group_code
            </script>
            """)
    IPage<MedGroupVO> selectGroupPage(IPage<MedGroupVO> page, @Param("q") MedGroupPageQueryDTO query);

    /**
     * 医疗组详情（编辑回显用，只在这一条里查 bedIds）
     */
    @Select("""
            SELECT g.id            AS id,
                   g.group_code    AS groupCode,
                   g.group_name    AS groupName,
                   g.dept_id       AS deptId,
                   g.dept_name     AS deptName,
                   g.ward_id       AS wardId,
                   g.ward_name     AS wardName,
                   g.leader_id   AS chiefDoctorId,
                   g.leader_name AS chiefDoctorName,
                   g.status        AS status,
                   g.remark        AS remark
              FROM sys_med_group g
             WHERE g.id = #{id} AND g.del_flag = 0
            """)
    MedGroupVO selectGroupDetail(@Param("id") Long id);

    /**
     * 某医疗组的包干床位ID
     */
    @Select("SELECT bed_id FROM sys_med_group_bed WHERE group_id = #{groupId} AND del_flag = 0")
    List<Long> selectBedIdsByGroup(@Param("groupId") Long groupId);

    /**
     * 病区包床对照（每行一张床）。单病区床位量有限，整表返回，不分页。
     */
    @Select("""
            <script>
            SELECT b.bed_id      AS bedId,
                   b.bed_no      AS bedNo,
                   IFNULL(r.room_no, '') AS roomNo,
                   b.ward_id     AS wardId,
                   IFNULL(w.ward_name, '') AS wardName,
                   b.dept_id     AS deptId,
                   IFNULL(d.dept_name, '') AS deptName,
                   b.bed_status  AS bedStatus,
                   mg.id             AS groupId,
                   mg.group_name     AS groupName,
                   mg.leader_id   AS chiefDoctorId,
                   mg.leader_name AS chiefDoctorName,
                   n0.nurse_id   AS nurseId,
                   n0.nurse_name AS nurseName,
                   n1.nurse_id   AS dayNurseId,
                   n1.nurse_name AS dayNurseName,
                   n2.nurse_id   AS nightNurseId,
                   n2.nurse_name AS nightNurseName
              FROM sys_bed b
              LEFT JOIN sys_ward w       ON w.ward_id = b.ward_id
              LEFT JOIN sys_ward_room r  ON r.id = b.room_id AND r.del_flag = 0
              LEFT JOIN sys_department d ON d.id = b.dept_id AND d.del_flag = 0
              LEFT JOIN sys_med_group_bed mgb ON mgb.bed_id = b.bed_id
                                             AND mgb.del_flag = 0 AND mgb.status = 1
              LEFT JOIN sys_med_group mg ON mg.id = mgb.group_id AND mg.del_flag = 0
              LEFT JOIN sys_ward_nurse_bed n0 ON n0.bed_id = b.bed_id AND n0.shift = 0
                                             AND n0.del_flag = 0 AND n0.status = 1
              LEFT JOIN sys_ward_nurse_bed n1 ON n1.bed_id = b.bed_id AND n1.shift = 1
                                             AND n1.del_flag = 0 AND n1.status = 1
              LEFT JOIN sys_ward_nurse_bed n2 ON n2.bed_id = b.bed_id AND n2.shift = 2
                                             AND n2.del_flag = 0 AND n2.status = 1
             WHERE b.del_flag = 0
               AND b.ward_id = #{q.wardId}
             <if test="q.keyword != null and q.keyword != ''">
               AND (b.bed_no LIKE CONCAT('%', #{q.keyword}, '%')
                    OR r.room_no LIKE CONCAT('%', #{q.keyword}, '%')
                    OR mg.group_name LIKE CONCAT('%', #{q.keyword}, '%')
                    OR n0.nurse_name LIKE CONCAT('%', #{q.keyword}, '%'))
             </if>
             ORDER BY b.bed_no
            </script>
            """)
    List<BedTeamRowVO> selectTeamRows(@Param("q") BedTeamQueryDTO q);

    /**
     * 某张床的默认医疗组与主诊医师（一张床同一时刻只归一个组）
     */
    @Select("""
            SELECT mg.id AS groupId, mg.group_name AS groupName,
                   mg.leader_id AS doctorId, mg.leader_name AS doctorName
              FROM sys_med_group_bed mgb
              JOIN sys_med_group mg ON mg.id = mgb.group_id AND mg.del_flag = 0 AND mg.status = 1
             WHERE mgb.bed_id = #{bedId} AND mgb.del_flag = 0 AND mgb.status = 1
             ORDER BY mgb.id
             LIMIT 1
            """)
    BedTeamDefaultVO selectDefaultDoctor(@Param("bedId") Long bedId);

    /**
     * 某张床的默认责任护士：优先「不限班次」，其次白班，最后夜班
     */
    @Select("""
            SELECT nurse_id AS nurseId, nurse_name AS nurseName
              FROM sys_ward_nurse_bed
             WHERE bed_id = #{bedId} AND del_flag = 0 AND status = 1
             ORDER BY CASE shift WHEN 0 THEN 0 WHEN 1 THEN 1 ELSE 2 END, id
             LIMIT 1
            """)
    BedTeamDefaultVO selectDefaultNurse(@Param("bedId") Long bedId);
}