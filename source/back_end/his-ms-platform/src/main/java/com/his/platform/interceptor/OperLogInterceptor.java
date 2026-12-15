package com.his.platform.interceptor;

import com.his.common.annotation.OperModule;
import com.his.common.enums.OperModuleEnum;
import com.his.common.util.TextUtil;
import com.his.common.entity.CurrentUser;
import com.his.platform.entity.SysOperLog;
import com.his.platform.filter.OperLogCachingFilter;
import com.his.platform.mapper.SysOperLogMapper;
import com.his.platform.support.OperLogResultMarker;
import com.his.platform.utils.RequestInfoUtils;
import com.his.common.utils.UserUtils;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.util.ContentCachingRequestWrapper;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 操作日志拦截器（操作日志）。
 */
@Slf4j
@Component
@Order(org.springframework.core.Ordered.HIGHEST_PRECEDENCE + 1000)
@RequiredArgsConstructor
public class OperLogInterceptor implements HandlerInterceptor {

    /**
     * 待落库的日志骨架（preHandle 存、afterCompletion 用）
     */
    public static final String ATTR_PENDING = "his.operLog.pending";
    /**
     * 开始时间
     */
    public static final String ATTR_START = "his.operLog.start";
    /**
     * 异常标记（由 OperLogExceptionMarker 写入）
     */
    public static final String ATTR_EXCEPTION = "his.operLog.exception";

    /**
     */
    private static final Set<String> READ_TAIL_EXACT = Set.of(
            "listPage", "selectList", "selectListPage", "getById", "getDetailById",
            "list", "tree", "options", "option", "summary", "stats", "stat", "overview",
            "count", "check", "match", "preview", "validate", "page", "scan",
            "login", "logout", "wxLogin", "sms", "sendSms", "captcha", "info", "postList", "roles");

    private static final String[] READ_PREFIX = {
            "list", "get", "select", "query", "search", "find", "count", "check",
            "match", "preview", "validate", "page", "tree", "option", "summary", "stat", "overview", "scan"};

    private static final String[] READ_SUFFIX = {
            "List", "Page", "Tree", "Options", "Summary", "Stat", "Stats", "Overview"};

    /**
     * 凭据类字段一律打码：日志里出现明文口令比没有日志更糟。
     */
    private static final Pattern SECRET_PATTERN = Pattern.compile(
            "\"(password|oldPassword|newPassword|confirmPassword|payPassword|token|accessToken|refreshToken"
                    + "|secret|smsCode|captcha|verificationCode)\"\\s*:\\s*\"[^\"]*\"",
            Pattern.CASE_INSENSITIVE);

    private static final int PARAM_MAX = 2000;

    /**
     * 无登录态入口（CA / 渠道异步回调等匿名接口）的操作日志归属：种子超管（employee_id=1, emp_code=E100001，库内恒在）。
     *
     * <p>为什么必须给值：{@code sys_oper_log} 的 {@code create_by} / {@code create_by_id} /
     * {@code update_by} / {@code update_by_id} 均为 NOT NULL，而 MetaObjectHandler 在取不到当前用户时直接 return，
     * 匿名请求的日志落库必抛 {@code Column 'create_by_id' cannot be null}（CA 推送回调已踩）。
     * 这类请求没有「谁干的」可归因，日志行由系统归属，业务写账的操作人仍按各自链路的
     * SystemOperatorContext 绑定，不在此处冒充。</p>
     */
    private static final long SYSTEM_OPERATOR_ID = 1L;
    private static final String SYSTEM_OPERATOR_NAME = "管理员";

    private final SysOperLogMapper sysOperLogMapper;

    private static String tail(String uri) {
        if (uri == null) {
            return "";
        }
        int i = uri.lastIndexOf('/');
        return i < 0 ? uri : uri.substring(i + 1);
    }

    /**
     * 读动作判定：末段整名命中死表，或以读前缀开头 / 读后缀结尾。
     */
    static boolean isReadAction(String tail) {
        if (tail == null || tail.isEmpty()) {
            return true;
        }
        String lower = tail.toLowerCase(Locale.ROOT);
        if (READ_TAIL_EXACT.contains(lower)) {
            return true;
        }
        for (String p : READ_PREFIX) {
            if (lower.startsWith(p)) {
                return true;
            }
        }
        for (String s : READ_SUFFIX) {
            if (tail.endsWith(s)) {
                return true;
            }
        }
        return false;
    }

    // 判定辅助

    /**
     * 业务类型（0-其他 1-新增 2-修改 3-删除 4-授权 5-导出 6-导入 7-清空）。
     * 顺序即优先级：deleteById 先判删除，techAuthUpsert 落到修改。
     */
    static int resolveBusinessType(String tail) {
        String k = tail.toLowerCase(Locale.ROOT);
        if (containsAny(k, "delete", "remove", "purge")) {
            return 3;
        }
        if (containsAny(k, "export", "download", "print")) {
            return 5;
        }
        if (containsAny(k, "import", "upload")) {
            return 6;
        }
        if (containsAny(k, "grant", "authorize", "rolemenu", "bindrole", "techauth", "assign")) {
            return 4;
        }
        if (containsAny(k, "clear", "reset", "truncate")) {
            return 7;
        }
        if (containsAny(k, "upsert", "update", "edit", "modify", "change", "cancel", "void", "revoke",
                "submit", "approve", "reject", "confirm", "execute", "settle", "charge", "refund",
                "switch", "bind", "unbind", "sign", "verify")) {
            return 2;
        }
        if (containsAny(k, "add", "create", "save", "insert", "register", "collect")) {
            return 1;
        }
        return 0;
    }

    private static boolean containsAny(String src, String... keys) {
        for (String k : keys) {
            if (src.contains(k)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 后端包段 → 一级业务域的兜底映射。Controller 未标 {@link OperModule} 时按包名主域归类；
     * 跨域 Controller（如 charge 包内的医保 Controller）用 {@code @OperModule} 显式纠正。
     */
    private static final Map<String, OperModuleEnum> PACKAGE_MODULE = new HashMap<>();

    static {
        PACKAGE_MODULE.put("outpatient", OperModuleEnum.OPD);
        PACKAGE_MODULE.put("inpatient", OperModuleEnum.IPD);
        PACKAGE_MODULE.put("operation", OperModuleEnum.OR);
        PACKAGE_MODULE.put("medicaltech", OperModuleEnum.MEDTECH);
        PACKAGE_MODULE.put("pharmacy", OperModuleEnum.PHARMACY);
        PACKAGE_MODULE.put("charge", OperModuleEnum.CHARGE);
        PACKAGE_MODULE.put("clinical", OperModuleEnum.QUALITY);
        PACKAGE_MODULE.put("patient", OperModuleEnum.PATIENT);
        PACKAGE_MODULE.put("app", OperModuleEnum.PATIENT);
        PACKAGE_MODULE.put("platform", OperModuleEnum.SYSTEM);
        PACKAGE_MODULE.put("ai", OperModuleEnum.AI);
        PACKAGE_MODULE.put("iot", OperModuleEnum.ASSET);
        PACKAGE_MODULE.put("workflow", OperModuleEnum.WORKFLOW);
    }

    /**
     * 业务模块码值：① Controller 类上的 {@link OperModule} 注解；② 包段兜底主域；③ {@link OperModuleEnum#OTHER}。
     * 模块对齐一级业务域，不再用 @Tag 功能名。
     */
    private static String resolveModule(Object handler) {
        if (handler instanceof HandlerMethod hm) {
            OperModule module = AnnotationUtils.findAnnotation(hm.getBeanType(), OperModule.class);
            if (module != null && module.value() != null) {
                return module.value().getCode();
            }
            String segment = resolvePackageSegment(hm.getBeanType());
            OperModuleEnum fallback = PACKAGE_MODULE.get(segment);
            return (fallback == null ? OperModuleEnum.OTHER : fallback).getCode();
        }
        return OperModuleEnum.OTHER.getCode();
    }

    /**
     * 取 Controller 全限定名中 {@code com.his.<segment>} 的段名。
     */
    private static String resolvePackageSegment(Class<?> beanType) {
        String pkg = beanType.getPackage() == null ? "" : beanType.getPackage().getName();
        String[] parts = pkg.split("\\.");
        return parts.length >= 3 ? parts[2] : "";
    }

    /**
     * 功能名：Controller 上的 @Tag（没有就退回类名去掉 Controller 后缀）。粒度是功能点/流程，不是模块。
     */
    private static String resolveTitle(Object handler) {
        if (handler instanceof HandlerMethod hm) {
            Tag tag = AnnotationUtils.findAnnotation(hm.getBeanType(), Tag.class);
            if (tag != null && TextUtil.hasText(tag.name())) {
                return TextUtil.cut(tag.name(), 100);
            }
            String simple = hm.getBeanType().getSimpleName();
            return TextUtil.cut(simple.endsWith("Controller") ? simple.substring(0, simple.length() - 10) : simple, 100);
        }
        return "系统";
    }

    private static String resolveMethodName(Object handler) {
        return handler instanceof HandlerMethod hm ? TextUtil.cut(hm.getMethod().getName(), 200) : null;
    }

    /**
     * 请求参数：queryString + 请求体（体由 OperLogCachingFilter 包装后缓存）。
     */
    private static String readParam(HttpServletRequest request) {
        StringBuilder sb = new StringBuilder();
        String qs = request.getQueryString();
        if (TextUtil.hasText(qs)) {
            sb.append(qs);
        }
        ContentCachingRequestWrapper wrapper = null;
        Object cached = request.getAttribute(OperLogCachingFilter.ATTR_CACHED);
        if (cached instanceof ContentCachingRequestWrapper w1) {
            wrapper = w1;
        } else if (request instanceof ContentCachingRequestWrapper w2) {
            wrapper = w2;
        }
        if (wrapper != null) {
            byte[] buf = wrapper.getContentAsByteArray();
            if (buf.length > 0) {
                if (sb.length() > 0) {
                    sb.append('&');
                }
                sb.append(new String(buf, StandardCharsets.UTF_8));
            }
        }
        return sb.toString();
    }

    static String mask(String json) {
        if (json == null || json.isEmpty()) {
            return json;
        }
        return SECRET_PATTERN.matcher(json).replaceAll("\"$1\":\"******\"");
    }

    /**
     * 审计四列的兜底：姓名一定有值，ID 为空时留给 MetaObjectHandler 按当前用户补
     * （患者账号的 create_by_id 是 user_id，不是员工ID，不能在此冒充成 1）。
     */
    private static void fillOperator(String operatorName, Long operatorId, SysOperLog row) {
        String name = TextUtil.hasText(operatorName) ? operatorName : SYSTEM_OPERATOR_NAME;
        row.setCreateBy(name);
        row.setUpdateBy(name);
        if (operatorId != null) {
            row.setCreateById(operatorId);
            row.setUpdateById(operatorId);
        }
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String method = request.getMethod();
        if (!"POST".equalsIgnoreCase(method) && !"DELETE".equalsIgnoreCase(method)) {
            return true;
        }
        String uri = request.getRequestURI();
        String tail = tail(uri);
        if (isReadAction(tail)) {
            return true;
        }
        try {
            SysOperLog row = new SysOperLog();
            row.setModule(resolveModule(handler));
            row.setTitle(resolveTitle(handler));
            row.setBusinessType(resolveBusinessType(tail));
            row.setMethod(resolveMethodName(handler));
            row.setRequestMethod(method.toUpperCase(Locale.ROOT));
            CurrentUser user = UserUtils.getCurrentUser();
            if (user != null) {
                row.setOperId(user.getEmployeeId());
                row.setOperName(user.getRealName());
                row.setDeptId(user.getDeptId());
                row.setDeptName(user.getDeptName());
            } else {
                // 匿名入口（如 CA 推送回调）：审计列 NOT NULL，归属系统超管
                row.setOperId(SYSTEM_OPERATOR_ID);
                row.setOperName(SYSTEM_OPERATOR_NAME);
            }
            row.setOperUrl(uri.length() > 500 ? uri.substring(0, 500) : uri);
            row.setOperIp(RequestInfoUtils.clientIp(request));
            row.setOperLocation(RequestInfoUtils.isPrivateIp(row.getOperIp()) ? "内网" : "外网");
            row.setOperTime(LocalDateTime.now());
            // 与 TraceIdFilter 的 MDC 键同名：审计查询时靠它把接口日志和字段留痕串成一条链
            row.setTraceId(MDC.get("traceId"));
            request.setAttribute(ATTR_PENDING, row);
            request.setAttribute(ATTR_START, System.currentTimeMillis());
        } catch (Exception e) {
            // 骨架拼不出来就放弃这一条，绝不影响业务
            log.warn("操作日志骨架构造失败 uri={}", uri, e);
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        Object pending = request.getAttribute(ATTR_PENDING);
        if (!(pending instanceof SysOperLog row)) {
            return;
        }
        Object startObj = request.getAttribute(ATTR_START);
        long start = startObj instanceof Long l ? l : System.currentTimeMillis();
        Object exObj = request.getAttribute(ATTR_EXCEPTION);
        Throwable real = exObj instanceof Throwable t ? t : ex;
        boolean businessFailed = Boolean.TRUE.equals(request.getAttribute(OperLogResultMarker.ATTR_FAILED));
        Object failMsg = request.getAttribute(OperLogResultMarker.ATTR_FAIL_MSG);
        try {
            row.setCostTime(System.currentTimeMillis() - start);
            boolean failed = real != null || businessFailed || response.getStatus() >= 400;
            row.setStatus(failed ? 1 : 0);
            row.setErrorMsg(real != null
                    ? TextUtil.cut(real.getClass().getSimpleName() + ": " + real.getMessage(), 1000)
                    : (failMsg == null ? null : TextUtil.cut(String.valueOf(failMsg), 1000)));
            row.setOperParam(TextUtil.cut(mask(readParam(request)), PARAM_MAX));
            // 审计四列 NOT NULL：匿名入口没有登录态，MetaObjectHandler 不会填，这里按操作人补齐，
            // 否则整条日志被 SQLIntegrityConstraintViolationException 拒写（业务早已成功，却查不到痕迹）
            fillOperator(row.getOperName(), row.getOperId(), row);
            sysOperLogMapper.insert(row);
        } catch (Exception e) {
            log.error("操作日志写入失败 uri={}", request.getRequestURI(), e);
        } finally {
            request.removeAttribute(ATTR_PENDING);
            request.removeAttribute(ATTR_START);
            request.removeAttribute(ATTR_EXCEPTION);
            request.removeAttribute(OperLogResultMarker.ATTR_FAILED);
            request.removeAttribute(OperLogResultMarker.ATTR_FAIL_MSG);
        }
    }
}
