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
 * 公共聊天室消息（导航「聊天室」）。
 * 与订单沟通不同，这里不绑定订单：发布者、接单者、管理员、超级管理员同处一个大厅，
 * 用来发通知、问平台问题、找搭子，消息全部落库，后台可回查。
 */
@Data
@Entity
@Table(name = "t_lobby_message", indexes = {
        @Index(name = "idx_lobby_created", columnList = "created_at")
})
public class LobbyMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "sender_id", nullable = false)
    private User sender;

    /** 消息正文，最长 300 字 */
    @Column(nullable = false, length = 300)
    private String content;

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

    /** 大厅里的身份：超级管理员 / 管理员 / 发布者 / 接单者 */
    public String getIdentityLabel() {
        if (sender == null) {
            return "系统";
        }
        if (sender.isSuperAdmin()) {
            return "超级管理员";
        }
        if (sender.getRole() == Role.ADMIN) {
            return "管理员";
        }
        return sender.getUserTypeLabel();
    }

    public String getIdentityColor() {
        if (sender == null) {
            return "chip-gray";
        }
        return sender.getIdentityColor();
    }

    public String getSenderGenderSymbol() {
        return sender == null ? "" : sender.getGenderSymbol();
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
