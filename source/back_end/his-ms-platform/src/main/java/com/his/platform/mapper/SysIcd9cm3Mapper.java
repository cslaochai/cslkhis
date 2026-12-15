package com.his.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.platform.entity.SysIcd9cm3;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 手术操作编码 Mapper：ICD-9-CM-3 术式码表的读写入口。
 */
@Mapper
public interface SysIcd9cm3Mapper extends BaseMapper<SysIcd9cm3> {

    /**
     * 物理删除一条术式码。
     *
     * <p>本表唯一键 uk_op_code 不含 del_flag，软删后该编码会一直占着唯一键，
     * 「删掉再加同码」必然 Duplicate entry，所以维护入口的删除只能物理删。</p>
     */
    @Delete("DELETE FROM sys_icd9cm3 WHERE id = #{id}")
    int purgeById(@Param("id") Long id);
}
