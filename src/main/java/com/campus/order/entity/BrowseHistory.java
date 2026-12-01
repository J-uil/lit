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
import jakarta.persistence.UniqueConstraint;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 浏览记录：学生每打开一次订单详情就会留下一条记录（同一订单只保留一行，累加浏览次数）。
 * 学生端“我的浏览记录”可回看；后台可按浏览量排出热门订单。
 */
@Data
@Entity
@Table(name = "t_browse_history",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "order_id"}))
public class BrowseHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "order_id", nullable = false)
    private ServiceOrder order;

    /** 最近一次浏览时间 */
    @Column(nullable = false)
    private LocalDateTime viewedAt;

    /** 累计浏览次数 */
    @Column(nullable = false)
    private Integer viewTimes = 1;

    @PrePersist
    void prePersist() {
        if (viewedAt == null) {
            viewedAt = LocalDateTime.now();
        }
        if (viewTimes == null) {
            viewTimes = 1;
        }
    }

    public String getViewedText() {
        return TimeUtil.full(viewedAt);
    }

    /** 距离现在多久前浏览的 */
    public String getAgoText() {
        if (viewedAt == null) {
            return "";
        }
        long minutes = java.time.Duration.between(viewedAt, LocalDateTime.now()).toMinutes();
        if (minutes < 1) {
            return "刚刚";
        }
        if (minutes < 60) {
            return minutes + " 分钟前";
        }
        long hours = minutes / 60;
        if (hours < 24) {
            return hours + " 小时前";
        }
        return (hours / 24) + " 天前";
    }
}
