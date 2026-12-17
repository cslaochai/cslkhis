package com.his.inpatient.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.inpatient.entity.SysWardRoom;
import com.his.inpatient.vo.WardBedVO;
import com.his.inpatient.vo.WardRoomVO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 病室 Mapper（房间是床位的空间父级，床位坐标仍在 sys_bed）
 */
@Mapper
public interface SysWardRoomMapper extends BaseMapper<SysWardRoom> {

    /**
     * 病区下的病室列表（床位总数/占用数实时取自 sys_bed，不冗余存储）
     */
    @Select("""
            SELECT r.id            AS id,
                   r.ward_id       AS wardId,
                   r.room_no       AS roomNo,
                   r.room_name     AS roomName,
                   r.room_type     AS roomType,
                   r.sort_no       AS sortNo,
                   r.status        AS status,
                   r.remark        AS remark,
                   (SELECT COUNT(1) FROM sys_bed b
                     WHERE b.room_id = r.id AND b.del_flag = 0) AS bedCount,
                   (SELECT COUNT(1) FROM sys_bed b
                     WHERE b.room_id = r.id AND b.del_flag = 0 AND b.bed_status = 2) AS occupiedCount
              FROM sys_ward_room r
             WHERE r.ward_id = #{wardId} AND r.del_flag = 0
             ORDER BY r.sort_no, r.room_no
            """)
    List<WardRoomVO> selectRoomList(@Param("wardId") Long wardId);

    /**
     * 病区下的床位（房间内展示用，带占用患者姓名）
     */
    @Select("""
            SELECT b.bed_id       AS bedId,
                   b.room_id      AS roomId,
                   b.bed_no       AS bedNo,
                   b.bed_type     AS bedType,
                   b.bed_status   AS bedStatus,
                   b.patient_id   AS patientId,
                   b.remark       AS remark,
                   p.patient_name AS patientName
              FROM sys_bed b
                       LEFT JOIN biz_patient p ON p.id = b.patient_id AND p.del_flag = 0
             WHERE b.ward_id = #{wardId} AND b.del_flag = 0 AND b.room_id IS NOT NULL
             ORDER BY b.room_id, b.bed_no
            """)
    List<WardBedVO> selectBedList(@Param("wardId") Long wardId);

    /**
     * 房间排序号：排到该病区末尾
     */
    @Select("SELECT IFNULL(MAX(sort_no), 0) + 1 FROM sys_ward_room WHERE ward_id = #{wardId} AND del_flag = 0")
    Integer nextSortNo(@Param("wardId") Long wardId);

    /**
     * 物理删：唯一键 uk_ward_room_no(ward_id, room_no) 不含 del_flag，软删的行会继续占键位
     */
    @Delete("DELETE FROM sys_ward_room WHERE id = #{id}")
    int purgeById(@Param("id") Long id);
}
