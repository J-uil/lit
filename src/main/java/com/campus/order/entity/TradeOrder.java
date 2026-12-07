package com.campus.order.entity;

import com.campus.order.common.TradeOrderStatus;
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
 * 意向订单：买家对某件商品发起意向，卖家确认/拒绝，买家确认完成。
 *
 * <p>MySQL 8 唯一索引兜底：通过生成列保证“同一商品最多一笔确认（预留）订单”，
 * 即使应用层并发出现漏网，数据库唯一约束也会阻止第二笔确认落库。
 * 对应 DDL（MySQL 8）：
 * <pre>
 * ALTER TABLE t_trade_order
 *   ADD COLUMN reserved_flag BIGINT GENERATED ALWAYS AS
 *     (CASE WHEN status = 'CONFIRMED' THEN product_id ELSE NULL END) VIRTUAL,
 *   ADD UNIQUE KEY uk_product_reserved (reserved_flag);
 * </pre>
 * H2 演示库不建该生成列，并发正确性由悲观锁 + 事务保证。
 */
@Data
@Entity
@Table(name = "t_trade_order")
public class TradeOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 订单编号，形如 TO20261207123001 */
    @Column(nullable = false, unique = true, length = 32)
    private String orderNo;

    /** 买家（发起意向一方） */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "buyer_id", nullable = false)
    private User buyer;

    /** 卖家（商品所有者） */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "seller_id", nullable = false)
    private User seller;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TradeOrderStatus status = TradeOrderStatus.INTENT;

    /** 买家发起意向时的留言 */
    @Column(length = 200)
    private String message;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime confirmedAt;

    private LocalDateTime rejectedAt;

    private LocalDateTime completedAt;

    private LocalDateTime cancelledAt;

    @Column(length = 200)
    private String cancelReason;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (status == null) {
            status = TradeOrderStatus.INTENT;
        }
    }
}
