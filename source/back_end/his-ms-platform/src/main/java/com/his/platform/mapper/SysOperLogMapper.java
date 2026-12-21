package com.his.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.platform.entity.SysOperLog;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * 操作日志 Mapper（只读侧；写入由 OperLogInterceptor 旁路落库）。
 */
@Mapper
public interface SysOperLogMapper extends BaseMapper<SysOperLog> {

    /**
     * 物理删除早于给定时刻的操作日志，单批 limit 行。
     *
     * <p>{@code BaseEntity.del_flag} 带 {@code @TableLogic}，{@code remove()} 只软删；
     * 软删的行仍占着 888MB 数据页，缓冲池照样被冲刷，清理等于没做，必须物理删。
     *
     * <p>走 idx_oper_time(oper_time)；分批是为了不让单个事务挂住几十万行 undo，
     * 也是为了让仿真还在写库时删除不会长时间持锁。
     */
    @Delete("DELETE FROM sys_oper_log WHERE oper_time < #{before} ORDER BY id LIMIT #{batch}")
    int purgeBefore(@Param("before") LocalDateTime before, @Param("batch") int batch);

    /**
     * 兜底：不看到期时间，直接按最老的 id 顺序删一批（表超过行数上限时用）。
     */
    @Delete("DELETE FROM sys_oper_log ORDER BY id LIMIT #{batch}")
    int purgeOldest(@Param("batch") int batch);
}