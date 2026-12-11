package com.campus.order.entity;

import com.campus.order.common.OrderStatus;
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

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 服务需求订单。发布者发布需求 → 其他实名学生接单 → 执行 → 提交 → 发布者确认。
 * 每一步都会写入 t_order_log，实现“接单透明化”。
 */
@Data
@Entity
@Table(name = "t_order")
public class ServiceOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 订单编号，形如 CO20261105123001 */
    @Column(nullable = false, unique = true, length = 32)
    private String orderNo;

    @Column(nullable = false, length = 60)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    /** 发布者 */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "publisher_id", nullable = false)
    private User publisher;

    /** 接单者（未接单时为空） */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "accepter_id")
    private User accepter;

    @Column(length = 100)
    private String pickupAddress;

    @Column(length = 100)
    private String deliveryAddress;

    /** 报酬（元） */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal reward;

    /** 期望完成时间（截止时间） */
    private LocalDateTime deadline;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private OrderStatus status = OrderStatus.PENDING;

    /** 接单者提交的完成说明 / 凭证 */
    @Column(columnDefinition = "TEXT")
    private String finishProof;

    /** 接单者上传的送达照片（/uploads/xxx.png），方便发布者核对地址是否送对 */
    @Column(length = 255)
    private String finishImage;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime acceptedAt;

    private LocalDateTime submittedAt;

    private LocalDateTime completedAt;

    private LocalDateTime cancelledAt;

    @Column(length = 200)
    private String cancelReason;

    @Column(nullable = false)
    private Integer viewCount = 0;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (status == null) {
            status = OrderStatus.PENDING;
        }
        if (viewCount == null) {
            viewCount = 0;
        }
    }

    public String getCreatedText() {
        return TimeUtil.full(createdAt);
    }

    public String getDeadlineText() {
        return TimeUtil.full(deadline);
    }

    public String getAcceptedText() {
        return TimeUtil.full(acceptedAt);
    }

    public String getSubmittedText() {
        return TimeUtil.full(submittedAt);
    }

    public String getCompletedText() {
        return TimeUtil.full(completedAt);
    }

    public String getAccepterName() {
        return accepter == null ? "待接单" : accepter.getDisplayName();
    }

    /** 剩余时间文案（列表页展示，制造紧迫感并提醒接单者） */
    public String getRemainText() {
        if (deadline == null) {
            return "不限期";
        }
        Duration d = Duration.between(LocalDateTime.now(), deadline);
        if (d.isNegative()) {
            return "已超时";
        }
        long hours = d.toHours();
        if (hours >= 24) {
            return (hours / 24) + " 天 " + (hours % 24) + " 小时";
        }
        long minutes = d.toMinutes();
        if (minutes >= 60) {
            return hours + " 小时";
        }
        return Math.max(minutes, 1) + " 分钟";
    }

    /** 是否是“即将到期”（24 小时内），列表上标红 */
    public boolean isUrgent() {
        return deadline != null && Duration.between(LocalDateTime.now(), deadline).toHours() < 24
                && !Duration.between(LocalDateTime.now(), deadline).isNegative();
    }

    public boolean isOverdue() {
        return deadline != null && Duration.between(deadline, LocalDateTime.now()).toHours() >= 0;
    }
}
