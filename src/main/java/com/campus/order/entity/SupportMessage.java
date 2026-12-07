package com.campus.order.entity;

import com.campus.order.common.Role;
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
 * 客服会话消息，与订单聊天分开存储，互不干扰。
 */
@Data
@Entity
@Table(name = "t_support_message", indexes = {
        @Index(name = "idx_support_msg_conv", columnList = "conversation_id")
})
public class SupportMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false)
    private SupportConversation conversation;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "sender_id", nullable = false)
    private User sender;

    @Column(nullable = false, length = 500)
    private String content;

    @Column(nullable = false)
    private boolean riskFlag = false;

    @Column(length = 200)
    private String hitWords;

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

    public String getSenderRoleLabel() {
        if (sender == null) {
            return "系统";
        }
        return sender.getRole() == Role.ADMIN ? "客服" : "学生";
    }

    public String getTimeText() {
        if (createdAt == null) {
            return "";
        }
        if (createdAt.toLocalDate().equals(LocalDate.now())) {
            return createdAt.format(DateTimeFormatter.ofPattern("HH:mm"));
        }
        return TimeUtil.shortTime(createdAt);
    }
}
