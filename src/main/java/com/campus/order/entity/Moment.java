package com.campus.order.entity;

import com.campus.order.common.TimeUtil;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 随手拍：一条动态 = 一段配文 + 最多 9 张本地照片，发布者和接单者都能发。
 * 图片路径用逗号拼在一起存，够用且不用多建一张表。
 */
@Data
@Entity
@Table(name = "t_moment")
public class Moment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id", nullable = false)
    private User author;

    @Column(length = 500)
    private String content;

    /** 形如 /uploads/a.jpg,/uploads/b.jpg */
    @Column(length = 1200)
    private String imageUrls;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public List<String> getImages() {
        if (imageUrls == null || imageUrls.isBlank()) {
            return new ArrayList<>();
        }
        return Arrays.stream(imageUrls.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    public String getTimeText() {
        return TimeUtil.full(createdAt);
    }
}
