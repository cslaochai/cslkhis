package com.his.patient.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.patient.entity.SysCheckupPackage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/**
 * 体检套餐 Mapper。套餐名唯一键含软删行，查重走不滤 del_flag 的裸 SQL。
 */
@Mapper
public interface SysCheckupPackageMapper extends BaseMapper<SysCheckupPackage> {

    /**
     * 含软删行查重（唯一键 uk_package_name 不看 del_flag）
     */
    @Select("SELECT id FROM sys_checkup_package WHERE package_name = #{name} LIMIT 1")
    Long selectIdByNameIncludeDeleted(@Param("name") String name);

    /**
     * 工作流终态回写定价审核结果。
     * <p>条件更新（仅 review_status=1 待审核可写）：重复回调 / 并发回调不会把已生效的套餐洗回驳回。
     */
    @Update("UPDATE sys_checkup_package SET review_status = #{reviewStatus}, approve_by = #{approveBy}, "
            + "approve_time = #{approveTime}, approve_opinion = #{approveOpinion}, update_by = #{updateBy} "
            + "WHERE id = #{id} AND review_status = 1 AND del_flag = 0")
    int markReviewResult(@Param("id") Long id, @Param("reviewStatus") Integer reviewStatus,
                         @Param("approveBy") String approveBy, @Param("approveTime") LocalDateTime approveTime,
                         @Param("approveOpinion") String approveOpinion, @Param("updateBy") String updateBy);
}
