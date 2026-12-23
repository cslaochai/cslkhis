package com.his.platform.vo;

import com.his.common.util.DateFormats;
import com.his.common.entity.CurrentUser;
import com.his.platform.entity.SysMessage;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 待办/通知两张卡共用的出参装配。
 */
public final class MessageMetricSupportVO {

    /**
     * 收件人口径：消息通知.receiver_id 存的是<b>员工ID</b>，不是用户的ID
     */
    public static Long receiverId(CurrentUser user) {
        if (user == null) {
            return null;
        }
        return user.getEmployeeId();
    }

    public static Item of(SysMessage message) {
        Item item = new Item();
        item.setMessageId(message.getMessageId() == null ? null : String.valueOf(message.getMessageId()));
        item.setBizType(message.getBizType());
        item.setTitle(message.getTitle());
        item.setContent(message.getContent());
        item.setSeverity(message.getSeverity());
        item.setBizId(message.getBizId() == null ? null : String.valueOf(message.getBizId()));
        item.setPayload(message.getPayload());
        item.setSendTime(text(message.getSendTime()));
        // 办结/已读两个闭环态必须一起出来：MessageProcessDialog 的 footer 按钮按它们判定
        // （handleStatus=0 给「办结」，readStatus=0 给「标记已读」），缺一个就只剩「关闭」
        item.setHandleStatus(message.getHandleStatus());
        item.setReadStatus(message.getReadStatus());
        return item;
    }

    public static String text(LocalDateTime time) {
        return time == null ? null : DateFormats.DATETIME_MINUTE.format(time);
    }

    /**
     * 卡片里的一条消息（字段与 lib/messageCatalog.js 的 bizType 对齐，展示名由前端查表）
     */
    @Data
    public static class Item {
        /**
         * 已是字符串：雪花 ID 出 Map 会被 JS 丢精度，见类注释
         */
        private String messageId;
        private String bizType;
        private String title;
        private String content;
        private String severity;
        private String bizId;
        private String payload;
        private String sendTime;

        /**
         * 处理状态（0-待处理 1-已处理 2-已关闭），与 SysMessageVO 同名同口径
         */
        private Integer handleStatus;

        /**
         * 已读状态（0-未读 1-已读）
         */
        private Integer readStatus;
    }
}
