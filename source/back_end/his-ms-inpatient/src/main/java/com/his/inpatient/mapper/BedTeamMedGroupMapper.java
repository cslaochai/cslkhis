package com.his.inpatient.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.inpatient.entity.SysMedGroup;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 医疗组 Mapper（病区包床配置侧；唯一键 uk_med_group_code 不含 del_flag，删除走物理删）
 *
 * ⚠ 类名不叫 SysMedGroupMapper：platform 模块另有一份同名 @Mapper（bean 名 = 类名去包），
 * 两处同时被 @MapperScan 收进来会抛 ConflictingBeanDefinitionException，应用直接起不来。
 */
@Mapper
public interface BedTeamMedGroupMapper extends BaseMapper<SysMedGroup> {

    /**
     * 物理删除医疗组（软删的行会继续占着 uk_med_group_code 的编码键位）
     */
    @Delete("DELETE FROM sys_med_group WHERE id = #{id}")
    int purgeById(@Param("id") Long id);
}