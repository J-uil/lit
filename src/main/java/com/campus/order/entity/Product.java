package com.campus.order.entity;

import com.campus.order.common.ProductStatus;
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
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品（可售的服务/物品）：由卖家发布，买家对其发起意向订单。
 * 状态流转：在售 ON_SALE →（被确认）预留 RESERVED →（成交）售出 OFF_SALE；
 * 被拒绝/取消后可回到在售。
 */
@Data
@Entity
@Table(name = "t_product")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 商品编号，形如 P20261207123001 */
    @Column(nullable = false, unique = true, length = 32)
    private String productNo;

    @Column(nullable = false, length = 60)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    /** 标价（元） */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    /** 卖家 */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "seller_id", nullable = false)
    private User seller;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ProductStatus status = ProductStatus.ON_SALE;

    /** 可售数量，单件商品默认为 1 */
    @Column(nullable = false)
    private Integer stock = 1;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (status == null) {
            status = ProductStatus.ON_SALE;
        }
        if (stock == null) {
            stock = 1;
        }
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = LocalDateTime.now();
    }

    /** 是否仍可被发起意向 */
    public boolean isOnSale() {
        return status == ProductStatus.ON_SALE;
    }
}
