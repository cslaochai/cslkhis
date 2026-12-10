package com.his.outpatient.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.his.common.base.PageResult;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.ClinicNoticeTypeEnum;
import com.his.common.enums.ClinicSourceChangeTypeEnum;
import com.his.common.enums.EnableStatusEnum;
import com.his.common.enums.FrontDeskItemTypeEnum;
import com.his.common.enums.FrontDeskLoanStatusEnum;
import com.his.common.enums.FrontDeskLocationTypeEnum;
import com.his.common.enums.FrontDeskServiceStatusEnum;
import com.his.common.enums.FrontDeskServiceTypeEnum;
import com.his.common.enums.PublishStatusEnum;
import com.his.common.enums.ScheduleStatusEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.SensitiveMaskUtil;
import com.his.common.util.TextUtil;
import com.his.common.utils.UserUtils;
import com.his.outpatient.dto.FrontDeskLoanPageQueryDTO;
import com.his.outpatient.dto.FrontDeskLoanReturnDTO;
import com.his.outpatient.dto.FrontDeskLoanUpsertDTO;
import com.his.outpatient.dto.FrontDeskLocationPageQueryDTO;
import com.his.outpatient.dto.FrontDeskLocationUpsertDTO;
import com.his.outpatient.dto.FrontDeskServiceCloseDTO;
import com.his.outpatient.dto.FrontDeskServicePageQueryDTO;
import com.his.outpatient.dto.FrontDeskServiceUpsertDTO;
import com.his.outpatient.entity.BizClinicSource;
import com.his.outpatient.entity.BizClinicSourceLog;
import com.his.outpatient.entity.FrontDeskLoan;
import com.his.outpatient.entity.FrontDeskLocation;
import com.his.outpatient.entity.FrontDeskServiceRecord;
import com.his.outpatient.mapper.BizClinicSourceLogMapper;
import com.his.outpatient.mapper.BizClinicSourceMapper;
import com.his.outpatient.mapper.FrontDeskLoanMapper;
import com.his.outpatient.mapper.FrontDeskLocationMapper;
import com.his.outpatient.mapper.FrontDeskServiceRecordMapper;
import com.his.outpatient.service.FrontDeskService;
import com.his.outpatient.vo.ClinicStopNoticeVO;
import com.his.outpatient.vo.FrontDeskLoanVO;
import com.his.outpatient.vo.FrontDeskLocationVO;
import com.his.outpatient.vo.FrontDeskOverviewVO;
import com.his.outpatient.vo.FrontDeskServiceRecordVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 导诊服务台实现。
 *
 * <p>两个事实表：{@code biz_frontdesk_loan} 物品借还、{@code biz_frontdesk_service_record} 服务登记；
 * 本类只做这两张表的读写，不触达挂号/收费/医保。</p>
 */
@Service
@RequiredArgsConstructor
public class FrontDeskServiceImpl implements FrontDeskService {

    private static final int REMARK_MAX = 500;
    private static final int ITEM_NAME_MAX = 100;

    private final FrontDeskLoanMapper loanMapper;
    private final FrontDeskServiceRecordMapper recordMapper;
    private final FrontDeskLocationMapper locationMapper;
    private final BizClinicSourceMapper clinicSourceMapper;
    private final BizClinicSourceLogMapper clinicSourceLogMapper;

    @Override
    public FrontDeskOverviewVO overview() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime dayStart = LocalDate.now().atStartOfDay();
        LocalDateTime dayEnd = dayStart.plusDays(1);

        FrontDeskOverviewVO vo = new FrontDeskOverviewVO();
        vo.setOutCount(loanMapper.selectCount(new LambdaQueryWrapper<FrontDeskLoan>()
                .eq(FrontDeskLoan::getStatus, FrontDeskLoanStatusEnum.OUT.getCode())));
        vo.setOverdueCount(loanMapper.selectCount(new LambdaQueryWrapper<FrontDeskLoan>()
                .eq(FrontDeskLoan::getStatus, FrontDeskLoanStatusEnum.OUT.getCode())
                .isNotNull(FrontDeskLoan::getDueTime)
                .lt(FrontDeskLoan::getDueTime, now)));
        vo.setTodayBorrowCount(loanMapper.selectCount(new LambdaQueryWrapper<FrontDeskLoan>()
                .ge(FrontDeskLoan::getBorrowTime, dayStart)
                .lt(FrontDeskLoan::getBorrowTime, dayEnd)));
        vo.setPendingServiceCount(recordMapper.selectCount(new LambdaQueryWrapper<FrontDeskServiceRecord>()
                .eq(FrontDeskServiceRecord::getStatus, FrontDeskServiceStatusEnum.PENDING.getCode())));
        vo.setPendingLostCount(recordMapper.selectCount(new LambdaQueryWrapper<FrontDeskServiceRecord>()
                .eq(FrontDeskServiceRecord::getStatus, FrontDeskServiceStatusEnum.PENDING.getCode())
                .eq(FrontDeskServiceRecord::getServiceType, FrontDeskServiceTypeEnum.LOST.getCode())));
        return vo;
    }

    @Override
    public PageResult<FrontDeskLoanVO> pageLoan(FrontDeskLoanPageQueryDTO dto) {
        LambdaQueryWrapper<FrontDeskLoan> wrapper = new LambdaQueryWrapper<FrontDeskLoan>()
                .eq(dto.getItemType() != null, FrontDeskLoan::getItemType, dto.getItemType())
                .eq(dto.getStatus() != null, FrontDeskLoan::getStatus, dto.getStatus());
        if (Boolean.TRUE.equals(dto.getOutstandingOnly())) {
            wrapper.eq(FrontDeskLoan::getStatus, FrontDeskLoanStatusEnum.OUT.getCode());
        }
        if (TextUtil.hasText(dto.getKeyword())) {
            String kw = dto.getKeyword().trim();
            wrapper.and(w -> w.like(FrontDeskLoan::getBorrowerName, kw)
                    .or().like(FrontDeskLoan::getBorrowerPhone, kw)
                    .or().like(FrontDeskLoan::getItemName, kw));
        }
        wrapper.orderByDesc(FrontDeskLoan::getBorrowTime).orderByDesc(FrontDeskLoan::getId);
        Page<FrontDeskLoan> page = loanMapper.selectPage(new Page<>(dto.getPageNum(), dto.getPageSize()), wrapper);

        LocalDateTime now = LocalDateTime.now();
        List<FrontDeskLoanVO> vos = new ArrayList<>(page.getRecords().size());
        for (FrontDeskLoan row : page.getRecords()) {
            FrontDeskLoanVO vo = new FrontDeskLoanVO();
            vo.setId(row.getId());
            vo.setItemType(row.getItemType());
            vo.setItemTypeText(FrontDeskItemTypeEnum.getLabel(row.getItemType()));
            vo.setItemName(row.getItemName());
            vo.setBorrowerName(row.getBorrowerName());
            vo.setBorrowerPhoneMasked(SensitiveMaskUtil.maskPhone(row.getBorrowerPhone()));
            vo.setBorrowerCertNoMasked(SensitiveMaskUtil.maskIdCard(row.getBorrowerCertNo()));
            vo.setDepositAmount(row.getDepositAmount());
            vo.setBorrowTime(row.getBorrowTime());
            vo.setDueTime(row.getDueTime());
            vo.setReturnTime(row.getReturnTime());
            vo.setDisinfectBy(row.getDisinfectBy());
            vo.setDisinfectTime(row.getDisinfectTime());
            vo.setStatus(row.getStatus());
            vo.setStatusText(FrontDeskLoanStatusEnum.getLabel(row.getStatus()));
            vo.setOverdue(FrontDeskLoanStatusEnum.OUT.getCode() == (row.getStatus() == null ? 0 : row.getStatus())
                    && row.getDueTime() != null && row.getDueTime().isBefore(now));
            vo.setOperatorName(row.getOperatorName());
            vo.setRemark(row.getRemark());
            vos.add(vo);
        }
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), vos);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String borrow(FrontDeskLoanUpsertDTO dto) {
        if (FrontDeskItemTypeEnum.fromCode(dto.getItemType()) == null) {
            throw new BusinessException("物品类别取值不合法");
        }
        String operator = requireOperator();
        FrontDeskLoan row = new FrontDeskLoan();
        row.setItemType(dto.getItemType());
        row.setItemName(truncate(dto.getItemName(), ITEM_NAME_MAX));
        row.setBorrowerName(dto.getBorrowerName().trim());
        row.setBorrowerPhone(TextUtil.hasText(dto.getBorrowerPhone()) ? dto.getBorrowerPhone().trim() : null);
        row.setBorrowerCertNo(TextUtil.hasText(dto.getBorrowerCertNo()) ? dto.getBorrowerCertNo().trim() : null);
        row.setDepositAmount(dto.getDepositAmount());
        row.setBorrowTime(LocalDateTime.now());
        row.setDueTime(dto.getDueTime());
        row.setStatus(FrontDeskLoanStatusEnum.OUT.getCode());
        row.setOperatorName(operator);
        row.setRemark(truncate(dto.getRemark(), REMARK_MAX));
        row.setDelFlag(0);
        loanMapper.insert(row);
        return String.valueOf(row.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void returnLoan(FrontDeskLoanReturnDTO dto) {
        FrontDeskLoan row = loanMapper.selectById(dto.getId());
        if (row == null) {
            throw new BusinessException("借还记录不存在");
        }
        if (FrontDeskLoanStatusEnum.RETURNED.getCode() == (row.getStatus() == null ? 0 : row.getStatus())) {
            throw new BusinessException("该物品已归还，请勿重复操作");
        }
        String operator = requireOperator();
        row.setStatus(FrontDeskLoanStatusEnum.RETURNED.getCode());
        row.setReturnTime(LocalDateTime.now());
        row.setDisinfectBy(TextUtil.hasText(dto.getDisinfectBy()) ? dto.getDisinfectBy().trim() : operator);
        row.setDisinfectTime(LocalDateTime.now());
        if (TextUtil.hasText(dto.getRemark())) {
            row.setRemark(truncate(dto.getRemark(), REMARK_MAX));
        }
        loanMapper.updateById(row);
    }

    @Override
    public PageResult<FrontDeskServiceRecordVO> pageService(FrontDeskServicePageQueryDTO dto) {
        LambdaQueryWrapper<FrontDeskServiceRecord> wrapper = new LambdaQueryWrapper<FrontDeskServiceRecord>()
                .eq(dto.getServiceType() != null, FrontDeskServiceRecord::getServiceType, dto.getServiceType())
                .eq(dto.getStatus() != null, FrontDeskServiceRecord::getStatus, dto.getStatus());
        if (TextUtil.hasText(dto.getKeyword())) {
            String kw = dto.getKeyword().trim();
            wrapper.and(w -> w.like(FrontDeskServiceRecord::getItemDesc, kw)
                    .or().like(FrontDeskServiceRecord::getContactName, kw)
                    .or().like(FrontDeskServiceRecord::getReportNo, kw)
                    .or().like(FrontDeskServiceRecord::getExpressNo, kw));
        }
        wrapper.orderByAsc(FrontDeskServiceRecord::getStatus)
                .orderByDesc(FrontDeskServiceRecord::getOccurTime)
                .orderByDesc(FrontDeskServiceRecord::getId);
        Page<FrontDeskServiceRecord> page = recordMapper.selectPage(
                new Page<>(dto.getPageNum(), dto.getPageSize()), wrapper);

        List<FrontDeskServiceRecordVO> vos = new ArrayList<>(page.getRecords().size());
        for (FrontDeskServiceRecord row : page.getRecords()) {
            FrontDeskServiceRecordVO vo = new FrontDeskServiceRecordVO();
            vo.setId(row.getId());
            vo.setServiceType(row.getServiceType());
            vo.setServiceTypeText(FrontDeskServiceTypeEnum.getLabel(row.getServiceType()));
            vo.setItemDesc(row.getItemDesc());
            vo.setContactName(row.getContactName());
            vo.setContactPhoneMasked(SensitiveMaskUtil.maskPhone(row.getContactPhone()));
            vo.setCertType(row.getCertType());
            vo.setCopies(row.getCopies());
            vo.setReportNo(row.getReportNo());
            vo.setExpressCompany(row.getExpressCompany());
            vo.setExpressNo(row.getExpressNo());
            vo.setOccurTime(row.getOccurTime());
            vo.setReceiverName(row.getReceiverName());
            vo.setCloseTime(row.getCloseTime());
            vo.setCloseBy(row.getCloseBy());
            vo.setCloseRemark(row.getCloseRemark());
            vo.setStatus(row.getStatus());
            vo.setStatusText(FrontDeskServiceStatusEnum.getLabel(row.getStatus()));
            vo.setRemark(row.getRemark());
            vos.add(vo);
        }
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), vos);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String registerService(FrontDeskServiceUpsertDTO dto) {
        if (FrontDeskServiceTypeEnum.fromCode(dto.getServiceType()) == null) {
            throw new BusinessException("服务类型取值不合法");
        }
        FrontDeskServiceRecord row = new FrontDeskServiceRecord();
        row.setServiceType(dto.getServiceType());
        row.setItemDesc(truncate(dto.getItemDesc().trim(), REMARK_MAX));
        row.setContactName(truncate(dto.getContactName(), 50));
        row.setContactPhone(TextUtil.hasText(dto.getContactPhone()) ? dto.getContactPhone().trim() : null);
        row.setCertType(truncate(dto.getCertType(), 50));
        row.setCopies(dto.getCopies());
        row.setReportNo(truncate(dto.getReportNo(), 64));
        row.setExpressCompany(truncate(dto.getExpressCompany(), 50));
        row.setExpressNo(truncate(dto.getExpressNo(), 64));
        row.setOccurTime(dto.getOccurTime() == null ? LocalDateTime.now() : dto.getOccurTime());
        row.setStatus(FrontDeskServiceStatusEnum.PENDING.getCode());
        row.setRemark(truncate(dto.getRemark(), REMARK_MAX));
        row.setDelFlag(0);
        recordMapper.insert(row);
        return String.valueOf(row.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void closeService(FrontDeskServiceCloseDTO dto) {
        FrontDeskServiceRecord row = recordMapper.selectById(dto.getId());
        if (row == null) {
            throw new BusinessException("服务登记不存在");
        }
        if (FrontDeskServiceStatusEnum.DONE.getCode() == (row.getStatus() == null ? 0 : row.getStatus())) {
            throw new BusinessException("该登记已办结，请勿重复操作");
        }
        if (FrontDeskServiceStatusEnum.CANCELED.getCode() == (row.getStatus() == null ? 0 : row.getStatus())) {
            throw new BusinessException("该登记已作废，不能办结");
        }
        String operator = requireOperator();
        row.setStatus(FrontDeskServiceStatusEnum.DONE.getCode());
        row.setReceiverName(truncate(dto.getReceiverName(), 50));
        row.setCloseTime(LocalDateTime.now());
        row.setCloseBy(operator);
        row.setCloseRemark(truncate(dto.getRemark(), REMARK_MAX));
        recordMapper.updateById(row);
    }

    @Override
    public List<ClinicStopNoticeVO> todayStopNotices() {
        List<BizClinicSource> rows = clinicSourceMapper.selectList(
                new LambdaQueryWrapper<BizClinicSource>()
                        .eq(BizClinicSource::getScheduleDate, LocalDate.now())
                        .in(BizClinicSource::getPublishStatus,
                                PublishStatusEnum.PUBLISHED.getCode(), PublishStatusEnum.CHANGED.getCode())
                        .orderByAsc(BizClinicSource::getStartTime));

        // 换诊只认「修改留痕里落了原值/新值」的班次：改号源/改费用没有 from/to，进公告只会误导患者
        List<Long> changedIds = rows.stream()
                .filter(r -> !ScheduleStatusEnum.stopped(r.getStatus()))
                .filter(r -> PublishStatusEnum.CHANGED.getCode().equals(r.getPublishStatus()))
                .map(BizClinicSource::getId)
                .toList();
        Map<Long, BizClinicSourceLog> changeLogs = new HashMap<>();
        if (!changedIds.isEmpty()) {
            clinicSourceLogMapper.selectList(new LambdaQueryWrapper<BizClinicSourceLog>()
                            .eq(BizClinicSourceLog::getActionType, ClinicSourceChangeTypeEnum.UPDATE.getCode())
                            .in(BizClinicSourceLog::getScheduleId, changedIds)
                            .orderByDesc(BizClinicSourceLog::getOccurTime)
                            .orderByDesc(BizClinicSourceLog::getId))
                    .forEach(log -> changeLogs.putIfAbsent(log.getScheduleId(), log));
        }

        List<ClinicStopNoticeVO> vos = new ArrayList<>();
        for (BizClinicSource row : rows) {
            ClinicStopNoticeVO vo = new ClinicStopNoticeVO();
            vo.setDeptName(row.getDeptName());
            vo.setDoctorName(row.getDoctorName());
            vo.setRoomName(row.getRoomName());
            vo.setStartTime(row.getStartTime());
            vo.setEndTime(row.getEndTime());
            vo.setStatusText(ScheduleStatusEnum.getLabel(row.getStatus()));
            vo.setRemark(row.getRemark());

            if (ScheduleStatusEnum.stopped(row.getStatus())) {
                vo.setNoticeType(ClinicNoticeTypeEnum.STOP.getCode());
            } else if (PublishStatusEnum.CHANGED.getCode().equals(row.getPublishStatus())) {
                BizClinicSourceLog log = changeLogs.get(row.getId());
                if (log == null || !hasChangeSnapshot(log)) {
                    continue;
                }
                vo.setNoticeType(ClinicNoticeTypeEnum.REPLACE.getCode());
                vo.setFromDoctorName(log.getFromDoctorName());
                vo.setToDoctorName(log.getToDoctorName());
                vo.setFromRoomName(log.getFromRoomName());
                vo.setToRoomName(log.getToRoomName());
                vo.setFromStartTime(log.getFromStartTime());
                vo.setFromEndTime(log.getFromEndTime());
                vo.setToStartTime(log.getToStartTime());
                vo.setToEndTime(log.getToEndTime());
            } else {
                continue;
            }
            vo.setNoticeTypeText(ClinicNoticeTypeEnum.getLabel(vo.getNoticeType()));
            vos.add(vo);
        }
        vos.sort(Comparator.comparing(v -> v.getStartTime() == null ? "" : v.getStartTime()));
        return vos;
    }

    /**
     * 留痕里是否真有「原值/新值」：历史行（471 之前）只有新值，不能拿来对外公告
     */
    private boolean hasChangeSnapshot(BizClinicSourceLog log) {
        return log.getFromDoctorName() != null || log.getToDoctorName() != null
                || log.getFromRoomName() != null || log.getToRoomName() != null
                || log.getFromStartTime() != null || log.getToStartTime() != null;
    }

    @Override
    public PageResult<FrontDeskLocationVO> pageLocation(FrontDeskLocationPageQueryDTO dto) {
        LambdaQueryWrapper<FrontDeskLocation> wrapper = new LambdaQueryWrapper<FrontDeskLocation>()
                .eq(dto.getLocationType() != null, FrontDeskLocation::getLocationType, dto.getLocationType())
                .eq(dto.getStatus() != null, FrontDeskLocation::getStatus, dto.getStatus());
        if (TextUtil.hasText(dto.getKeyword())) {
            String kw = dto.getKeyword().trim();
            wrapper.and(w -> w.like(FrontDeskLocation::getLocationName, kw)
                    .or().like(FrontDeskLocation::getLocationAlias, kw)
                    .or().like(FrontDeskLocation::getBuilding, kw)
                    .or().like(FrontDeskLocation::getRoomNo, kw)
                    .or().like(FrontDeskLocation::getRouteTip, kw));
        }
        wrapper.orderByAsc(FrontDeskLocation::getSortNo).orderByDesc(FrontDeskLocation::getId);
        Page<FrontDeskLocation> page = locationMapper.selectPage(
                new Page<>(dto.getPageNum(), dto.getPageSize()), wrapper);

        List<FrontDeskLocationVO> vos = new ArrayList<>(page.getRecords().size());
        for (FrontDeskLocation row : page.getRecords()) {
            FrontDeskLocationVO vo = new FrontDeskLocationVO();
            vo.setId(row.getId());
            vo.setLocationName(row.getLocationName());
            vo.setLocationAlias(row.getLocationAlias());
            vo.setLocationType(row.getLocationType());
            vo.setLocationTypeText(FrontDeskLocationTypeEnum.getLabel(row.getLocationType()));
            vo.setBuilding(row.getBuilding());
            vo.setFloor(row.getFloor());
            vo.setRoomNo(row.getRoomNo());
            vo.setRouteTip(row.getRouteTip());
            vo.setAmStart(row.getAmStart());
            vo.setAmEnd(row.getAmEnd());
            vo.setPmStart(row.getPmStart());
            vo.setPmEnd(row.getPmEnd());
            vo.setServiceTimeText(serviceTimeText(row));
            vo.setStatus(row.getStatus());
            vo.setStatusText(EnableStatusEnum.getLabel(row.getStatus()));
            vo.setSortNo(row.getSortNo());
            vo.setRemark(row.getRemark());
            vos.add(vo);
        }
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), vos);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String saveLocation(FrontDeskLocationUpsertDTO dto) {
        if (FrontDeskLocationTypeEnum.fromCode(dto.getLocationType()) == null) {
            throw new BusinessException("位置类别取值不合法");
        }
        FrontDeskLocation row = dto.getId() == null ? new FrontDeskLocation() : locationMapper.selectById(dto.getId());
        if (row == null) {
            throw new BusinessException("位置信息不存在");
        }
        if (dto.getId() == null) {
            row.setDelFlag(0);
        }
        row.setLocationName(dto.getLocationName().trim());
        row.setLocationAlias(truncate(dto.getLocationAlias(), 200));
        row.setLocationType(dto.getLocationType());
        row.setBuilding(truncate(dto.getBuilding(), 50));
        row.setFloor(truncate(dto.getFloor(), 20));
        row.setRoomNo(truncate(dto.getRoomNo(), 50));
        row.setRouteTip(truncate(dto.getRouteTip(), REMARK_MAX));
        row.setAmStart(truncate(dto.getAmStart(), 5));
        row.setAmEnd(truncate(dto.getAmEnd(), 5));
        row.setPmStart(truncate(dto.getPmStart(), 5));
        row.setPmEnd(truncate(dto.getPmEnd(), 5));
        row.setStatus(dto.getStatus() == null ? EnableStatusEnum.ENABLED.getCode() : dto.getStatus());
        row.setSortNo(dto.getSortNo() == null ? 0 : dto.getSortNo());
        row.setRemark(truncate(dto.getRemark(), REMARK_MAX));
        if (dto.getId() == null) {
            locationMapper.insert(row);
        } else {
            locationMapper.updateById(row);
        }
        return String.valueOf(row.getId());
    }

    /**
     * 服务时间文案：上午 / 下午分段，只填了一段就只出那一段，两段都没填返回 null（页面显示「—」）。
     *
     * <p>分上下午是医院真实口径——门诊上午 08:00-12:00、下午 14:30-17:30，
     * 中午是休息段。存一段「08:00-12:00 14:30-17:30」的字符串既不能排序也不能判断“现在是否服务中”。
     */
    private String serviceTimeText(FrontDeskLocation row) {
        String am = timeRange(row.getAmStart(), row.getAmEnd());
        String pm = timeRange(row.getPmStart(), row.getPmEnd());
        if (am == null && pm == null) {
            return null;
        }
        // 24 小时点位（护士站等）用「上午 00:00-24:00、下午留空」录入，文案直接出「24 小时」
        if ("00:00-24:00".equals(am) && pm == null) {
            return "24 小时";
        }
        StringBuilder sb = new StringBuilder();
        if (am != null) {
            sb.append("上午 ").append(am);
        }
        if (pm != null) {
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            sb.append("下午 ").append(pm);
        }
        return sb.toString();
    }

    /** 「HH:mm-HH:mm」；两端缺一即视为该段未维护 */
    private String timeRange(String start, String end) {
        return TextUtil.hasText(start) && TextUtil.hasText(end) ? start + "-" + end : null;
    }

    /** 操作人必须真实存在：取不到就报错，不塞 system/未知 */    private String requireOperator() {
        CurrentUser user = UserUtils.getCurrentUser();
        if (user == null || !TextUtil.hasText(user.getRealName())) {
            throw new BusinessException("登录状态失效，请重新登录");
        }
        return user.getRealName();
    }

    private String truncate(String value, int max) {
        if (!TextUtil.hasText(value)) {
            return null;
        }
        String v = value.trim();
        return v.length() <= max ? v : v.substring(0, max);
    }
}

