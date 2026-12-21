package com.his.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.platform.entity.SysFieldChangeLog;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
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

    /**
     * 物理删除早于给定时刻的字段变更日志，单批 limit 行。
     *
     * <p>必须物理删：{@code BaseEntity.del_flag} 带 {@code @TableLogic}，{@code remove()} 只会软删，
     * 行还占着 732MB 的数据页与 518MB 的索引，缓冲池照样被冲刷——这条清理等于没做。
     *
     * <p>走 idx_fc_time(change_time) 定位，批内按 id 升序；分批是为了不让一个事务挂住几十万行 undo。
     */
    @Delete("DELETE FROM sys_field_change_log WHERE change_time < #{before} ORDER BY id LIMIT #{batch}")
    int purgeBefore(@Param("before") LocalDateTime before, @Param("batch") int batch);

    /**
     * 兜底：不看到期时间，直接按最老的 id 顺序删一批（表超过行数上限时用）。
     */
    @Delete("DELETE FROM sys_field_change_log ORDER BY id LIMIT #{batch}")
    int purgeOldest(@Param("batch") int batch);
}