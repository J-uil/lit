package com.campus.order.entity;

import com.campus.order.common.OrderAction;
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
 * 订单操作日志（透明化的核心表）。
 * 每一条记录都包含：谁（operator）、做了什么（action）、什么时候（createdAt）、说明（content）。
 * 订单详情页会把这些日志渲染成时间轴，双方与管理员都能看到完整过程，避免“逃单扯皮”。
 */
@Data
@Entity
@Table(name = "t_order_log")
public class OrderLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "order_id", nullable = false)
    private ServiceOrder order;

    /** 操作人，系统自动任务时为空 */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "operator_id")
    private User operator;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private OrderAction action;

    @Column(length = 300)
    private String content;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public String getOperatorName() {
        return operator == null ? "系统" : operator.getDisplayName();
    }

    public String getTimeText() {
        return TimeUtil.full(createdAt);
    }

    /** 时间轴圆点颜色，按动作重要程度区分 */
    public String getDotColor() {
        if (action == null) {
            return "";
        }
        return switch (action) {
            case ACCEPT, START -> "brand";
            case SUBMIT, CONFIRM, AUTO_CONFIRM -> "green";
            case CANCEL -> "orange";
            case VIOLATION, ADMIN_CANCEL, TIMEOUT -> "red";
            default -> "";
        };
    }
}
