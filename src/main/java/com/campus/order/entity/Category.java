package com.campus.order.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 服务分类：代拿、代跑腿、代写、代处理事情（管理员可在后台新增/停用）。
 */
@Data
@Entity
@Table(name = "t_category")
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 分类编码，如 TAKEOUT、RUN、WRITE、OTHER */
    @Column(nullable = false, unique = true, length = 32)
    private String code;

    @Column(nullable = false, length = 40)
    private String name;

    /** 展示图标（emoji 或文字） */
    @Column(length = 20)
    private String icon;

    @Column(length = 200)
    private String description;

    /** 建议起步价 */
    @Column(precision = 10, scale = 2)
    private BigDecimal basePrice = BigDecimal.ZERO;

    /** 参考价格区间（贴近校内真实行情），如 "¥3-8/件" */
    @Column(length = 40)
    private String priceRange = "";

    private Integer sortOrder = 0;

    @Column(nullable = false)
    private boolean enabled = true;
}
