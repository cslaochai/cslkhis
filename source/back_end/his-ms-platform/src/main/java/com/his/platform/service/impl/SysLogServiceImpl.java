package com.his.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.his.common.base.PageResult;
import com.his.common.constant.DictTypeConst;
import com.his.common.enums.OperModuleEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.platform.dto.LogPageQueryDTO;
import com.his.platform.entity.SysAuditLog;
import com.his.platform.entity.SysFieldChangeLog;
import com.his.platform.entity.SysLoginLog;
import com.his.platform.entity.SysOperLog;
import com.his.platform.mapper.SysAuditLogMapper;
import com.his.platform.mapper.SysFieldChangeLogMapper;
import com.his.platform.mapper.SysLoginLogMapper;
import com.his.platform.mapper.SysOperLogMapper;
import com.his.platform.service.DictCacheService;
import com.his.platform.service.SysLogService;
import com.his.common.utils.UserUtils;
import com.his.platform.vo.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * 日志审计服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysLogServiceImpl implements SysLogService {


    /**
     * CSV 导出行上限：审计导出是给检查人员看的，不是给数据库做全量备份。
     */
    private static final int EXPORT_MAX = 5000;

    /**
     * 口令爆破嫌疑阈值（近24小时失败次数）
     */
    private static final int BRUTE_FORCE_THRESHOLD = 5;

    /**
     * 字段变更日志的默认查询窗口（天，含今天）。与前端日期控件默认值保持一致，
     * 只为兜住「没传时间条件」的调用；用户在界面上显式选的区间永远优先。
     */
    private static final int DEFAULT_WINDOW_DAYS = 7;

    
    private final DictCacheService dictCacheService;
    private final SysOperLogMapper sysOperLogMapper;
    private final SysLoginLogMapper sysLoginLogMapper;
    private final SysAuditLogMapper sysAuditLogMapper;
    private final SysFieldChangeLogMapper sysFieldChangeLogMapper;

    // 操作日志

    // 登录日志

    /**
     * 日期区间：入参只到天，上界必须补到 23:59:59 ——
     * 直接拿日期字符串比大小会把当天全部时点滤掉（G12 已踩）。
     */
    private static <T> void applyRange(LambdaQueryWrapper<T> wrapper, LogPageQueryDTO q,
                                       com.baomidou.mybatisplus.core.toolkit.support.SFunction<T, ?> column) {
        if (TextUtil.hasText(q.getBeginTime())) {
            wrapper.ge(column, parseDay(q.getBeginTime(), LocalTime.MIN));
        }
        if (TextUtil.hasText(q.getEndTime())) {
            wrapper.le(column, parseDay(q.getEndTime(), LocalTime.MAX.withNano(0)));
        }
    }

    // 审计日志

    private static LocalDateTime parseDay(String day, LocalTime time) {
        String d = day.trim();
        if (d.length() > 10) {
            d = d.substring(0, 10);
        }
        try {
            return LocalDateTime.of(LocalDate.parse(d), time);
        } catch (DateTimeParseException e) {
            throw new BusinessException("日期格式不正确，应为 yyyy-MM-dd：" + day);
        }
    }

    /**
     * 模块文案：枚举 code 翻译中文；认不出（含存量旧中文/空值）回落到原值，保证存量行不空白。
     */
    private static String moduleText(String code) {
        return OperModuleEnum.getLabel(code, code);
    }

    /**
     * 对象类型文本。认不出的码值**原样返回**而不是落成"未知"：
     * 新接一个对象忘了补这里，界面上会直接显示原始码值（一眼看出该补）；
     * 回落成"未知"的话这个缺口永远不会被发现（MEMORY：未知值不得渲染成某个合法值）。
     */
    static String bizTypeText(String v) {
        if (v == null) {
            return "未知";
        }
        return switch (v) {
            case "PATIENT" -> "患者主档";
            case "USER" -> "系统用户";
            case "EMPLOYEE" -> "员工档案";
            case "MEDICAL_RECORD" -> "门诊病历";
            case "INPATIENT_RECORD" -> "住院文书";
            // 系统管理域三类配置变更（2026-11-26 接入）：参数改动影响全院判定口径，
            // 字典改动影响所有页面的下拉与码值翻译，两者都必须能按对象类型单独筛。
            case "SYS_CONFIG" -> "系统参数";
            case "SYS_DICT" -> "数据字典";
            default -> v;
        };
    }

    // 字段级修改日志（第四本账，sql/159）

    /**
     * 变更类型：INSERT-建档 UPDATE-修改 ACTION-操作留痕（无字段级新旧值）。
     */
    static String changeTypeText(String v) {
        if (v == null) {
            return "未知";
        }
        return switch (v) {
            case "INSERT" -> "建档";
            case "UPDATE" -> "修改";
            case "ACTION" -> "操作";
            default -> v;
        };
    }

    private static String csv(Object v) {
        if (v == null) {
            return "";
        }
        String s = String.valueOf(v).replace("\r", " ").replace("\n", " ");
        return s.contains(",") || s.contains("\"") ? "\"" + s.replace("\"", "\"\"") + "\"" : s;
    }

    // 统计

    @Override
    public PageResult<OperLogListVO> operLogListPage(LogPageQueryDTO query) {
        String operator = TextUtil.trimToNull(query.getOperator());
        String module = TextUtil.trimToNull(query.getModule());
        String keyword = TextUtil.trimToNull(query.getKeyword());
        LambdaQueryWrapper<SysOperLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(operator != null, SysOperLog::getOperName, operator)
                .eq(module != null, SysOperLog::getModule, module)
                .eq(query.getBusinessType() != null, SysOperLog::getBusinessType, query.getBusinessType())
                .eq(query.getStatus() != null, SysOperLog::getStatus, query.getStatus());
        if (keyword != null) {
            wrapper.and(w -> w.like(SysOperLog::getOperUrl, keyword)
                    .or().like(SysOperLog::getMethod, keyword)
                    .or().like(SysOperLog::getOperIp, keyword));
        }
        applyRange(wrapper, query, SysOperLog::getOperTime);
        wrapper.orderByDesc(SysOperLog::getOperTime).orderByDesc(SysOperLog::getId);

        IPage<SysOperLog> page = sysOperLogMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        List<OperLogListVO> records = page.getRecords().stream().map(this::toOperVO).toList();
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    @Override
    public OperLogDetailVO operLogDetail(Long id) {
        SysOperLog row = sysOperLogMapper.selectById(id);
        if (row == null) {
            throw new BusinessException("操作日志不存在：" + id);
        }
        OperLogDetailVO vo = new OperLogDetailVO();
        vo.setId(row.getId());
        vo.setModule(row.getModule());
        vo.setModuleText(moduleText(row.getModule()));
        vo.setTitle(row.getTitle());
        vo.setBusinessType(row.getBusinessType());
        vo.setBusinessTypeText(dictCacheService.getDicDataLabel(DictTypeConst.OPER_BUSINESS_TYPE, row.getBusinessType()));
        vo.setMethod(row.getMethod());
        vo.setRequestMethod(row.getRequestMethod());
        vo.setOperName(row.getOperName());
        vo.setOperId(row.getOperId());
        vo.setDeptName(row.getDeptName());
        vo.setDeptId(row.getDeptId());
        vo.setOperUrl(row.getOperUrl());
        vo.setOperIp(row.getOperIp());
        vo.setOperLocation(row.getOperLocation());
        vo.setOperParam(row.getOperParam());
        vo.setJsonResult(row.getJsonResult());
        vo.setStatus(row.getStatus());
        vo.setStatusText(dictCacheService.getDicDataLabel(DictTypeConst.OPER_STATUS, row.getStatus()));
        vo.setErrorMsg(row.getErrorMsg());
        vo.setOperTime(row.getOperTime());
        vo.setCostTime(row.getCostTime());
        return vo;
    }

    // 导出

    @Override
    public PageResult<LoginLogVO> loginLogListPage(LogPageQueryDTO query) {
        String operator = TextUtil.trimToNull(query.getOperator());
        String keyword = TextUtil.trimToNull(query.getKeyword());
        LambdaQueryWrapper<SysLoginLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysLoginLog::getDelFlag, 0)
                .eq(query.getStatus() != null, SysLoginLog::getLoginStatus, query.getStatus());
        if (operator != null) {
            wrapper.and(w -> w.like(SysLoginLog::getUserName, operator).or().like(SysLoginLog::getRealName, operator));
        }
        if (keyword != null) {
            wrapper.and(w -> w.like(SysLoginLog::getLoginIp, keyword).or().like(SysLoginLog::getMsg, keyword));
        }
        applyRange(wrapper, query, SysLoginLog::getLoginTime);
        wrapper.orderByDesc(SysLoginLog::getLoginTime).orderByDesc(SysLoginLog::getId);

        IPage<SysLoginLog> page = sysLoginLogMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        List<LoginLogVO> records = page.getRecords().stream().map(this::toLoginVO).toList();
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    @Override
    public PageResult<AuditLogVO> auditLogListPage(LogPageQueryDTO query) {
        String operator = TextUtil.trimToNull(query.getOperator());
        String module = TextUtil.trimToNull(query.getModule());
        String operation = TextUtil.trimToNull(query.getOperation());
        String targetType = TextUtil.trimToNull(query.getTargetType());
        String targetId = TextUtil.trimToNull(query.getTargetId());
        String keyword = TextUtil.trimToNull(query.getKeyword());
        LambdaQueryWrapper<SysAuditLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysAuditLog::getDelFlag, 0)
                .like(module != null, SysAuditLog::getModule, module)
                .like(operation != null, SysAuditLog::getOperation, operation)
                .like(targetType != null, SysAuditLog::getTargetType, targetType)
                .like(targetId != null, SysAuditLog::getTargetId, targetId)
                .like(operator != null, SysAuditLog::getUserName, operator);
        if (query.getStatus() != null) {
            // 审计日志 status 口径：1-成功 0-失败（与操作日志相反，入参仍按"看结果"给）
            wrapper.eq(SysAuditLog::getStatus, query.getStatus());
        }
        if (keyword != null) {
            wrapper.and(w -> w.like(SysAuditLog::getContent, keyword)
                    .or().like(SysAuditLog::getTargetId, keyword)
                    .or().like(SysAuditLog::getIp, keyword));
        }
        applyRange(wrapper, query, SysAuditLog::getCreateTime);
        wrapper.orderByDesc(SysAuditLog::getCreateTime).orderByDesc(SysAuditLog::getId);

        IPage<SysAuditLog> page = sysAuditLogMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        List<AuditLogVO> records = page.getRecords().stream().map(this::toAuditVO).toList();
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    // 转换

    @Override
    public AuditLogVO auditLogDetail(Long id) {
        SysAuditLog row = sysAuditLogMapper.selectById(id);
        if (row == null || (row.getDelFlag() != null && row.getDelFlag() == 1)) {
            throw new BusinessException("审计日志不存在：" + id);
        }
        return toAuditVO(row);
    }

    @Override
    public PageResult<FieldChangeVO> fieldChangeListPage(LogPageQueryDTO query) {
        String bizType = TextUtil.trimToNull(query.getTargetType());
        String bizId = TextUtil.trimToNull(query.getTargetId());
        String field = TextUtil.trimToNull(query.getFieldName());
        String operator = TextUtil.trimToNull(query.getOperator());
        String keyword = TextUtil.trimToNull(query.getKeyword());
        LambdaQueryWrapper<SysFieldChangeLog> wrapper = new LambdaQueryWrapper<>();
        // 操作人用前缀匹配（likeRight）而不是 %xx%：235 万行的表上两侧通配让 idx_fc_operator
        // 彻底失效，且改走 (change_time,id) 逆序回表逐行过滤要 6.5s（实测）；
        // 前缀匹配走 idx_fc_operator(operator_name, change_time) 范围扫描，0.08ms。
        wrapper.eq(bizType != null, SysFieldChangeLog::getBizType, bizType)
                .eq(bizId != null, SysFieldChangeLog::getBizId, bizId)
                .likeRight(operator != null, SysFieldChangeLog::getOperatorName, operator);
        if (field != null) {
            // 等值而不是 like：字段名由前端下拉提供（fieldChangeFieldOptions），
            // 命中 idx_fc_field(field_label, change_time, id)，实测 0.2ms；
            // 两侧通配在 235 万行上要 2.3s（且索引整段失效），不值得为"随手打半个词"留这条路。
            wrapper.eq(SysFieldChangeLog::getFieldLabel, field);
        }
        // 关键字跨对象名 / 对象编号 / 字段中文名 / 新旧值 —— 审计问得最多的是
        // "某某患者的某某字段什么时候被改过"，只匹配一个列会让人以为没改过。
        if (keyword != null) {
            wrapper.and(w -> w.like(SysFieldChangeLog::getBizName, keyword)
                    .or().like(SysFieldChangeLog::getBizNo, keyword)
                    .or().like(SysFieldChangeLog::getFieldLabel, keyword)
                    .or().like(SysFieldChangeLog::getOldValue, keyword)
                    .or().like(SysFieldChangeLog::getNewValue, keyword));
        }
        applyRange(wrapper, query, SysFieldChangeLog::getChangeTime);
        // 无时间条件时兜一个默认窗口：本表 235 万行（单月 183 万），不设窗等于每次都让库
        // 在整张表里翻。页面已默认带近 7 天，这里兜的是「绕过前端直接打接口」和「用户手动清空日期」。
        // 只兜字段变更这本账：另外三本（操作 47 万 / 登录 5.8 万 / 审计 9.1 万）全表扫也不慢，
        // 兜了反而让「查全部历史」这件事变得没入口。
        if (!TextUtil.hasText(query.getBeginTime()) && !TextUtil.hasText(query.getEndTime())) {
            LocalDateTime end = LocalDateTime.now();
            wrapper.ge(SysFieldChangeLog::getChangeTime, end.minusDays(DEFAULT_WINDOW_DAYS - 1).toLocalDate().atStartOfDay());
        }
        // 排序键选择，两条路都实测过（235 万行）：
        // ① 无关键字 → (change_time DESC, id DESC)，正好被 idx_fc_time(change_time,id) 覆盖，
        //    反序索引扫描取前 10 行即停，0.24ms；深翻页（LIMIT 4990,10）11ms。
        // ② 有关键字（跨 5 列 LIKE，任何索引都用不上，必须逐行过滤）→ 若仍按 (change_time,id)
        //    排序，优化器会走 idx_fc_time 反序 + 235 万次随机回表，实测 7.5s；
        //    改成按主键倒序即变成聚簇索引顺序扫，3.7s。id 是雪花号单调递增，倒序仍是
        //    「最新在前」，且唯一无重复，分页稳定性比 (change_time,id) 更好。
        boolean fuzzy = keyword != null;
        if (fuzzy) {
            wrapper.orderByDesc(SysFieldChangeLog::getId);
        } else {
            wrapper.orderByDesc(SysFieldChangeLog::getChangeTime).orderByDesc(SysFieldChangeLog::getId);
        }

        // 总数由 MyBatis-Plus 精确统计（count 阶段自动剔除 ORDER BY），页面展示真实条数，不做封顶
        Page<SysFieldChangeLog> page = new Page<>(query.getPageNum(), query.getPageSize());
        IPage<SysFieldChangeLog> paged = sysFieldChangeLogMapper.selectPage(page, wrapper);
        List<FieldChangeVO> records = paged.getRecords().stream().map(this::toFieldChangeVO).toList();
        return PageResult.of(paged.getTotal(), paged.getCurrent(), paged.getSize(), paged.getPages(), records);
    }

    @Override
    public List<String> fieldChangeFieldOptions() {
        return sysFieldChangeLogMapper.selectFieldLabels();
    }

    @Override
    public List<FieldChangeVO> fieldChangeBatch(String batchNo) {
        // D-业务规则：@RequestParam 只挡「缺参」不挡空串/纯空格，非空与取值合法性混写且标量参数不许挂约束注解，DTO 注解无法表达，保留
        if (!TextUtil.hasText(batchNo)) {
            throw new BusinessException("批次号不能为空");
        }
        LambdaQueryWrapper<SysFieldChangeLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysFieldChangeLog::getBatchNo, batchNo.trim())
                .orderByAsc(SysFieldChangeLog::getId);
        return sysFieldChangeLogMapper.selectList(wrapper).stream().map(this::toFieldChangeVO).toList();
    }

    @Override
    public LogStatVO stat() {
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();
        LocalDateTime dayStart = TimeUtil.dayStart(today);
        LocalDateTime weekStart = TimeUtil.dayStart(today.minusDays(6));

        LogStatVO vo = new LogStatVO();
        vo.setOperTotal(count(new LambdaQueryWrapper<SysOperLog>(), sysOperLogMapper));
        vo.setOperToday(count(new LambdaQueryWrapper<SysOperLog>()
                .ge(SysOperLog::getOperTime, dayStart), sysOperLogMapper));
        vo.setOperFailToday(count(new LambdaQueryWrapper<SysOperLog>()
                .eq(SysOperLog::getStatus, 1).ge(SysOperLog::getOperTime, dayStart), sysOperLogMapper));
        vo.setOper7d(count(new LambdaQueryWrapper<SysOperLog>()
                .ge(SysOperLog::getOperTime, weekStart), sysOperLogMapper));

        vo.setLoginTotal(count(new LambdaQueryWrapper<SysLoginLog>().eq(SysLoginLog::getDelFlag, 0), sysLoginLogMapper));
        vo.setLoginToday(count(new LambdaQueryWrapper<SysLoginLog>().eq(SysLoginLog::getDelFlag, 0)
                .ge(SysLoginLog::getLoginTime, dayStart), sysLoginLogMapper));
        vo.setLoginFailToday(count(new LambdaQueryWrapper<SysLoginLog>().eq(SysLoginLog::getDelFlag, 0)
                .eq(SysLoginLog::getLoginStatus, 1).ge(SysLoginLog::getLoginTime, dayStart), sysLoginLogMapper));
        vo.setLogin7d(count(new LambdaQueryWrapper<SysLoginLog>().eq(SysLoginLog::getDelFlag, 0)
                .ge(SysLoginLog::getLoginTime, weekStart), sysLoginLogMapper));

        vo.setAuditTotal(count(new LambdaQueryWrapper<SysAuditLog>().eq(SysAuditLog::getDelFlag, 0), sysAuditLogMapper));
        vo.setAuditToday(count(new LambdaQueryWrapper<SysAuditLog>().eq(SysAuditLog::getDelFlag, 0)
                .ge(SysAuditLog::getCreateTime, dayStart), sysAuditLogMapper));
        vo.setAuditFailToday(count(new LambdaQueryWrapper<SysAuditLog>().eq(SysAuditLog::getDelFlag, 0)
                .eq(SysAuditLog::getStatus, 0).ge(SysAuditLog::getCreateTime, dayStart), sysAuditLogMapper));
        vo.setAudit7d(count(new LambdaQueryWrapper<SysAuditLog>().eq(SysAuditLog::getDelFlag, 0)
                .ge(SysAuditLog::getCreateTime, weekStart), sysAuditLogMapper));

        vo.setFieldChangeTotal(count(new LambdaQueryWrapper<SysFieldChangeLog>(), sysFieldChangeLogMapper));
        vo.setFieldChangeToday(count(new LambdaQueryWrapper<SysFieldChangeLog>()
                .ge(SysFieldChangeLog::getChangeTime, dayStart), sysFieldChangeLogMapper));
        vo.setFieldChange7d(count(new LambdaQueryWrapper<SysFieldChangeLog>()
                .ge(SysFieldChangeLog::getChangeTime, weekStart), sysFieldChangeLogMapper));

        vo.setRiskyAccounts(riskyAccounts(now.minusHours(24)));
        return vo;
    }

    private List<LogStatVO.RiskAccount> riskyAccounts(LocalDateTime since) {
        try {
            List<LoginFailAccountVO> rows = sysLoginLogMapper.selectFailAccounts(since, BRUTE_FORCE_THRESHOLD);
            List<LogStatVO.RiskAccount> list = new ArrayList<>();
            for (LoginFailAccountVO row : rows) {
                LogStatVO.RiskAccount a = new LogStatVO.RiskAccount();
                a.setUserName(row.getUserName());
                a.setFailCount(row.getFailCount());
                a.setLastFailTime(row.getLastFailTime());
                list.add(a);
            }
            return list;
        } catch (Exception e) {
            log.error("登录失败账号统计失败", e);
            return List.of();
        }
    }

    private <T> long count(LambdaQueryWrapper<T> wrapper, BaseMapper<T> mapper) {
        Long n = mapper.selectCount(wrapper);
        return n == null ? 0L : n;
    }

    @Override
    public String exportCsv(LogPageQueryDTO query) {
        int type = query.getLogType() == null ? 1 : query.getLogType();
        query.forExport(EXPORT_MAX);
        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF');
        switch (type) {
            case 2 -> {
                sb.append("用户名,姓名,登录IP,地点,浏览器,操作系统,状态,提示,登录时间\n");
                for (LoginLogVO r : loginLogListPage(query).getRecords()) {
                    sb.append(csv(r.getUserName())).append(',')
                            .append(csv(r.getRealName())).append(',')
                            .append(csv(r.getLoginIp())).append(',')
                            .append(csv(r.getLoginLocation())).append(',')
                            .append(csv(r.getBrowser())).append(',')
                            .append(csv(r.getOs())).append(',')
                            .append(csv(r.getLoginStatusText())).append(',')
                            .append(csv(r.getMsg())).append(',')
                            .append(r.getLoginTime() == null ? "" : r.getLoginTime()).append('\n');
                }
            }
            case 3 -> {
                sb.append("时间,操作人,模块,操作,对象类型,对象ID,内容,IP,结果\n");
                for (AuditLogVO r : auditLogListPage(query).getRecords()) {
                    sb.append(r.getCreateTime() == null ? "" : r.getCreateTime()).append(',')
                            .append(csv(r.getUserName())).append(',')
                            .append(csv(moduleText(r.getModule()))).append(',')
                            .append(csv(r.getOperation())).append(',')
                            .append(csv(r.getTargetType())).append(',')
                            .append(csv(r.getTargetId())).append(',')
                            .append(csv(r.getContent())).append(',')
                            .append(csv(r.getIp())).append(',')
                            .append(csv(r.getStatusText())).append('\n');
                }
            }
            case 4 -> {
                sb.append("时间,对象类型,对象编号,对象名称,字段,变更前,变更后,变更类型,操作人,科室,批次号\n");
                for (FieldChangeVO r : fieldChangeListPage(query).getRecords()) {
                    sb.append(r.getChangeTime() == null ? "" : r.getChangeTime()).append(',')
                            .append(csv(r.getBizTypeText())).append(',')
                            .append(csv(r.getBizNo())).append(',')
                            .append(csv(r.getBizName())).append(',')
                            .append(csv(r.getFieldLabel())).append(',')
                            .append(csv(r.getOldValue())).append(',')
                            .append(csv(r.getNewValue())).append(',')
                            .append(csv(r.getChangeTypeText())).append(',')
                            .append(csv(r.getOperatorName())).append(',')
                            .append(csv(r.getDeptName())).append(',')
                            .append(csv(r.getBatchNo())).append('\n');
                }
            }
            default -> {
                sb.append("时间,模块,功能,业务类型,方法,请求方式,操作人,科室,URL,IP,地点,状态,耗时(ms),失败原因\n");
                for (OperLogListVO r : operLogListPage(query).getRecords()) {
                    sb.append(r.getOperTime() == null ? "" : r.getOperTime()).append(',')
                            .append(csv(moduleText(r.getModule()))).append(',')
                            .append(csv(r.getTitle())).append(',')
                            .append(csv(r.getBusinessTypeText())).append(',')
                            .append(csv(r.getMethod())).append(',')
                            .append(csv(r.getRequestMethod())).append(',')
                            .append(csv(r.getOperName())).append(',')
                            .append(csv(r.getDeptName())).append(',')
                            .append(csv(r.getOperUrl())).append(',')
                            .append(csv(r.getOperIp())).append(',')
                            .append(csv(r.getOperLocation())).append(',')
                            .append(csv(r.getStatusText())).append(',')
                            .append(r.getCostTime() == null ? "" : r.getCostTime()).append(',')
                            .append(csv(r.getErrorMsg())).append('\n');
                }
            }
        }
        sb.append("\n# 本文件由系统导出，最多 ").append(EXPORT_MAX)
                .append(" 行；导出人：").append(csv(operatorName())).append('\n');
        return sb.toString();
    }

    /**
     * 操作日志的操作人。<b>不抛异常</b>：操作日志是旁路审计，构造失败绝不能打断业务。
     * 取不到就留空串，库里能看出「这条日志没有操作人」；塞个假名字反而是伪造审计痕迹。
     * 姓名单一口径取 realName，不回落 employeeName/username —— 那两个与库里其他操作人字段对不上。
     */
    private String operatorName() {
        var user = UserUtils.getCurrentUser();
        return user == null || !TextUtil.hasText(user.getRealName())
                ? "" : user.getRealName();
    }

    private OperLogListVO toOperVO(SysOperLog row) {
        OperLogListVO vo = new OperLogListVO();
        vo.setId(row.getId());
        vo.setModule(row.getModule());
        vo.setModuleText(moduleText(row.getModule()));
        vo.setTitle(row.getTitle());
        vo.setBusinessType(row.getBusinessType());
        vo.setBusinessTypeText(dictCacheService.getDicDataLabel(DictTypeConst.OPER_BUSINESS_TYPE, row.getBusinessType()));
        vo.setMethod(row.getMethod());
        vo.setRequestMethod(row.getRequestMethod());
        vo.setOperName(row.getOperName());
        vo.setOperId(row.getOperId());
        vo.setDeptName(row.getDeptName());
        vo.setOperUrl(row.getOperUrl());
        vo.setOperIp(row.getOperIp());
        vo.setOperLocation(row.getOperLocation());
        vo.setStatus(row.getStatus());
        vo.setStatusText(dictCacheService.getDicDataLabel(DictTypeConst.OPER_STATUS, row.getStatus()));
        vo.setOperTime(row.getOperTime());
        vo.setCostTime(row.getCostTime());
        vo.setErrorMsg(row.getErrorMsg() == null ? null : TextUtil.cut(row.getErrorMsg(), 200));
        return vo;
    }

    private LoginLogVO toLoginVO(SysLoginLog row) {
        LoginLogVO vo = new LoginLogVO();
        vo.setId(row.getId());
        vo.setUserName(row.getUserName());
        vo.setUserId(row.getUserId());
        vo.setRealName(row.getRealName());
        vo.setLoginIp(row.getLoginIp());
        vo.setLoginLocation(row.getLoginLocation());
        vo.setBrowser(row.getBrowser());
        vo.setOs(row.getOs());
        vo.setLoginStatus(row.getLoginStatus());
        vo.setLoginStatusText(dictCacheService.getDicDataLabel(DictTypeConst.LOGIN_STATUS, row.getLoginStatus()));
        vo.setMsg(row.getMsg());
        vo.setLoginTime(row.getLoginTime());
        vo.setUserAgent(row.getUserAgent());
        return vo;
    }

    private AuditLogVO toAuditVO(SysAuditLog row) {
        AuditLogVO vo = new AuditLogVO();
        vo.setId(row.getId());
        vo.setUserId(row.getUserId());
        vo.setUserName(row.getUserName());
        vo.setModule(row.getModule());
        vo.setModuleText(moduleText(row.getModule()));
        vo.setOperation(row.getOperation());
        vo.setTargetId(row.getTargetId());
        vo.setTargetType(row.getTargetType());
        vo.setContent(row.getContent());
        vo.setIp(row.getIp());
        vo.setStatus(row.getStatus());
        vo.setStatusText(dictCacheService.getDicDataLabel(DictTypeConst.AUDIT_LOG_STATUS, row.getStatus()));
        vo.setErrorMsg(row.getErrorMsg());
        vo.setCreateTime(row.getCreateTime());
        return vo;
    }

    private FieldChangeVO toFieldChangeVO(SysFieldChangeLog row) {
        FieldChangeVO vo = new FieldChangeVO();
        vo.setId(row.getId());
        vo.setBizType(row.getBizType());
        vo.setBizTypeText(bizTypeText(row.getBizType()));
        vo.setBizId(row.getBizId());
        vo.setBizNo(row.getBizNo());
        vo.setBizName(row.getBizName());
        vo.setFieldName(row.getFieldName());
        vo.setFieldLabel(row.getFieldLabel());
        vo.setOldValue(row.getOldValue());
        vo.setNewValue(row.getNewValue());
        vo.setChangeType(row.getChangeType());
        vo.setChangeTypeText(changeTypeText(row.getChangeType()));
        vo.setBatchNo(row.getBatchNo());
        vo.setOperatorId(row.getOperatorId());
        vo.setOperatorName(row.getOperatorName());
        vo.setDeptName(row.getDeptName());
        vo.setChangeTime(row.getChangeTime());
        vo.setRemark(row.getRemark());
        return vo;
    }
}