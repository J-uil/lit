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
 * 订单沟通消息。
 * 一条订单就是一个三人聊天室：买家（发布者）、卖家（接单者）、管理员都能发言、都能看到，
 * 消息全部落库，出现纠纷时可以回查。
 */
@Data
@Entity
@Table(name = "t_chat_message", indexes = {
        @Index(name = "idx_chat_order", columnList = "order_id")
})
public class ChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 所属订单：聊天室按订单划分 */
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private ServiceOrder order;

    /** 发送人 */
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "sender_id", nullable = false)
    private User sender;

    /** 消息正文，最长 500 字 */
    @Column(nullable = false, length = 500)
    private String content;

    /** 是否命中敏感词（仅标记预警，默认不拦截） */
    @Column(nullable = false)
    private boolean riskFlag = false;

    /** 命中的敏感词，逗号分隔 */
    @Column(length = 200)
    private String hitWords;

    /** 预警是否已处理 */
    @Column(nullable = false)
    private boolean riskHandled = false;

    private String riskHandler;

    private LocalDateTime riskHandleAt;

    @Column(length = 200)
    private String riskRemark;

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

    /** 在这笔订单里的身份：买家 / 卖家 / 管理员 */
    public String getSenderRoleLabel() {
        if (sender == null) {
            return "系统";
        }
        if (sender.getRole() == Role.ADMIN) {
            return "管理员";
        }
        if (order != null) {
            if (order.getPublisher() != null && order.getPublisher().getId().equals(sender.getId())) {
                return "买家";
            }
            if (order.getAccepter() != null && order.getAccepter().getId().equals(sender.getId())) {
                return "卖家";
            }
        }
        return "同学";
    }

    /** 身份标签颜色：买家蓝、卖家绿、管理员紫 */
    public String getSenderRoleColor() {
        String role = getSenderRoleLabel();
        if ("管理员".equals(role)) {
            return "chip-purple";
        }
        if ("卖家".equals(role)) {
            return "chip-green";
        }
        return "chip-blue";
    }

    /** 发送人性别符号（消息头展示，如 ♂ 罗锦涛） */
    public String getSenderGenderSymbol() {
        return sender == null ? "" : sender.getGenderSymbol();
    }

    /** 消息时间：当天只显示时分，跨天带上日期 */
    public String getTimeText() {
        if (createdAt == null) {
            return "";
        }
        if (createdAt.toLocalDate().equals(LocalDate.now())) {
            return createdAt.format(DateTimeFormatter.ofPattern("HH:mm"));
        }
        return TimeUtil.shortTime(createdAt);
    }

    public String getFullTimeText() {
        return TimeUtil.full(createdAt);
    }

    /** 敏感词预警标签 */
    public String getRiskLabel() {
        if (!riskFlag) {
            return "";
        }
        return riskHandled ? "预警已处理" : "敏感词预警";
    }

    public String getRiskColor() {
        if (!riskFlag) {
            return "chip-gray";
        }
        return riskHandled ? "chip-green" : "chip-red";
    }
}
