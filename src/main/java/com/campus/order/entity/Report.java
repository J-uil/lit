package com.campus.order.entity;

import com.campus.order.common.ReportStatus;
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
 * 举报：对违规需求、恶意逃单等行为发起举报，管理员在后台处理。
 */
@Data
@Entity
@Table(name = "t_report")
public class Report {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "order_id")
    private ServiceOrder order;

    /** 举报人 */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "reporter_id", nullable = false)
    private User reporter;

    /** 被举报人 */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "target_id")
    private User target;

    @Column(nullable = false, length = 60)
    private String reason;

    @Column(columnDefinition = "TEXT")
    private String detail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ReportStatus status = ReportStatus.PENDING;

    @Column(length = 200)
    private String handleRemark;

    @Column(length = 32)
    private String handler;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime handledAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (status == null) {
            status = ReportStatus.PENDING;
        }
    }

    public String getCreatedText() {
        return TimeUtil.full(createdAt);
    }

    public String getHandledText() {
        return TimeUtil.full(handledAt);
    }

    public String getReporterName() {
        return reporter == null ? "-" : reporter.getDisplayName();
    }

    public String getTargetName() {
        return target == null ? "-" : target.getDisplayName();
    }
}
