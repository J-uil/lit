package com.campus.order.entity;

import com.campus.order.common.TimeUtil;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统公告：管理员发布，首页与学生端展示。
 */
@Data
@Entity
@Table(name = "t_announcement")
public class Announcement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(length = 32)
    private String publisher;

    /** 是否置顶（列名避开 SQL 关键字） */
    @Column(name = "top_flag", nullable = false)
    private boolean top = false;

    @Column(nullable = false)
    private Integer views = 0;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (views == null) {
            views = 0;
        }
    }

    public String getCreatedText() {
        return TimeUtil.full(createdAt);
    }

    /** 摘要：列表页显示前 50 字 */
    public String getSummary() {
        if (content == null) {
            return "";
        }
        String plain = content.replaceAll("\\s+", " ");
        return plain.length() > 60 ? plain.substring(0, 60) + "…" : plain;
    }
}
