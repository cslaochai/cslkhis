package com.his.inpatient.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.base.PageResult;
import com.his.common.constant.DoctorRoleConst;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.*;
import com.his.common.exception.BusinessException;
import com.his.common.util.NumUtil;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.inpatient.dto.CriticalNoticeDTO;
import com.his.inpatient.entity.BizCriticalNotice;
import com.his.inpatient.mapper.BizCriticalNoticeMapper;
import com.his.inpatient.service.CriticalNoticeService;
import com.his.inpatient.vo.CriticalNoticeReviewPayloadVO;
import com.his.inpatient.vo.CriticalNoticeVO;
import com.his.spi.dto.SignCommandDTO;
import com.his.spi.service.DeptScopeService;
import com.his.spi.service.EmrSignatureFacadeService;
import com.his.spi.service.RedisSequenceService;
import com.his.common.utils.UserUtils;
import com.his.spi.service.SysMessageService;
import com.his.spi.service.SystemFacadeService;
import com.his.spi.vo.EmployeeBriefVO;
import com.his.spi.vo.SignatureVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 病危重通知服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CriticalNoticeServiceImpl extends ServiceImpl<BizCriticalNoticeMapper, BizCriticalNotice> implements CriticalNoticeService {
    private static final int DIAG_MAX = 500;
    private static final int TEXT_MAX = 1000;
    private static final int REASON_MAX = 500;
    private static final int NAME_MAX = 50;
    private static final int PHONE_MAX = 20;
    /**
     * 手写签名 dataURL 上限 512KB（canvas PNG 正常几十 KB，兜住恶意大串）
     */
    private static final int SIGNATURE_MAX = 512 * 1024;
    /**
     * 可做上级审签的医师职称：主治（主管）医师 201 / 副主任医师 301 / 主任医师 401。
     * 药师/护师系列（302~304、402~404）不参与医疗告知审签。
     */
    private static final Set<String> SENIOR_PHYSICIAN_TITLES = Set.of("201", "301", "401");
    /**
     * 上级审签的入口权限码（sys_menu 2621）：收件人既要够职称、也得真有这个码，
     * 否则收件箱里的「处理」按钮一开就是 403。与 Controller @PreAuthorize 同码。
     */
    private static final String PERM_NOTICE_EDIT = "ipd:criticalNotice:edit";

    /**
     * 系统管理员角色编码（sys_role.role_code）：上级审签待办按权限码圈人时排除超管。
     * 现在的过滤条件已经要求「本科室 + 主治及以上」，超管本来不会命中；
     * 这里再按角色排除一次，是防它日后被挂到某个临床科室上又开始收审签待办。
     */
    private static final String SYSTEM_ADMIN_ROLE_CODE = "10012";
    private final RedisSequenceService redisSequenceService;

    private final DeptScopeService deptScopeService;

    private final BizCriticalNoticeMapper bizCriticalNoticeMapper;

    private final EmrSignatureFacadeService emrSignatureService;

    private final SystemFacadeService systemFacadeService;

    private final SysMessageService sysMessageService;

    @Override
    public PageResult<CriticalNoticeVO.Row> listPage(CriticalNoticeDTO.PageQuery query) {
        Page<CriticalNoticeVO.Row> page = new Page<>(query.getPageNum(), query.getPageSize());
        List<Long> deptIds = scopedDeptIds(query.getDeptId());
        List<CriticalNoticeVO.Row> records = bizCriticalNoticeMapper.selectNoticePage(page,
                TextUtil.trimToNull(query.getKeyword()), query.getNoticeType(), query.getNoticeStatus(),
                TimeUtil.dayStart(query.getStartDate()), TimeUtil.dayEnd(query.getEndDate()),
                query.getAdmissionId(), query.getDeptId(), deptIds);
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    @Override
    public CriticalNoticeVO.Detail getDetailById(Long id) {
        CriticalNoticeVO.Detail detail = bizCriticalNoticeMapper.selectNoticeDetail(id);
        if (detail == null) {
            throw new BusinessException("病危重通知单不存在或已删除");
        }
        return detail;
    }

    @Override
    public CriticalNoticeVO.Base base(Long admissionId) {
        CriticalNoticeVO.Base base = bizCriticalNoticeMapper.selectAdmissionBase(admissionId);
        if (base == null) {
            throw new BusinessException("住院记录不存在");
        }
        return base;
    }

    @Override
    public List<CriticalNoticeVO.Inpatient> inpatients(String keyword, Integer limit) {
        int n = limit == null || limit <= 0 ? 200 : Math.min(limit, 200);
        return bizCriticalNoticeMapper.selectInpatientCandidates(TextUtil.trimToNull(keyword), scopedDeptIds(null), n);
    }

    @Override
    public CriticalNoticeVO.Stats stats() {
        CriticalNoticeVO.Stats stats = bizCriticalNoticeMapper.selectStats(scopedDeptIds(null));
        return stats == null ? new CriticalNoticeVO.Stats() : stats;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long upsert(CriticalNoticeDTO.Upsert dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        assertDoctorRole(operatorUser, "填写病危重通知");
        CriticalNoticeVO.Base snapshot = bizCriticalNoticeMapper.selectAdmissionBase(dto.getAdmissionId());
        if (snapshot == null) {
            throw new BusinessException("住院记录不存在");
        }
        if (!Objects.equals(snapshot.getAdmitStatus(), AdmitStatusEnum.IN_HOSPITAL.getCode())) {
            throw new BusinessException("患者已不在院，不能填写病危重通知（告知必须发生在住院期间）");
        }
        // 写路径与签发/作废同一口径收口：不校验就能给别科患者开单，等于绕过了岗位数据范围
        assertDeptAccessible(snapshot.getDeptId());
        LocalDateTime now = TimeUtil.nowSeconds();
        LocalDateTime notifyTime = TimeUtil.toSeconds(dto.getNotifyTime());
        // 保留（类别③）：告知时间要落在「入院之后、此刻之前」，是时间轴业务规则，不是入参是否为空
        if (notifyTime.isAfter(now)) {
            throw new BusinessException("告知时间不能晚于当前时间");
        }
        if (snapshot.getAdmitTime() != null && notifyTime.isBefore(TimeUtil.toSeconds(snapshot.getAdmitTime()))) {
            throw new BusinessException("告知时间不能早于入院时间");
        }

        // 神志码值白名单已由 DTO @AllowedValues 收口（web 入口 400）
        BizCriticalNotice notice;
        boolean isNew = dto.getId() == null;
        if (isNew) {
            notice = new BizCriticalNotice();
            notice.setNoticeNo(redisSequenceService.generateCriticalNoticeNo());
            notice.setAdmissionId(dto.getAdmissionId());
            notice.setNoticeStatus(NoticeStatusEnum.DRAFT.getCode());
            notice.setSignStatus(ObjectSignStatusEnum.UNSIGNED.getCode());
            notice.setSeniorSignStatus(ObjectSignStatusEnum.UNSIGNED.getCode());
            notice.setPrintCount(0);
        } else {
            notice = requireNotice(dto.getId());
            if (!Objects.equals(notice.getAdmissionId(), dto.getAdmissionId())) {
                throw new BusinessException("通知单不允许改挂到另一次住院");
            }
            if (!Objects.equals(NoticeStatusEnum.DRAFT.getCode(), notice.getNoticeStatus())) {
                throw new BusinessException(NoticeStatusEnum.getLabel(notice.getNoticeStatus(), "—")
                        + "的通知单不能修改；已签发要改先在「签名验签」作废签名并走作废重开");
            }
            requireUnsigned(notice);
            // 草稿只允许填写医师本人修改：告知责任落到具体医师，不能让旁人改完让本人签
            Long me = operatorUser.getEmployeeId();
            if (notice.getDoctorId() != null && !Objects.equals(notice.getDoctorId(), me)) {
                throw new BusinessException("该通知单由「" + notice.getDoctorName() + "」填写，只能由填写医师本人修改");
            }
        }

        // 一般项目一律取服务端快照，不采信前端
        notice.setPatientId(snapshot.getPatientId());
        notice.setPatientName(snapshot.getPatientName());
        notice.setPatientNo(TextUtil.cutToNull(snapshot.getPatientNo(), 32));
        notice.setGender(snapshot.getGender());
        notice.setAge(snapshot.getAge());
        notice.setDeptId(snapshot.getDeptId());
        notice.setDeptName(TextUtil.cutToNull(snapshot.getDeptName(), 100));
        notice.setWardName(TextUtil.cutToNull(snapshot.getWardName(), 64));
        notice.setBedNo(TextUtil.cutToNull(snapshot.getBedNo(), 16));
        notice.setAdmissionNo(TextUtil.cutToNull(snapshot.getAdmissionNo(), 32));

        notice.setNoticeType(dto.getNoticeType());
        notice.setConsciousnessStatus(dto.getConsciousnessStatus());
        notice.setClinicalDiagnosis(TextUtil.cut(TextUtil.trimToNull(dto.getClinicalDiagnosis()), DIAG_MAX));
        notice.setConditionDesc(TextUtil.cut(TextUtil.trimToNull(dto.getConditionDesc()), TEXT_MAX));
        notice.setWarningMatters(TextUtil.cut(TextUtil.trimToNull(dto.getWarningMatters()), TEXT_MAX));
        notice.setDoctorMeasures(TextUtil.cutToNull(dto.getDoctorMeasures(), TEXT_MAX));
        notice.setNotifyTime(notifyTime);
        if (isNew || notice.getDoctorId() == null) {
            Long me = operatorUser.getEmployeeId();
            notice.setDoctorId(me != null ? me : dto.getDoctorId());
            // 保留（类别②）：校验对象是服务端快照/登录上下文带出的医师名，不是入参字段，注解覆盖不到
            notice.setDoctorName(TextUtil.cut(TextUtil.requireTrimmed(
                    TextUtil.hasText(notice.getDoctorName()) ? notice.getDoctorName()
                            : operatorUser.getRealName(), "告知医师不能为空"), NAME_MAX));
        }
        applyWitness(notice, dto.getWitnessDoctorId(), dto.getWitnessDoctorName());
        notice.setRemark(TextUtil.cutToNull(dto.getRemark(), REASON_MAX));
        saveNotice(notice, isNew);
        return notice.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void issue(CriticalNoticeDTO.Issue dto, String pin) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        assertDoctorRole(operatorUser, "签发病危重通知");
        BizCriticalNotice notice = requireNotice(dto.getId());
        if (!Objects.equals(NoticeStatusEnum.DRAFT.getCode(), notice.getNoticeStatus())) {
            throw new BusinessException("只有「" + NoticeStatusEnum.getLabel(NoticeStatusEnum.DRAFT.getCode(), "—")
                    + "」的通知单能签发，当前为「" + NoticeStatusEnum.getLabel(notice.getNoticeStatus(), "—") + "」");
        }
        requireUnsigned(notice);
        assertDeptAccessible(notice.getDeptId());
        CriticalNoticeVO.Base snapshot = bizCriticalNoticeMapper.selectAdmissionBase(notice.getAdmissionId());
        if (snapshot == null || !Objects.equals(snapshot.getAdmitStatus(), AdmitStatusEnum.IN_HOSPITAL.getCode())) {
            throw new BusinessException("患者已不在院，不能签发病危重通知（告知必须发生在住院期间）");
        }

        // 落款人 = 当前登录职工：法定签名的责任主体不许前端冒充
        Long me = operatorUser.getEmployeeId();
        String myName = operatorUser.getRealName();
        if (me == null || !TextUtil.hasText(myName)) {
            throw new BusinessException("当前登录账号未绑定员工档案，无法以医师身份签发");
        }
        if (notice.getDoctorId() != null && !Objects.equals(notice.getDoctorId(), me)) {
            throw new BusinessException("该通知单由「" + notice.getDoctorName() + "」填写，"
                    + "电子签名的落款人必须是本人，请用填写医师的账号签发");
        }
        notice.setDoctorId(me);
        notice.setDoctorName(TextUtil.cut(myName, NAME_MAX));

        SignCommandDTO cmd = new SignCommandDTO();
        cmd.setBizType(SignBizTypeEnum.CRITICAL_NOTICE.getCode());
        cmd.setBizId(notice.getId());
        cmd.setSignScene(SignSceneEnum.NOTICE_ISSUE.getCode());
        cmd.setSignerId(me);
        cmd.setSignerName(notice.getDoctorName());
        cmd.setSignerDeptId(operatorUser.getDeptId());
        cmd.setSignerDeptName(operatorUser.getDeptName());
        cmd.setSignerTitle(TextUtil.cutToNull(bizCriticalNoticeMapper.selectEmployeeTitle(me), 50));
        cmd.setClientIp(dto.getClientIp());
        cmd.setRemark("病危重通知签发（" + NoticeTypeEnum.getLabel(notice.getNoticeType()) + "）");
        // PIN 走签名域校验：明文只在这一层流过，不落库、不进日志
        cmd.setPin(pin);
        try {
            SignatureVO sig = emrSignatureService.sign(cmd);
            // 锚点三件套必须在这里一起写：provider 的 applySignAnchor 已把 sign_status 置 1，
            // 但本方法随后用**签发前读出的实体**整行 updateById，漏写就把它冲回 0（签名失效、单据像没锁）。
            notice.setSignStatus(ObjectSignStatusEnum.SIGNED.getCode());
            notice.setSignId(sig.getId());
            notice.setSignedTime(sig.getSignedTime());
        } catch (BusinessException e) {
            throw new BusinessException("通知单签发失败（" + notice.getNoticeNo() + "）：" + e.getMessage());
        }
        notice.setNoticeStatus(NoticeStatusEnum.ISSUED.getCode());
        notice.setIssueTime(TimeUtil.nowSeconds());
        // 重新签发后原上级审签自动失效，须由上级医师重新复签
        notice.setSeniorDoctorId(null);
        notice.setSeniorDoctorName(null);
        notice.setSeniorReviewTime(null);
        notice.setSeniorSignStatus(ObjectSignStatusEnum.UNSIGNED.getCode());
        notice.setSeniorSignId(null);
        notice.setSeniorSignedTime(null);
        saveNotice(notice, false);
        notifySeniorReview(notice);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void seniorReview(CriticalNoticeDTO.SeniorReview dto, String pin) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        assertDoctorRole(operatorUser, "病危重通知上级审签");
        BizCriticalNotice notice = requireNotice(dto.getId());
        if (!Objects.equals(NoticeStatusEnum.ISSUED.getCode(), notice.getNoticeStatus())) {
            throw new BusinessException("只有「已签发」等待家属签收的通知单能提交上级审签，当前为「"
                    + NoticeStatusEnum.getLabel(notice.getNoticeStatus(), "—") + "」");
        }
        if (!Objects.equals(ObjectSignStatusEnum.SIGNED.getCode(), notice.getSignStatus())) {
            throw new BusinessException("须先由告知医师完成签发电子签名（当前签名未生效或已作废），才能提交上级审签");
        }
        if (Objects.equals(ObjectSignStatusEnum.SIGNED.getCode(), notice.getSeniorSignStatus())) {
            throw new BusinessException("该通知单已完成上级审签（" + notice.getSeniorDoctorName() + "），不能重复签名");
        }
        Long me = operatorUser.getEmployeeId();
        String myName = operatorUser.getRealName();
        if (me == null || !TextUtil.hasText(myName)) {
            throw new BusinessException("当前登录账号未绑定员工档案，无法以上级医师身份审签");
        }
        if (Objects.equals(notice.getDoctorId(), me)) {
            throw new BusinessException("上级审签医师不能是告知医师本人（须由主治及以上职称的上级医师复签）");
        }
        assertDeptAccessible(notice.getDeptId());
        String title = bizCriticalNoticeMapper.selectEmployeeTitle(me);
        if (title == null || !SENIOR_PHYSICIAN_TITLES.contains(title.trim())) {
            throw new BusinessException("上级审签须由主治医师及以上职称的医师完成，当前登录医师职称不符合");
        }

        SignCommandDTO cmd = new SignCommandDTO();
        cmd.setBizType(SignBizTypeEnum.CRITICAL_NOTICE.getCode());
        cmd.setBizId(notice.getId());
        cmd.setSignScene(SignSceneEnum.NOTICE_SENIOR_REVIEW.getCode());
        cmd.setSignerId(me);
        cmd.setSignerName(TextUtil.cut(myName, NAME_MAX));
        cmd.setSignerDeptId(operatorUser.getDeptId());
        cmd.setSignerDeptName(operatorUser.getDeptName());
        cmd.setSignerTitle(TextUtil.cutToNull(title, 50));
        cmd.setClientIp(dto.getClientIp());
        cmd.setRemark("病危重通知上级审签（" + notice.getNoticeNo() + "）");
        // PIN 走签名域校验：明文只在这一层流过，不落库、不进日志
        cmd.setPin(pin);
        SignatureVO sig;
        try {
            sig = emrSignatureService.sign(cmd);
        } catch (BusinessException e) {
            throw new BusinessException("上级审签失败（" + notice.getNoticeNo() + "）：" + e.getMessage());
        }
        notice.setSeniorDoctorId(me);
        notice.setSeniorDoctorName(TextUtil.cut(myName, NAME_MAX));
        notice.setSeniorReviewTime(TimeUtil.nowSeconds());
        notice.setSeniorSignStatus(ObjectSignStatusEnum.SIGNED.getCode());
        notice.setSeniorSignId(sig.getId());
        notice.setSeniorSignedTime(sig.getSignedTime());
        saveNotice(notice, false);
        // 复签完成 → 同科室所有候选人手里那条「待上级审签」一起收掉（一人签，其余人不必再签）
        closeReviewTodo(notice.getId(), MessageHandleStatusEnum.PROCESSED.getCode());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void acknowledge(CriticalNoticeDTO.Acknowledge dto) {
        BizCriticalNotice notice = requireNotice(dto.getId());
        if (!Objects.equals(NoticeStatusEnum.ISSUED.getCode(), notice.getNoticeStatus())) {
            throw new BusinessException("只有「已签发」等待签收的通知单能签收，当前为「"
                    + NoticeStatusEnum.getLabel(notice.getNoticeStatus(), "—") + "」");
        }
        if (!Objects.equals(ObjectSignStatusEnum.SIGNED.getCode(), notice.getSignStatus())) {
            throw new BusinessException("告知医师签发电子签名未生效或已作废，不能由家属签收（请先重新签发）");
        }
        if (!Objects.equals(ObjectSignStatusEnum.SIGNED.getCode(), notice.getSeniorSignStatus())) {
            throw new BusinessException("通知单尚未完成上级医师审签（须由主治及以上上级医师复签），暂不能记录家属签收");
        }
        assertDeptAccessible(notice.getDeptId());
        // 关系码值白名单已由 DTO @AllowedValues 收口（web 入口 400；null 也由 DTO @NotNull 挡住）
        String signature = TextUtil.trimToNull(dto.getSignerSignature());
        if (!signature.startsWith("data:image/png;base64,")) {
            throw new BusinessException("手写签名必须是画板生成的 PNG 图片");
        }
        if (signature.length() > SIGNATURE_MAX) {
            throw new BusinessException("手写签名图片过大，请清空画板后重新签名");
        }
        notice.setSignerName(TextUtil.cut(TextUtil.trimToNull(dto.getSignerName()), NAME_MAX));
        notice.setSignerRelation(dto.getSignerRelation());
        notice.setSignerIdCard(TextUtil.cutToNull(TextUtil.trimToNull(dto.getSignerIdCard()), 20));
        notice.setSignerPhone(TextUtil.cutToNull(TextUtil.trimToNull(dto.getSignerPhone()), PHONE_MAX));
        notice.setSignerSignature(signature);
        notice.setAcknowledgeTime(TimeUtil.nowSeconds());
        notice.setNoticeStatus(NoticeStatusEnum.ACKED.getCode());
        saveNotice(notice, false);
        // 家属都签收了，「待上级审签」不可能还成立（审签是签收的前置门禁，这里兜历史遗留待办）
        closeReviewTodo(notice.getId(), MessageHandleStatusEnum.CLOSED.getCode());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void voidNotice(CriticalNoticeDTO.VoidNotice dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizCriticalNotice notice = requireNotice(dto.getId());
        if (Objects.equals(NoticeStatusEnum.ACKED.getCode(), notice.getNoticeStatus())) {
            throw new BusinessException("已签收的通知单承载患方签字的告知事实，不允许作废；"
                    + "登记错误请在备注纠偏并按规范重开新单");
        }
        if (Objects.equals(NoticeStatusEnum.VOIDED.getCode(), notice.getNoticeStatus())) {
            throw new BusinessException("该通知单已作废");
        }
        if (Objects.equals(ObjectSignStatusEnum.SIGNED.getCode(), notice.getSignStatus())) {
            throw new BusinessException("该通知单已电子签名锁定，请先在「签名验签」作废签名，再作废单据（作废留痕）");
        }
        assertDeptAccessible(notice.getDeptId());
        notice.setNoticeStatus(NoticeStatusEnum.VOIDED.getCode());
        notice.setVoidReason(TextUtil.cut(TextUtil.trimToNull(dto.getVoidReason()), REASON_MAX));
        notice.setVoidBy(operatorUser.getRealName());
        notice.setVoidTime(TimeUtil.nowSeconds());
        saveNotice(notice, false);
        // 单据作废 → 催别人去审签的待办立刻失去对象，必须一起关掉，否则收件箱里永远挂着一张已作废的单
        closeReviewTodo(notice.getId(), MessageHandleStatusEnum.CLOSED.getCode());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void print(CriticalNoticeDTO.Print dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizCriticalNotice notice = requireNotice(dto.getId());
        if (!Objects.equals(NoticeStatusEnum.ACKED.getCode(), notice.getNoticeStatus())) {
            throw new BusinessException("只有「已签收」的通知单打印回执（未签收的告知尚未闭环）");
        }
        notice.setPrinterName(operatorUser.getRealName());
        notice.setPrintCount(NumUtil.orDefault(notice.getPrintCount(), 0) + 1);
        notice.setLastPrintTime(TimeUtil.nowSeconds());
        saveNotice(notice, false);
    }

    /**
     * 签发完成 → 给同科室能真签的人投「上级审签」待办。
     *
     * <p>收件人三个条件同时成立：① 持 {@code ipd:criticalNotice:edit}（否则点开就是 403）
     * ② 职称 201/301/401（与 seniorReview 的职称门禁同一口径）③ 主科室 = 通知单开单科室
     * （数据范围门禁也是按科室判的）。告知医师本人排除——本人不能自审。
     *
     * <p>通知型 vs 待办型：这里是**待办型**（handleStatus=0），闭环动作是「复签」而不是「已读」；
     * 复签 / 家属签收 / 作废三处都会 closeTodoByBiz 收掉，收件箱不会留假待办。
     * 病危 urgent、病重 warning：病危是「随时可能死亡」的告知，不能排在普通待办后面。
     *
     * <p>发送失败只记日志：通知单与签名都已落库，一条站内信不该把临床告知回滚。
     */
    private void notifySeniorReview(BizCriticalNotice notice) {
        try {
            List<EmployeeBriefVO> receivers = systemFacadeService.listEmployeesByPermissionExcludingRole(
                    PERM_NOTICE_EDIT, SYSTEM_ADMIN_ROLE_CODE).stream()
                    .filter(e -> e.getId() != null)
                    .filter(e -> !Objects.equals(e.getId(), notice.getDoctorId()))
                    .filter(e -> Objects.equals(e.getDeptId(), notice.getDeptId()))
                    .filter(e -> TextUtil.hasText(e.getTitle())
                            && SENIOR_PHYSICIAN_TITLES.contains(e.getTitle().trim()))
                    // seed 数据里有同 id 多行，去重避免同一个人收两条
                    .collect(java.util.stream.Collectors.toMap(EmployeeBriefVO::getId, e -> e, (a, b) -> a,
                            java.util.LinkedHashMap::new))
                    .values().stream().toList();
            if (receivers.isEmpty()) {
                log.warn("[病危通知] 本科室无可审签的上级医师，待办跳过 noticeNo={} deptId={} doctorId={}",
                        notice.getNoticeNo(), notice.getDeptId(), notice.getDoctorId());
                return;
            }
            String typeText = NoticeTypeEnum.getLabel(notice.getNoticeType(), "病危/病重");
            String patientName = TextUtil.hasText(notice.getPatientName()) ? notice.getPatientName() : "患者";
            CriticalNoticeReviewPayloadVO payload = new CriticalNoticeReviewPayloadVO();
            payload.setPatientId(notice.getPatientId() == null ? null : String.valueOf(notice.getPatientId()));
            payload.setPatientName(patientName);
            payload.setAdmissionNo(notice.getAdmissionNo());
            payload.setNoticeNo(notice.getNoticeNo());
            payload.setNoticeTypeText(typeText);
            payload.setDeptName(notice.getDeptName());
            payload.setWardName(notice.getWardName());
            payload.setBedNo(notice.getBedNo());
            payload.setDoctorName(notice.getDoctorName());
            String payloadJson = cn.hutool.json.JSONUtil.toJsonStr(payload);

            String title = typeText + "通知待上级审签：" + patientName + "（" + notice.getNoticeNo() + "）";
            String content = String.format(
                    "%s %s 医师为患者 %s（住院号 %s，%s %s床）开具%s通知并已电子签发。"
                            + "按规范须由主治及以上职称的上级医师复签后，才能交家属签收。\n目前诊断：%s",
                    TextUtil.hasText(notice.getDeptName()) ? notice.getDeptName() : "",
                    notice.getDoctorName(), patientName,
                    notice.getAdmissionNo() == null ? "—" : notice.getAdmissionNo(),
                    notice.getWardName() == null ? "" : notice.getWardName(),
                    notice.getBedNo() == null ? "" : notice.getBedNo(),
                    typeText,
                    TextUtil.hasText(notice.getClinicalDiagnosis()) ? notice.getClinicalDiagnosis() : "—");
            String severity = Objects.equals(NoticeTypeEnum.CRITICAL.getCode(), notice.getNoticeType())
                    ? "urgent" : "warning";
            int sent = 0;
            for (EmployeeBriefVO receiver : receivers) {
                if (sysMessageService.sendSystemMessage(receiver.getId(),
                        TextUtil.hasText(receiver.getEmpName()) ? receiver.getEmpName() : "站内用户",
                        title, content, BizTypeEnum.NOTICE_REVIEW.getType(), notice.getId(),
                        severity, payloadJson, 0)) {
                    sent++;
                }
            }
            log.info("[病危通知] 上级审签待办已投递 noticeNo={} 科室={} 收件人={} 成功={}",
                    notice.getNoticeNo(), notice.getDeptId(), receivers.size(), sent);
        } catch (Exception ex) {
            // 通知单已签发落库，站内信失败不回滚临床事实
            log.warn("[病危通知] 上级审签待办发送失败 noticeNo={}", notice.getNoticeNo(), ex);
        }
    }

    /**
     * 上级审签待办的闭环：1-已处理（复签完成）/ 2-已关闭（作废、已签收）。
     * 联动失败只记日志，不回滚业务状态。
     */
    private void closeReviewTodo(Long noticeId, Integer targetStatus) {
        try {
            sysMessageService.closeTodoByBiz(BizTypeEnum.NOTICE_REVIEW.getType(), noticeId, targetStatus);
        } catch (Exception ex) {
            log.warn("[病危通知] 上级审签待办闭环失败 noticeId={} targetStatus={}", noticeId, targetStatus, ex);
        }
    }

    private void applyWitness(BizCriticalNotice notice, Long witnessId, String witnessNameArg) {        String name = TextUtil.trimToNull(witnessNameArg);
        if (witnessId == null && name == null) {
            notice.setWitnessDoctorId(null);
            notice.setWitnessDoctorName(null);
            return;
        }
        if (Objects.equals(witnessId, notice.getDoctorId())
                || (name != null && name.equals(notice.getDoctorName()))) {
            throw new BusinessException("见证医师不能与告知医师是同一人（见证的意义在于第二双眼）");
        }
        notice.setWitnessDoctorId(witnessId);
        notice.setWitnessDoctorName(TextUtil.cutToNull(name, NAME_MAX));
    }

    private BizCriticalNotice requireNotice(Long id) {
        BizCriticalNotice notice = id == null ? null : bizCriticalNoticeMapper.selectById(id);
        if (notice == null) {
            throw new BusinessException("病危重通知单不存在或已删除");
        }
        return notice;
    }

    /**
     * 签名即锁定：有效签名挂着就不许改内容（同申请单口径）
     */
    private void requireUnsigned(BizCriticalNotice notice) {
        if (Objects.equals(ObjectSignStatusEnum.SIGNED.getCode(), notice.getSignStatus())) {
            throw new BusinessException("通知单 " + notice.getNoticeNo() + " 已电子签名（签名即锁定），不允许直接修改；"
                    + "请先在「签名验签」作废该签名（作废会留痕并解除锁定）");
        }
    }

    private void assertDeptAccessible(Long deptId) {
        if (!deptScopeService.canAccessDept(deptId)) {
            throw new BusinessException("该通知单所属科室不在当前岗位的数据范围内");
        }
    }

    /**
     * 医疗告知文书的开立/签发/上级审签属医师岗职责，护士岗不得代写代签（签收、打印、作废不在此列）
     */
    private void assertDoctorRole(CurrentUser user, String action) {
        String role = user.getCurrentRole();
        boolean doctor = TextUtil.hasText(role)
                ? DoctorRoleConst.SIGN_ROLES.contains(role)
                : user.getRoles() != null && user.getRoles().stream().anyMatch(DoctorRoleConst.SIGN_ROLES::contains);
        if (!doctor) {
            throw new BusinessException(action + "须由医师岗（医生/急诊医生/科主任）完成，当前岗位无权操作");
        }
    }

    /**
     * 返回 null=不受限；非空=收口科室集合（显式 deptId 由 DeptScopeProvider 校验越权）
     */
    private List<Long> scopedDeptIds(Long requestedDeptId) {
        Long resolved = deptScopeService.resolveDeptId(requestedDeptId);
        if (resolved != null) {
            return null;
        }
        Set<Long> allowed = deptScopeService.allowedDeptIds();
        return allowed == null ? null : List.copyOf(allowed);
    }

    private void saveNotice(BizCriticalNotice notice, boolean isNew) {
        if (isNew) {
            bizCriticalNoticeMapper.insert(notice);
        } else {
            bizCriticalNoticeMapper.updateById(notice);
        }
    }

}
