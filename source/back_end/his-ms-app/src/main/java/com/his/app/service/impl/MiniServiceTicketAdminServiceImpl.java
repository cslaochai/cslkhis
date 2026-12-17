package com.his.app.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.base.PageResult;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.ServiceTicketActionEnum;
import com.his.common.enums.ServiceTicketOperatorTypeEnum;
import com.his.common.enums.ServiceTicketStatusEnum;
import com.his.common.enums.YesOrNoEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.DateFormats;
import com.his.common.util.TextUtil;
import com.his.app.dto.TicketHandleUpsertDTO;
import com.his.app.dto.TicketPageQueryDTO;
import com.his.app.entity.BizServiceMessage;
import com.his.app.entity.BizServiceTicketLog;
import com.his.app.mapper.MiniServiceLogMapper;
import com.his.app.mapper.MiniServiceMessageMapper;
import com.his.app.service.MiniServiceTicketAdminService;
import com.his.app.vo.MiniServiceDetailVO;
import com.his.app.vo.MiniServiceLogVO;
import com.his.app.vo.MiniServiceMessageListVO;
import com.his.app.vo.MiniTicketStatsVO;
import com.his.common.utils.UserUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 院内工单受理实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MiniServiceTicketAdminServiceImpl extends ServiceImpl<MiniServiceMessageMapper, BizServiceMessage> implements MiniServiceTicketAdminService {

    /**
     * 超过这个时长仍未受理算超时
     */
    private static final int OVERDUE_HOURS = 24;

    private static final int LOG_CONTENT_MAX = 1000;

    private final MiniServiceMessageMapper miniServiceMessageMapper;
    private final MiniServiceLogMapper miniServiceLogMapper;

    private String currentUsername() {
        CurrentUser user = UserUtils.getCurrentUser();
        return user == null ? null : user.getUsername();
    }

    @Override
    public PageResult<MiniServiceMessageListVO> listPage(TicketPageQueryDTO query) {
        int pageNum = query.getPageNum();
        int pageSize = query.getPageSize();

        String keyword = TextUtil.hasText(query.getKeyword()) ? query.getKeyword().trim() : null;
        String current = currentUsername();
        if (current == null) {
            throw new BusinessException("未获取到登录用户");
        }
        boolean onlyMine = Boolean.TRUE.equals(query.getOnlyMine());

        // 数据范围与 stats() 共用 visibleWrapper：只改一处，列表与统计不会漂移
        LambdaQueryWrapper<BizServiceMessage> w = onlyMine
                ? new LambdaQueryWrapper<BizServiceMessage>().eq(BizServiceMessage::getAcceptBy, current)
                : visibleWrapper(current);
        w.and(TextUtil.hasText(keyword), q -> q.like(BizServiceMessage::getMessageNo, keyword)
                        .or().like(BizServiceMessage::getContent, keyword)
                        .or().like(BizServiceMessage::getPatientName, keyword)
                        .or().like(BizServiceMessage::getContactPhone, keyword))
                .eq(query.getStatus() != null, BizServiceMessage::getStatus, query.getStatus())
                .eq(TextUtil.hasText(query.getCategoryCode()), BizServiceMessage::getCategoryCode, query.getCategoryCode());
        // 待受理优先：客服进来是找新单，不是翻历史
        w.orderByAsc(BizServiceMessage::getStatus)
                .orderByDesc(BizServiceMessage::getCreateTime)
                .orderByDesc(BizServiceMessage::getId);

        Page<BizServiceMessage> paged = page(new Page<>(pageNum, pageSize), w);
        List<MiniServiceMessageListVO> records = new ArrayList<>();
        for (BizServiceMessage row : paged.getRecords()) {
            MiniServiceMessageListVO vo = new MiniServiceMessageListVO();
            vo.setId(row.getId());
            vo.setMessageNo(row.getMessageNo());
            vo.setCategoryCode(row.getCategoryCode());
            vo.setContent(row.getContent());
            vo.setStatus(row.getStatus());
            vo.setStatusText(ServiceTicketStatusEnum.getLabel(row.getStatus()));
            vo.setAcceptByName(row.getAcceptByName());
            vo.setReplyCount(row.getReplyCount());
            vo.setHandleResult(row.getHandleResult());
            vo.setCreateTime(row.getCreateTime() == null ? "" : row.getCreateTime().format(DateFormats.DATETIME));
            records.add(vo);
        }
        return PageResult.of(paged.getTotal(), pageNum, pageSize, paged.getPages(), records);
    }

    @Override
    public MiniTicketStatsVO stats() {
        String current = currentUsername();
        if (current == null) {
            throw new BusinessException("未获取到登录用户");
        }
        // 统计口径必须与 listPage 的数据范围逐字一致（抢单池 + 我接的）：
        // 全库 count 会让页面显示「处理中 13」，点进列表只有自己的 3 张，数字与列表永远对不上。
        MiniTicketStatsVO vo = new MiniTicketStatsVO();
        vo.setWaitAccept(countVisible(current, ServiceTicketStatusEnum.WAIT_ACCEPT.getCode()));
        vo.setHandling(countVisible(current, ServiceTicketStatusEnum.HANDLING.getCode()));
        vo.setFinished(countVisible(current, ServiceTicketStatusEnum.FINISHED.getCode()));
        vo.setClosed(countVisible(current, ServiceTicketStatusEnum.CLOSED.getCode()));

        LocalDateTime deadline = LocalDateTime.now().minusHours(OVERDUE_HOURS);
        Long overdue = miniServiceMessageMapper.selectCount(visibleWrapper(current)
                .eq(BizServiceMessage::getStatus, ServiceTicketStatusEnum.WAIT_ACCEPT.getCode())
                .lt(BizServiceMessage::getCreateTime, deadline));
        vo.setOverdueWaitAccept(overdue == null ? 0 : overdue.intValue());
        return vo;
    }

    @Override
    public MiniServiceDetailVO detail(Long id) {
        BizServiceMessage ticket = requireTicket(id);
        MiniServiceDetailVO vo = new MiniServiceDetailVO();
        vo.setId(ticket.getId());
        vo.setMessageNo(ticket.getMessageNo());
        vo.setPatientName(ticket.getPatientName());
        vo.setContactPhone(ticket.getContactPhone());
        vo.setCategoryCode(ticket.getCategoryCode());
        vo.setContent(ticket.getContent());
        vo.setStatus(ticket.getStatus());
        vo.setStatusText(ServiceTicketStatusEnum.getLabel(ticket.getStatus()));
        vo.setPriority(ticket.getPriority());
        vo.setAcceptByName(ticket.getAcceptByName());
        vo.setCloseReason(ticket.getCloseReason());
        vo.setHandleResult(ticket.getHandleResult());
        vo.setCreateTime(ticket.getCreateTime() == null ? "" : ticket.getCreateTime().format(DateFormats.DATETIME));
        // 院内看全量（含内部备注），患者端才过滤
        vo.setLogs(allLogs(ticket.getId()));
        return vo;
    }

    // 私有

    @Override
    public void handle(TicketHandleUpsertDTO upsertDTO) {
        BizServiceMessage ticket = requireTicket(upsertDTO.getId());
        String action = upsertDTO.getAction() == null ? "" : upsertDTO.getAction().trim();
        CurrentUser user = UserUtils.getCurrentUser();
        String operator = user == null ? null : user.getUsername();
        String operatorName = user == null ? null : user.getRealName();
        String content = TextUtil.cut(upsertDTO.getContent(), LOG_CONTENT_MAX);

        switch (action) {
            case "accept" -> {
                if (!Objects.equals(ticket.getStatus(), ServiceTicketStatusEnum.WAIT_ACCEPT.getCode())) {
                    throw new BusinessException("只有待受理的工单能受理，当前状态："
                            + ServiceTicketStatusEnum.getLabelOrUnknown(ticket.getStatus()));
                }
                ticket.setStatus(ServiceTicketStatusEnum.HANDLING.getCode());
                ticket.setAcceptBy(operator);
                ticket.setAcceptByName(operatorName);
                ticket.setAcceptTime(LocalDateTime.now());
                ticket.setHandleBy(operator);
                miniServiceMessageMapper.updateById(ticket);
                writeLog(ticket, ServiceTicketActionEnum.ACCEPT, operatorName + " 受理了这张工单",
                        YesOrNoEnum.YES.getCode(), operator, operatorName);
            }
            case "reply" -> {
                // B-条件必填：content 只在 reply/finish/close/note 动作分支必填，受理动作可为空，@NotBlank 一刀切会挡掉受理，DTO 注解无法表达，保留
                if (!TextUtil.hasText(content)) {
                    throw new BusinessException("回复内容不能为空");
                }
                if (ServiceTicketStatusEnum.isClosed(ticket.getStatus())) {
                    throw new BusinessException("工单已关闭，不能回复");
                }
                // 回复未受理的工单 = 顺手受理，否则患者看到"有人回了但没人接"
                if (Objects.equals(ticket.getStatus(), ServiceTicketStatusEnum.WAIT_ACCEPT.getCode())) {
                    ticket.setStatus(ServiceTicketStatusEnum.HANDLING.getCode());
                    ticket.setAcceptBy(operator);
                    ticket.setAcceptByName(operatorName);
                    ticket.setAcceptTime(LocalDateTime.now());
                }
                ticket.setReplyCount((ticket.getReplyCount() == null ? 0 : ticket.getReplyCount()) + 1);
                ticket.setLastReplyTime(LocalDateTime.now());
                ticket.setHandleBy(operator);
                miniServiceMessageMapper.updateById(ticket);
                int visible = upsertDTO.getVisibleToPatient() == null
                        ? YesOrNoEnum.YES.getCode() : upsertDTO.getVisibleToPatient();
                writeLog(ticket, ServiceTicketActionEnum.REPLY, content, visible, operator, operatorName);
            }
            case "finish" -> {
                // B-条件必填：同上，办结动作才要求处理结果，DTO 注解无法表达，保留
                if (!TextUtil.hasText(content)) {
                    throw new BusinessException("办结必须写处理结果，否则患者不知道你做了什么");
                }
                if (!Objects.equals(ticket.getStatus(), ServiceTicketStatusEnum.HANDLING.getCode())) {
                    throw new BusinessException("只有处理中的工单能办结，当前状态："
                            + ServiceTicketStatusEnum.getLabelOrUnknown(ticket.getStatus()));
                }
                ticket.setStatus(ServiceTicketStatusEnum.FINISHED.getCode());
                ticket.setHandleResult(content);
                ticket.setHandleBy(operator);
                ticket.setHandleTime(LocalDateTime.now());
                miniServiceMessageMapper.updateById(ticket);
                writeLog(ticket, ServiceTicketActionEnum.FINISH, content, YesOrNoEnum.YES.getCode(), operator, operatorName);
            }
            case "close" -> {
                // B-条件必填：同上，关闭动作才要求原因，DTO 注解无法表达，保留
                if (!TextUtil.hasText(content)) {
                    throw new BusinessException("关闭必须写原因");
                }
                if (ServiceTicketStatusEnum.isClosed(ticket.getStatus())) {
                    throw new BusinessException("工单已经是关闭状态");
                }
                ticket.setStatus(ServiceTicketStatusEnum.CLOSED.getCode());
                ticket.setCloseBy(operator);
                ticket.setCloseTime(LocalDateTime.now());
                ticket.setCloseReason(content);
                miniServiceMessageMapper.updateById(ticket);
                writeLog(ticket, ServiceTicketActionEnum.CLOSE, content, YesOrNoEnum.YES.getCode(), operator, operatorName);
            }
            case "note" -> {
                // B-条件必填：同上，内部备注动作才要求内容，DTO 注解无法表达，保留
                if (!TextUtil.hasText(content)) {
                    throw new BusinessException("备注内容不能为空");
                }
                int visible = upsertDTO.getVisibleToPatient() == null
                        ? YesOrNoEnum.NO.getCode() : upsertDTO.getVisibleToPatient();
                writeLog(ticket, ServiceTicketActionEnum.REPLY, content, visible, operator, operatorName);
            }
            default -> throw new BusinessException("不支持的动作：" + action);
        }
        log.info("[院内工单] 单号={} 动作={} 操作人={}", ticket.getMessageNo(), action, operator);
    }

    private BizServiceMessage requireTicket(Long id) {
        if (id == null) {
            throw new BusinessException("工单ID不合法");
        }
        BizServiceMessage ticket = miniServiceMessageMapper.selectById(id);
        if (ticket == null) {
            throw new BusinessException("工单不存在");
        }
        // 数据归属：未分配的工单属抢单池，任意客服可看可操作；已分配的只有受理人本人才可见
        String cur = currentUsername();
        if (ticket.getAcceptBy() != null && cur != null && !ticket.getAcceptBy().equals(cur)) {
            throw new BusinessException("工单不存在或无权查看");
        }
        return ticket;
    }

    /** 客服可见范围：未分配的抢单池（任意客服可见）+ 我接的工单；已分配给他人的不可见（与 requireTicket 同一口径） */
    private LambdaQueryWrapper<BizServiceMessage> visibleWrapper(String current) {
        return new LambdaQueryWrapper<BizServiceMessage>()
                .and(q -> q.isNull(BizServiceMessage::getAcceptBy)
                        .or().eq(BizServiceMessage::getAcceptBy, current));
    }

    private int countVisible(String current, Integer status) {
        Long n = miniServiceMessageMapper.selectCount(
                visibleWrapper(current).eq(BizServiceMessage::getStatus, status));
        return n == null ? 0 : n.intValue();
    }

    private List<MiniServiceLogVO> allLogs(Long messageId) {
        List<BizServiceTicketLog> rows = miniServiceLogMapper.selectList(
                new LambdaQueryWrapper<BizServiceTicketLog>()
                        .eq(BizServiceTicketLog::getMessageId, messageId)
                        .orderByAsc(BizServiceTicketLog::getCreateTime)
                        .orderByAsc(BizServiceTicketLog::getId));
        List<MiniServiceLogVO> vos = new ArrayList<>();
        for (BizServiceTicketLog row : rows) {
            MiniServiceLogVO vo = new MiniServiceLogVO();
            vo.setAction(row.getAction());
            vo.setActionText(ServiceTicketActionEnum.getLabel(row.getAction()));
            vo.setContent(row.getContent());
            vo.setOperatorType(row.getOperatorType());
            vo.setOperatorName(row.getOperatorName());
            vo.setVisibleToPatient(row.getVisibleToPatient());
            vo.setCreateTime(row.getCreateTime() == null ? "" : row.getCreateTime().format(DateFormats.DATETIME));
            vos.add(vo);
        }
        return vos;
    }

    private void writeLog(BizServiceMessage ticket, ServiceTicketActionEnum action, String content,
                          Integer visibleToPatient, String operator, String operatorName) {
        BizServiceTicketLog logEntity = new BizServiceTicketLog();
        logEntity.setMessageId(ticket.getId());
        logEntity.setMessageNo(ticket.getMessageNo());
        logEntity.setAction(action.getCode());
        logEntity.setContent(content);
        logEntity.setVisibleToPatient(visibleToPatient);
        logEntity.setOperatorType(ServiceTicketOperatorTypeEnum.HOSPITAL.getCode());
        logEntity.setOperator(operator);
        logEntity.setOperatorName(operatorName);
        logEntity.setCreateBy(operator);
        miniServiceLogMapper.insert(logEntity);
    }

}
