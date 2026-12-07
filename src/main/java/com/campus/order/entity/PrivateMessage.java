package com.campus.order.entity;

import com.campus.order.common.TimeUtil;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 一对一私聊消息（微信式好友私聊）。
 * 与订单沟通（t_chat_message）分开存：私聊不绑定订单，只绑定收发双方。
 */
@Data
@Entity
@Table(name = "t_private_message", indexes = {
        @Index(name = "idx_pm_sender", columnList = "sender_id"),
        @Index(name = "idx_pm_receiver", columnList = "receiver_id"),
        @Index(name = "idx_pm_created", columnList = "created_at")
})
public class PrivateMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "sender_id", nullable = false)
    private User sender;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "receiver_id", nullable = false)
    private User receiver;

    /** 正文，最长 300 字 */
    @Column(nullable = false, length = 300)
    private String content;

    /** 接收方是否已读：进入会话时批量置为 true */
    @Column(nullable = false)
    private boolean readFlag = false;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public String getSenderName() {
        return sender == null ? "系统" : sender.getDisplayName();
    }

    /** 气泡下方的时间：当天只显示时分，跨天显示月-日 */
    public String getTimeText() {
        if (createdAt == null) {
            return "";
        }
        if (createdAt.toLocalDate().equals(LocalDate.now())) {
            return createdAt.format(DateTimeFormatter.ofPattern("HH:mm"));
        }
        return TimeUtil.shortTime(createdAt);
    }

    /** 会话列表用的简短时间：今天显示时分，昨天显示“昨天”，更早显示月-日 */
    public String getListTimeText() {
        if (createdAt == null) {
            return "";
        }
        LocalDate day = createdAt.toLocalDate();
        if (day.equals(LocalDate.now())) {
            return createdAt.format(DateTimeFormatter.ofPattern("HH:mm"));
        }
        if (day.equals(LocalDate.now().minusDays(1))) {
            return "昨天";
        }
        return TimeUtil.monthDay(createdAt);
    }
}
