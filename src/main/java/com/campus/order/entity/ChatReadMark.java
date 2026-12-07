package com.campus.order.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 每个用户在每个订单聊天室里的已读位置，用于未读条数统计。
 */
@Data
@Entity
@Table(name = "t_chat_read_mark", uniqueConstraints =
        @UniqueConstraint(name = "uk_chat_read_user_order", columnNames = {"user_id", "order_id"}))
public class ChatReadMark {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private ServiceOrder order;

    /** 已读到的最后一条消息 id */
    @Column(nullable = false)
    private Long lastMessageId = 0L;

    private LocalDateTime readAt;
}
