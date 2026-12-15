package com.his.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.platform.entity.SysFieldChangeLog;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 字段级修改日志 Mapper
 */
public interface SysFieldChangeLogMapper extends BaseMapper<SysFieldChangeLog> {

    /**
     * 字段中文名去重清单，供页面「字段」下拉。
     *
     * <p>走 idx_fc_field(field_label, change_time, id) 的松散索引扫描（covering index skip scan
     * for deduplication），235 万行实测 1.2ms；原先按天扫全表的 DISTINCT 是 1.1s。
     */
    @Select("SELECT DISTINCT field_label FROM sys_field_change_log "
            + "WHERE field_label <> '' ORDER BY field_label")
    List<String> selectFieldLabels();
}