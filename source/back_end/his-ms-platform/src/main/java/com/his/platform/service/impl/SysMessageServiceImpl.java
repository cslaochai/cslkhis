package com.his.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.base.PageResult;
import com.his.common.enums.MessageHandleStatusEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.platform.dto.MessagePageQueryDTO;
import com.his.common.entity.CurrentUser;
import com.his.platform.entity.SysMessage;
import com.his.common.enums.BizTypeEnum;
import com.his.common.enums.ChannelEnum;
import com.his.platform.mapper.SysMessageMapper;
import com.his.platform.service.RedisSequenceService;
import com.his.platform.service.SysMessageService;
import com.his.platform.support.MessagePushService;
import com.his.common.utils.UserUtils;
import com.his.platform.vo.MessageTypeCountVO;
import com.his.platform.vo.SysMessageVO;
import com.his.spi.service.FlowTodoQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 消息通知服务实现
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SysMessageServiceImpl extends ServiceImpl<SysMessageMapper, SysMessage> implements SysMessageService {

    /**
     * 处理流程待办的按钮权限码（sys_menu.permission，前端 hasPermission 用同一个字符串）。
     * 没有它的人，待办页连流程行都不渲染，铃铛也不该把这些待办计进去。
     */
    private static final String FLOW_TASK_PERMISSION = "workflow:task:handle";

    private final MessagePushService messagePushService;
    private final RedisSequenceService redisSequenceService;
    private final FlowTodoQueryService flowTodoQueryService;

    @Override
    public boolean sendSystemMessage(Long receiverId, String receiverName, String title, String content,
                                     String bizType, Long bizId) {
        return sendSystemMessage(receiverId, receiverName, title, content, bizType, bizId, null, null, null);
    }

    @Override
    public boolean sendSystemMessage(Long receiverId, String receiverName, String title, String content,
                                     String bizType, Long bizId, String severity, String payload, Integer handleStatus) {
        SysMessage message = new SysMessage();
        message.setMessageNo(redisSequenceService.generateMessageNo());
        message.setChannel(ChannelEnum.SYSTEM.getChannel());
        message.setReceiverId(receiverId);
        message.setReceiverName(receiverName);
        message.setTitle(title);
        message.setContent(content);
        message.setBizType(bizType);
        message.setBizId(bizId);
        message.setSeverity(BizTypeEnum.isValidSeverity(severity) ? severity : "info");
        message.setPayload(payload);
        message.setHandleStatus(handleStatus);
        message.setSendStatus(1); // 已发送
        message.setSendTime(LocalDateTime.now());
        message.setReadStatus(0); // 未读
        boolean saved = this.save(message);
        if (saved) {
            try {
                messagePushService.pushNewMessage(receiverId, message.getTitle(),
                        message.getBizType(), message.getSeverity(), countUnread(receiverId));
            } catch (Exception ignored) {
                // 推送通道的任何异常都不外抛
            }
        }
        return saved;
    }

    @Override
    public PageResult<SysMessageVO> queryMessagePage(MessagePageQueryDTO queryDTO) {
        LambdaQueryWrapper<SysMessage> wrapper = new LambdaQueryWrapper<>();
        // 「我发起」按发送人（create_by_id）取自己发出的消息；其余页签按接收人取发给自己的
        if (Boolean.TRUE.equals(queryDTO.getMine())) {
            wrapper.eq(SysMessage::getCreateById, currentReceiverId());
        } else {
            wrapper.eq(SysMessage::getReceiverId, currentReceiverId());
        }
        wrapper.eq(SysMessage::getSendStatus, 1)
                .eq(queryDTO.getReadStatus() != null, SysMessage::getReadStatus, queryDTO.getReadStatus())
                .eq(queryDTO.getHandleStatus() != null, SysMessage::getHandleStatus, queryDTO.getHandleStatus())
                .isNull(Boolean.TRUE.equals(queryDTO.getNotifyOnly()), SysMessage::getHandleStatus)
                .eq(TextUtil.hasText(queryDTO.getBizType()), SysMessage::getBizType, queryDTO.getBizType())
                .and(TextUtil.hasText(queryDTO.getKeyword()), w -> w
                        .like(SysMessage::getTitle, queryDTO.getKeyword())
                        .or().like(SysMessage::getContent, queryDTO.getKeyword()))
                .last("ORDER BY FIELD(severity, 'urgent', 'warning', 'info'), send_time DESC, message_id DESC");

        Page<SysMessage> page = this.page(new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize()), wrapper);

        List<SysMessageVO> voList = page.getRecords().stream().map(m -> {
            SysMessageVO vo = new SysMessageVO();
            BeanUtils.copyProperties(m, vo);
            return vo;
        }).collect(Collectors.toList());

        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), voList);
    }

    @Override
    public SseEmitter subscribe() {
        return messagePushService.register(currentReceiverId());
    }

    @Override
    public int countUnreadOfCurrentUser() {
        CurrentUser currentUser = UserUtils.getCurrentUser();
        if (currentUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        // 顶栏铃铛口径 = 未读站内信（不含 flow-task 催办）+ 待我处理的流程待办。
        // 流程待办落在 biz_flow_task、不落站内信，只数消息的话「只排了流程待办」的审批人
        // 登录后待办页有单、铃铛恒为 0（实测财务科负责人 1 条欠费处置审批、未读消息 0 条）。
        int badge = countUnreadOfBadge(currentReceiverId());
        // 与统一待办页同一道门：页面上流程行要 workflow:task:handle 才渲染，
        // 没这个权限的角色把待办计进铃铛，会变成「点了铃铛进去什么都没有」
        if (hasFlowTaskPermission(currentUser)) {
            badge += (int) flowTodoQueryService.countPendingTasks(
                    currentUser.getUserId(), currentUser.getEmployeeId(), currentUser.getCurrentRole());
        }
        return badge;
    }

    /**
     * 当前岗位能否处理流程待办（与前端 hasPermission('workflow:task:handle') 同一个权限码）。
     */
    private boolean hasFlowTaskPermission(CurrentUser currentUser) {
        for (GrantedAuthority authority : currentUser.getAuthorities()) {
            if (FLOW_TASK_PERMISSION.equals(authority.getAuthority())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 未读消息里参与铃铛计数的部分：排除 flow-task。
     *
     * <p>flow-task 是「某条待办卡了多久」的催办通知，那件事本身已经按 biz_flow_task 计进待办数，
     * 两边都算会把同一件事变成 2。催办消息仍留在收件箱里（该响的提示音照响），只是不再重复计数。
     */
    private int countUnreadOfBadge(Long receiverId) {
        LambdaQueryWrapper<SysMessage> wrapper = new LambdaQueryWrapper<SysMessage>()
                .eq(SysMessage::getReceiverId, receiverId)
                .eq(SysMessage::getSendStatus, 1)
                .eq(SysMessage::getReadStatus, 0)
                .ne(SysMessage::getBizType, BizTypeEnum.FLOW_TASK.getType());
        return (int) this.count(wrapper);
    }

    @Override
    public List<MessageTypeCountVO> typeCountsOfCurrentUser() {
        return typeCounts(currentReceiverId());
    }

    @Override
    public void markRead(Long messageId) {
        SysMessage message = this.getById(messageId);
        if (message != null && message.getReadStatus() == 0) {
            message.setReadStatus(1);
            message.setReadTime(LocalDateTime.now());
            this.updateById(message);
        }
    }

    @Override
    public void closeTodoByMessageId(Long messageId) {
        SysMessage message = this.getById(messageId);
        if (message == null) {
            throw new BusinessException("消息不存在");
        }
        if (!Objects.equals(message.getReceiverId(), currentReceiverId())) {
            throw new BusinessException("只能办结发给自己的待办");
        }
        if (message.getHandleStatus() == null) {
            throw new BusinessException("该消息是通知类，没有待办可办结（已读即闭环）");
        }
        // 幂等：重复点不报错，也不改「已关闭(2)」的既有结论
        if (!Objects.equals(MessageHandleStatusEnum.PENDING.getCode(), message.getHandleStatus())) {
            return;
        }
        message.setHandleStatus(MessageHandleStatusEnum.PROCESSED.getCode());
        message.setReadStatus(1);
        message.setReadTime(LocalDateTime.now());
        this.updateById(message);
    }

    @Override
    public void markAllRead() {
        LambdaQueryWrapper<SysMessage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysMessage::getReceiverId, currentReceiverId())
                .eq(SysMessage::getReadStatus, 0)
                .eq(SysMessage::getSendStatus, 1);

        SysMessage update = new SysMessage();
        update.setReadStatus(1);
        update.setReadTime(LocalDateTime.now());
        this.update(update, wrapper);
    }

    @Override
    public Long currentReceiverId() {
        CurrentUser currentUser = UserUtils.getCurrentUser();
        if (currentUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        return currentUser.getEmployeeId();
    }

    @Override
    public int countUnread(Long receiverId) {
        QueryWrapper<SysMessage> wrapper = new QueryWrapper<>();
        wrapper.eq("receiver_id", receiverId)
                .eq("send_status", 1)
                .eq("read_status", 0);
        return (int) this.count(wrapper);
    }

    @Override
    public List<MessageTypeCountVO> typeCounts(Long receiverId) {
        return baseMapper.selectTypeCounts(receiverId);
    }

    @Override
    public List<Long> receiverIdsOfBiz(String bizType, Long bizId) {
        QueryWrapper<SysMessage> wrapper = new QueryWrapper<>();
        wrapper.select("DISTINCT receiver_id")
                .eq("biz_type", bizType)
                .eq("biz_id", bizId)
                .eq("send_status", 1);
        // list 而不是 listObjs：BIGINT 经 listObjs 可能回 BigInteger，走实体 getter 拿到的一定是 Long
        Set<Long> ids = new LinkedHashSet<>();
        for (SysMessage m : this.list(wrapper)) {
            if (m.getReceiverId() != null) {
                ids.add(m.getReceiverId());
            }
        }
        return List.copyOf(ids);
    }

    @Override
    public void closeTodoByBiz(String bizType, Long bizId, Integer targetStatus) {
        if (bizType == null || bizId == null || targetStatus == null) {
            return;
        }
        // ① 待办型（handle_status=PENDING）：转成调用方要的终态（已处理/已关闭），
        //    同时视作已读——业务都终结了还标着「未读」，未读角标就永远清不掉
        //    （实测周海永 502 条全部消息里 691 个未读数，大半是早闭环的急诊升级提醒）。
        this.update(new LambdaUpdateWrapper<SysMessage>()
                .eq(SysMessage::getBizType, bizType)
                .eq(SysMessage::getBizId, bizId)
                .eq(SysMessage::getHandleStatus, MessageHandleStatusEnum.PENDING.getCode())
                .set(SysMessage::getHandleStatus, targetStatus)
                .set(SysMessage::getReadStatus, 1)
                .set(SysMessage::getReadTime, LocalDateTime.now()));
        // ② 通知型（handle_status IS NULL）：没有待办位，闭环只能落在已读上
        //    —— 不处理的话「全部消息」里永远挂着一条已经办完的事（病历归档了还在催归档），
        //    每催一天多一行。业务事实不成立了，提醒就不该还标着未读。
        this.update(new LambdaUpdateWrapper<SysMessage>()
                .eq(SysMessage::getBizType, bizType)
                .eq(SysMessage::getBizId, bizId)
                .isNull(SysMessage::getHandleStatus)
                .eq(SysMessage::getReadStatus, 0)
                .set(SysMessage::getReadStatus, 1)
                .set(SysMessage::getReadTime, LocalDateTime.now()));
    }

    @Override
    public boolean sentWithinHours(String bizType, Long bizId, Long receiverId, String severity, int hours) {
        Long cnt = this.count(new LambdaQueryWrapper<SysMessage>()
                .eq(SysMessage::getBizType, bizType)
                .eq(SysMessage::getBizId, bizId)
                .eq(SysMessage::getReceiverId, receiverId)
                .eq(SysMessage::getSeverity, severity)
                .ge(SysMessage::getSendTime, LocalDateTime.now().minusHours(hours)));
        return cnt != null && cnt > 0;
    }

    @Override
    public long countSentSince(String bizType, Long bizId, LocalDateTime since) {
        Long cnt = this.count(new LambdaQueryWrapper<SysMessage>()
                .eq(SysMessage::getBizType, bizType)
                .eq(SysMessage::getBizId, bizId)
                .ge(SysMessage::getSendTime, since));
        return cnt == null ? 0L : cnt;
    }
}
