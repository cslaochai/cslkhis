package com.his.inpatient.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.constant.DictTypeConst;
import com.his.common.constant.ReferralCoordRoleConst;
import com.his.common.constant.SystemConfigKeyConst;
import com.his.common.enums.MessageHandleStatusEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.inpatient.dto.ReferralDTO;
import com.his.inpatient.entity.BizReferral;
import com.his.common.enums.ReferralDirectionEnum;
import com.his.common.enums.ReferralStatusEnum;
import com.his.inpatient.mapper.BizReferralMapper;
import com.his.inpatient.service.ReferralService;
import com.his.inpatient.vo.*;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.BizTypeEnum;
import com.his.spi.service.SystemFacadeService;
import com.his.spi.service.DeptScopeService;
import com.his.spi.service.DictCacheService;
import com.his.spi.service.DutyRosterFacadeService;
import com.his.spi.service.RedisSequenceService;
import com.his.spi.service.SysMessageService;
import com.his.common.utils.UserUtils;
import com.his.spi.vo.DutyOfficerBriefVO;
import com.his.spi.vo.EmployeeBriefVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 双向转诊服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralServiceImpl extends ServiceImpl<BizReferralMapper, BizReferral> implements ReferralService {

    /**
     * 待确认多久算超时（系统参数：duty.coord.referral_pending_hours，缺失/非法回落 2 小时）
     */
    private static final int DUTY_REFERRAL_HOURS_FALLBACK = 2;

    /**
     * 同一张单对同一个人两次催办的最小间隔（小时）。
     *
     * <p>与上面的「超时阈值」是两件事：阈值判「多久没确认算超时」，间隔判「多久提醒一次」。
     * 过去两者共用一个 2 小时参数，钉死的单子一天能催 8 轮 —— 收件人只会把待办当噪音。
     */
    private static final int ESCALATE_REPEAT_HOURS = 24;

    /**
     * 办公时间起点（含）：此刻到 {@link #OFFICE_END_HOUR} 之间由医务科转诊协调岗承接
     */
    private static final int OFFICE_START_HOUR = 8;

    /**
     * 办公时间终点（不含）：此后到次日 08:00 属非办公时间，由当日行政总值班代接
     */
    private static final int OFFICE_END_HOUR = 18;

    /** 医务科承接时的交办说明 */
    private static final String NOTE_COORDINATOR = "请医务科转诊协调岗落实：上转确认上级医院接诊科室与转运安排，"
            + "下转确认基层机构接收；落实后到「双向转诊」办理确认接收。";

    /** 总值班代接时的交办说明：代接不等于改归属，次日必须回交 */
    private static final String NOTE_DUTY_PROXY = "【非办公时间代接】请当日总值班先联系转入方确认接收并安排转运，记录结果；"
            + "次日 08:00 前把未办结的单回交医务科转诊协调岗继续跟进（总值班不代表转诊归属）。";

    private final RedisSequenceService redisSequenceService;

    private final BizReferralMapper bizReferralMapper;

    private final DictCacheService dictCacheService;
    /**
     * 当日行政总值班：只在非办公时间代接转诊协调（办公时间归医务科，见 ReferralCoordRoleConst）
     */
    private final DutyRosterFacadeService dutyRosterService;
    private final SysMessageService sysMessageService;
    private final SystemFacadeService systemFacadeService;
    private final DeptScopeService deptScopeService;

    /**
     * 转诊单发起/接收任一科室在授权范围内即可见（跨科转诊本身是合法业务）
     */
    private void assertReferralAccessible(Long fromDeptId, Long toDeptId) {
        if (deptScopeService.canAccessDept(fromDeptId) || deptScopeService.canAccessDept(toDeptId)) {
            return;
        }
        throw new BusinessException("该数据所属科室不在当前岗位的数据范围内");
    }

    @Transactional(rollbackFor = Exception.class)
    public ReferralVO create(ReferralDTO.Create dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        int direction = dto.getDirection() == null ? ReferralDirectionEnum.UP.getCode() : dto.getDirection();
        if (!TextUtil.hasText(dto.getToHospital()) && dto.getToDeptId() == null) {
            throw new BusinessException("院际转诊必须填转入医院，院内转诊必须选转入科室");
        }
        // 转入科室是业务目标不受限，只校验发起科室
        if (dto.getFromDeptId() != null) {
            deptScopeService.assertDeptAccessible(dto.getFromDeptId());
        }
        BizReferral r = new BizReferral();
        r.setReferralNo(nextReferralNo());
        r.setPatientId(dto.getPatientId());
        r.setVisitId(dto.getVisitId());
        r.setAdmissionId(dto.getAdmissionId());
        r.setFromDeptId(dto.getFromDeptId());
        r.setToDeptId(dto.getToDeptId());
        r.setToHospital(TextUtil.trim(dto.getToHospital()));
        r.setReason(dto.getReason().trim());
        r.setDirection(direction);
        r.setDiagnosis(dto.getDiagnosis());
        r.setContactPhone(dto.getContactPhone());
        r.setReferralStatus(ReferralStatusEnum.PENDING.getCode());
        r.setReferralTime(TimeUtil.nowSeconds());
        r.setRemark(dto.getRemark());
        r.setCreateBy(operatorUser.getRealName());
        bizReferralMapper.insert(r);
        // 转诊是跨院动作，协调归医务科（办公时间）／总值班（非办公时间代接）：登记即让他知道，别等患者家属来问
        notifyCoordinatorOnCreate(r);
        return toVo(r, loadDeptNames());
    }

    public IPage<ReferralVO> listPage(ReferralDTO.PageQuery q) {
        LambdaQueryWrapper<BizReferral> w = new LambdaQueryWrapper<BizReferral>()
                .eq(q.getPatientId() != null, BizReferral::getPatientId, q.getPatientId())
                .eq(q.getDirection() != null, BizReferral::getDirection, q.getDirection())
                .eq(q.getReferralStatus() != null, BizReferral::getReferralStatus, q.getReferralStatus())
                .like(TextUtil.hasText(q.getToHospital()), BizReferral::getToHospital, TextUtil.trim(q.getToHospital()))
                .orderByDesc(BizReferral::getReferralTime)
                .orderByDesc(BizReferral::getReferralId);
        List<Long> deptIds = deptScopeService.scopedDeptIds(null);
        if (deptIds != null) {
            w.and(x -> x.in(BizReferral::getFromDeptId, deptIds).or().in(BizReferral::getToDeptId, deptIds));
        }
        IPage<BizReferral> page = bizReferralMapper.selectPage(new Page<>(q.getPageNum(), q.getPageSize()), w);
        Map<Long, String> deptNames = loadDeptNames();
        return page.convert(r -> toVo(r, deptNames));
    }

    public ReferralVO getDetailById(Long referralId) {
        BizReferral r = requireReferral(referralId);
        assertReferralAccessible(r.getFromDeptId(), r.getToDeptId());
        return toVo(r, loadDeptNames());
    }

    @Transactional(rollbackFor = Exception.class)
    public ReferralVO audit(ReferralDTO.Audit dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizReferral r = requireReferral(dto.getReferralId());
        assertReferralAccessible(r.getFromDeptId(), r.getToDeptId());
        if (!Objects.equals(r.getReferralStatus(), ReferralStatusEnum.PENDING.getCode())) {
            throw new BusinessException("只有待确认的转诊单可以确认（当前：" + statusText(r) + "）");
        }
        r.setReferralStatus(ReferralStatusEnum.CONFIRMED.getCode());
        if (dto.getToDeptId() != null) {
            r.setToDeptId(dto.getToDeptId());
        }
        r.setAuditBy(operatorUser.getEmployeeId());
        r.setAuditName(operatorUser.getRealName());
        r.setAuditTime(TimeUtil.nowSeconds());
        r.setAuditRemark(dto.getAuditRemark());
        r.setUpdateBy(operatorUser.getRealName());
        r.setUpdateTime(r.getAuditTime());
        bizReferralMapper.updateById(r);
        // 确认接收 = 协调动作已落地，协调待办随之收口（不关就是「单子已确认、待办还在催」，与急诊升级同口径）
        closeCoordTodos(r.getReferralId(), MessageHandleStatusEnum.PROCESSED.getCode());
        return toVo(r, loadDeptNames());
    }

    @Transactional(rollbackFor = Exception.class)
    public ReferralVO finish(ReferralDTO.Finish dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizReferral r = requireReferral(dto.getReferralId());
        assertReferralAccessible(r.getFromDeptId(), r.getToDeptId());
        if (!Objects.equals(r.getReferralStatus(), ReferralStatusEnum.CONFIRMED.getCode())) {
            throw new BusinessException("只有已确认的转诊单可以完成（当前：" + statusText(r) + "）");
        }
        r.setReferralStatus(ReferralStatusEnum.FINISHED.getCode());
        r.setFinishTime(TimeUtil.nowSeconds());
        r.setFinishRemark(dto.getFinishRemark());
        r.setUpdateBy(operatorUser.getRealName());
        r.setUpdateTime(r.getFinishTime());
        bizReferralMapper.updateById(r);
        closeCoordTodos(r.getReferralId(), MessageHandleStatusEnum.PROCESSED.getCode());
        return toVo(r, loadDeptNames());
    }

    @Transactional(rollbackFor = Exception.class)
    public ReferralVO cancel(ReferralDTO.Cancel dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizReferral r = requireReferral(dto.getReferralId());
        assertReferralAccessible(r.getFromDeptId(), r.getToDeptId());
        if (Objects.equals(r.getReferralStatus(), ReferralStatusEnum.FINISHED.getCode())) {
            throw new BusinessException("已完成的转诊单不能取消");
        }
        if (Objects.equals(r.getReferralStatus(), ReferralStatusEnum.CANCELLED.getCode())) {
            throw new BusinessException("该转诊单已取消");
        }
        r.setReferralStatus(ReferralStatusEnum.CANCELLED.getCode());
        r.setRemark((r.getRemark() == null ? "" : r.getRemark() + "；") + "取消原因：" + dto.getCancelReason().trim());
        r.setUpdateBy(operatorUser.getRealName());
        r.setUpdateTime(TimeUtil.nowSeconds());
        bizReferralMapper.updateById(r);
        // 取消是终态：退回开单科室后没人再需要这条待办，按「已关闭」而不是「已处理」留痕
        closeCoordTodos(r.getReferralId(), MessageHandleStatusEnum.CLOSED.getCode());
        return toVo(r, loadDeptNames());
    }

    /**
     * 转诊单状态推进即收口全院协调待办。
     *
     * <p>此前 audit/finish/cancel 三处都没有收口：单子 2026-09-28 登记、12-15 已确认，
     * 12-12 那批催办待办到今天还挂在收件人待办里（全库 duty-coord 未处理峰值 215 条）。
     * 急诊升级、值班呼叫、病案归档都做了这一动作，转诊漏了整整一层。
     */
    private void closeCoordTodos(Long referralId, int targetStatus) {
        sysMessageService.closeTodoByBiz(BizTypeEnum.DUTY_COORD.getType(), referralId, targetStatus);
    }

    /**
     * 转诊登记即通知转诊协调人：办公时间发医务科转诊协调岗，非办公时间发当日总值班代接。
     *
     * <p>为什么不只靠患者/开单医生自己联系：上转要联系上级医院的接诊科室并安排转运车辆，
     * 下转要联系社区卫生中心确认接收 —— 这两件事都不在开单医生的能力范围内，
     * 过去全靠打电话，打没打、谁接的，事后无从查证。落在待办里，链条才完整。
     *
     * <p>为什么不再直接发总值班：行政总值班按职能科室滚动排班，轮到信息科、保卫科就是信息科、
     * 保卫科接单（2026-12-12 信息科管理员一天收到 16 条转诊协调待办，全部来自 9 月挂住的 4 张老单）。
     * 国卫办医政发〔2024〕21 号要求转诊由固定职能部门承接，总值班只在非办公时间代表院长处理事务。
     */
    private void notifyCoordinatorOnCreate(BizReferral r) {
        List<CoordReceiver> receivers = resolveReceivers();
        if (receivers.isEmpty()) {
            log.warn("[双向转诊] {} 已登记但医务科未设转诊协调岗、当日总值班也未排班，转诊协调无人接手", r.getReferralNo());
            return;
        }
        String dirText = r.getDirection() != null && r.getDirection() == ReferralDirectionEnum.DOWN.getCode() ? "下转" : "上转";
        String title = "转诊协调（" + dirText + "）：" + r.getReferralNo();
        String base = String.format("转诊单 %s（%s，转入 %s）已登记，请协调：%s。患者诊断：%s；联系电话：%s。",
                r.getReferralNo(), dirText,
                TextUtil.hasText(r.getToHospital()) ? r.getToHospital() : "院内",
                r.getReason(),
                TextUtil.hasText(r.getDiagnosis()) ? r.getDiagnosis() : "未填",
                TextUtil.hasText(r.getContactPhone()) ? r.getContactPhone() : "未填");
        ReferralNotifyPayloadVO payload = new ReferralNotifyPayloadVO();
        payload.setReferralNo(r.getReferralNo());
        payload.setDirection(dirText);
        payload.setToHospital(r.getToHospital());
        payload.setDiagnosis(r.getDiagnosis());
        payload.setContactPhone(r.getContactPhone());
        String payloadJson = cn.hutool.json.JSONUtil.toJsonStr(payload);
        for (CoordReceiver receiver : receivers) {
            sysMessageService.sendSystemMessage(receiver.employeeId(), receiver.employeeName(), title,
                    base + (receiver.dutyProxy() ? NOTE_DUTY_PROXY : NOTE_COORDINATOR),
                    BizTypeEnum.DUTY_COORD.getType(), r.getReferralId(),
                    "warning", payloadJson, 0);
        }
    }

    /**
     * 待确认超时 → 催转诊协调人（定时 + 手工补跑）。
     *
     * <p>两个时间参数各管一件事：「超时阈值」判多久没确认算超时（duty.coord.referral_pending_hours，默认 2 小时），
     * 「重发间隔」判同一张单对同一个人多久提醒一次（{@link #ESCALATE_REPEAT_HOURS}，24 小时）。
     * 过去两者共用一个 2 小时参数，一张 9 月挂住的单在 12-12 一天被催 8 轮、每轮 4 条 —— 收件人只会当噪音。
     *
     * <p>催到被确认（1）、完成（2）或取消（3）为止不静默：单子还挂着就要有人知道。
     *
     * @return 本轮发出的待办条数
     */
    public int escalatePending() {
        int hours = dutyReferralHours();
        LocalDateTime deadLine = LocalDateTime.now().minusHours(hours);
        List<BizReferral> pending = bizReferralMapper.selectList(new LambdaQueryWrapper<BizReferral>()
                .eq(BizReferral::getReferralStatus, ReferralStatusEnum.PENDING.getCode())
                .lt(BizReferral::getReferralTime, deadLine)
                .orderByAsc(BizReferral::getReferralTime));
        if (pending.isEmpty()) {
            return 0;
        }
        List<CoordReceiver> receivers = resolveReceivers();
        if (receivers.isEmpty()) {
            log.warn("[双向转诊] {} 条转诊单待确认已超过 {} 小时，但医务科未设转诊协调岗、当日总值班也未排班，无法催办",
                    pending.size(), hours);
            return 0;
        }
        int sent = 0;
        for (BizReferral r : pending) {
            long waited = r.getReferralTime() == null ? 0
                    : java.time.Duration.between(r.getReferralTime(), LocalDateTime.now()).toHours();
            String dirText = r.getDirection() != null && r.getDirection() == ReferralDirectionEnum.DOWN.getCode() ? "下转" : "上转";
            String title = "转诊待确认超时：" + r.getReferralNo() + "（" + dirText + "，已挂 " + waited + " 小时）";
            String base = String.format("转诊单 %s（%s，转入 %s）登记后 %d 小时仍为「待确认」（超时阈值 %d 小时）。"
                            + "请推进：联系转入方确认接收，或说明无法转诊的原因并退回开单科室。",
                    r.getReferralNo(), dirText,
                    TextUtil.hasText(r.getToHospital()) ? r.getToHospital() : "院内",
                    waited, hours);
            ReferralEscalatePayloadVO payload = new ReferralEscalatePayloadVO();
            payload.setReferralNo(r.getReferralNo());
            payload.setDirection(dirText);
            payload.setToHospital(r.getToHospital());
            payload.setWaitedHours(waited);
            payload.setDiagnosis(r.getDiagnosis());
            payload.setContactPhone(r.getContactPhone());
            String payloadJson = cn.hutool.json.JSONUtil.toJsonStr(payload);
            for (CoordReceiver receiver : receivers) {
                try {
                    if (sentWithinHours(r.getReferralId(), receiver.employeeId(), ESCALATE_REPEAT_HOURS)) {
                        continue;
                    }
                    if (sysMessageService.sendSystemMessage(receiver.employeeId(), receiver.employeeName(), title,
                            base + (receiver.dutyProxy() ? NOTE_DUTY_PROXY : NOTE_COORDINATOR),
                            BizTypeEnum.DUTY_COORD.getType(), r.getReferralId(),
                            "urgent", payloadJson, 0)) {
                        sent++;
                    }
                } catch (Exception ex) {
                    log.error("[双向转诊] {} 催办失败（收件人 {}）：{}", r.getReferralNo(), receiver.employeeName(), ex.getMessage(), ex);
                }
            }
        }
        if (sent > 0) {
            log.warn("[双向转诊] 本次发出 {} 条待确认超时待办（超时阈值 {} 小时，重发间隔 {} 小时）", sent, hours, ESCALATE_REPEAT_HOURS);
        }
        return sent;
    }

    /**
     * 本轮转诊协调待办该发给谁。
     *
     * <p>办公时间（08:00–18:00，与全院总值班白/夜班分界一致）归医务科转诊协调岗；
     * 其余时段由当日行政总值班代接，正文写明次日回交。两者都取不到人时返回空，由调用方告警。
     */
    private List<CoordReceiver> resolveReceivers() {
        if (inOfficeHours()) {
            List<CoordReceiver> coordinators = coordinatorReceivers();
            if (!coordinators.isEmpty()) {
                return coordinators;
            }
        }
        DutyOfficerBriefVO duty = dutyRosterService.current();
        if (duty != null && duty.getEmployeeId() != null) {
            return List.of(new CoordReceiver(duty.getEmployeeId(), duty.getEmployeeName(), true));
        }
        // 总值班没排班：宁可回落到医务科（次日补办），也别让单子悬空没人接
        return coordinatorReceivers();
    }

    /**
     * 医务科转诊协调岗：{@link ReferralCoordRoleConst#COORDINATOR_ROLES} 里所有在岗人员都发。
     *
     * <p>不按角色优先级二选一：转诊协调是同一件事，谁先办谁闭环，办完 closeTodoByBiz 会把
     * 其他人的同名待办一起收口，不会留下「两个人各挂一条」。
     */
    private List<CoordReceiver> coordinatorReceivers() {
        List<CoordReceiver> receivers = new ArrayList<>();
        try {
            for (String roleCode : ReferralCoordRoleConst.COORDINATOR_ROLES) {
                List<EmployeeBriefVO> employees = systemFacadeService.listActiveEmployeesByPost(null, null, roleCode);
                if (employees == null) {
                    continue;
                }
                for (EmployeeBriefVO employee : employees) {
                    boolean exists = receivers.stream().anyMatch(x -> Objects.equals(x.employeeId(), employee.getId()));
                    if (!exists && employee.getId() != null) {
                        receivers.add(new CoordReceiver(employee.getId(), employee.getEmpName(), false));
                    }
                }
            }
        } catch (Exception ex) {
            log.error("[双向转诊] 医务科转诊协调岗取人失败：{}", ex.getMessage(), ex);
        }
        return receivers;
    }

    /**
     * 是否办公时间（08:00–18:00）：与全院总值班的白班/夜班分界同口径，不另立一套时段
     */
    private boolean inOfficeHours() {
        int hour = LocalDateTime.now().getHour();
        return hour >= OFFICE_START_HOUR && hour < OFFICE_END_HOUR;
    }

    private boolean sentWithinHours(Long referralId, Long receiverId, int hours) {
        try {
            // 只跟「催办类（urgent）」判重：登记时那条 warning 是通知不是催办，
            // 把它算进来会让超时催办永远发不出去（同一 bizId 已被"发过"）。
            return sysMessageService.sentWithinHours(BizTypeEnum.DUTY_COORD.getType(), referralId, receiverId, "urgent", hours);
        } catch (Exception ex) {
            log.error("[双向转诊] 判重查询失败，本轮跳过 referralId={}：{}", referralId, ex.getMessage());
            return true;
        }
    }

    /**
     * 转诊协调待办收件人
     *
     * @param employeeId   收件员工ID
     * @param employeeName 收件人姓名
     * @param dutyProxy    true = 非办公时间由总值班代接（正文要写明次日回交医务科）
     */
    private record CoordReceiver(Long employeeId, String employeeName, boolean dutyProxy) {
    }

    private int dutyReferralHours() {
        try {
            String configValue = systemFacadeService.findConfigValue(SystemConfigKeyConst.DUTY_COORD_REFERRAL_PENDING_HOURS);
            if (!TextUtil.hasText(configValue)) {
                return DUTY_REFERRAL_HOURS_FALLBACK;
            }
            int v = Integer.parseInt(configValue.trim());
            return v > 0 ? v : DUTY_REFERRAL_HOURS_FALLBACK;
        } catch (Exception ex) {
            return DUTY_REFERRAL_HOURS_FALLBACK;
        }
    }

    private BizReferral requireReferral(Long id) {
        BizReferral r = bizReferralMapper.selectById(id);
        if (r == null || (r.getDelFlag() != null && r.getDelFlag() == 1)) {
            throw new BusinessException("转诊单不存在");
        }
        return r;
    }

    private String statusText(BizReferral r) {
        return dictCacheService.getDicDataLabel(DictTypeConst.REFERRAL_STATUS, r.getReferralStatus());
    }

    /**
     * 单号 REF + yyyyMMddHHmmss + 3 位随机，唯一索引兜底
     */
    private String nextReferralNo() {
        return redisSequenceService.generateReferralNo();
    }

    private Map<Long, String> loadDeptNames() {
        return bizReferralMapper.selectDeptMap().stream()
                .filter(m -> m.getId() != null)
                .collect(Collectors.toMap(DeptMapRowVO::getId,
                        m -> m.getDeptName() == null ? "" : m.getDeptName(),
                        (a, b) -> a));
    }

    private ReferralVO toVo(BizReferral r, Map<Long, String> deptNames) {
        ReferralVO vo = new ReferralVO();
        org.springframework.beans.BeanUtils.copyProperties(r, vo);
        vo.setDirectionText(dictCacheService.getDicDataLabel(DictTypeConst.REFERRAL_DIRECTION, r.getDirection()));
        vo.setReferralStatusText(dictCacheService.getDicDataLabel(DictTypeConst.REFERRAL_STATUS, r.getReferralStatus()));
        vo.setFromDeptName(r.getFromDeptId() == null ? null : deptNames.get(r.getFromDeptId()));
        vo.setToDeptName(r.getToDeptId() == null ? null : deptNames.get(r.getToDeptId()));
        // 患者快照现查（患者基本信息 / 入院记录属本域，量级单条）
        ReferralPatientSnapshotVO snap = bizReferralMapper.selectPatientSnapshot(r.getPatientId(), r.getAdmissionId());
        if (snap != null) {
            vo.setPatientNo(snap.getPatientNo());
            vo.setPatientName(snap.getPatientName());
            vo.setAdmissionNo(snap.getAdmissionNo());
        }
        return vo;
    }
}
