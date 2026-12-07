package com.campus.order.entity;

import com.campus.order.common.SupportStatus;
import com.campus.order.common.TimeUtil;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 独立客服会话：不依赖订单，管理员可主动发起，学生也可从个人中心发起咨询。
 */
@Data
@Entity
@Table(name = "t_support_conversation")
public class SupportConversation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 咨询学生 */
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    @Column(nullable = false, length = 100)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private SupportStatus status = SupportStatus.OPEN;

    /** 发起人：管理员或学生账号 */
    @Column(length = 32)
    private String createdBy;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime closedAt;

    /** 管理员已读到的消息 id */
    @Column(nullable = false)
    private Long adminLastReadId = 0L;

    /** 学生已读到的消息 id */
    @Column(nullable = false)
    private Long studentLastReadId = 0L;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (status == null) {
            status = SupportStatus.OPEN;
        }
        if (adminLastReadId == null) {
            adminLastReadId = 0L;
        }
        if (studentLastReadId == null) {
            studentLastReadId = 0L;
        }
    }

    public String getStatusLabel() {
        return status == null ? SupportStatus.OPEN.getLabel() : status.getLabel();
    }

    public String getStatusColor() {
        return status == null ? SupportStatus.OPEN.getColor() : status.getColor();
    }

    public String getCreatedText() {
        return TimeUtil.full(createdAt);
    }
}
