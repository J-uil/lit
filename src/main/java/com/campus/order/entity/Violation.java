package com.campus.order.entity;

import com.campus.order.common.TimeUtil;
import com.campus.order.common.ViolationType;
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
 * 违约记录：接单后无故放弃（逃单）、发布者中途取消、超时等都会被记录并扣信用分。
 * 后台可查看全部违约记录，学生端在个人中心可见自己的记录。
 */
@Data
@Entity
@Table(name = "t_violation")
public class Violation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 被记录的用户 */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** 关联订单，可能为空（如恶意举报被驳回时） */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "order_id")
    private ServiceOrder order;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private ViolationType type;

    @Column(length = 300)
    private String reason;

    /** 信用分变化（负数表示扣分） */
    @Column(nullable = false)
    private Integer scoreDelta;

    @Column(length = 32)
    private String operator;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public String getCreatedText() {
        return TimeUtil.full(createdAt);
    }

    /** 扣分文案，如 -10 */
    public String getDeltaText() {
        return (scoreDelta > 0 ? "+" : "") + scoreDelta;
    }
}
