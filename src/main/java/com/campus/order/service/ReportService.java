package com.campus.order.service;

import com.campus.order.common.BizException;
import com.campus.order.common.ReportStatus;
import com.campus.order.entity.Report;
import com.campus.order.entity.ServiceOrder;
import com.campus.order.entity.User;
import com.campus.order.repository.ReportRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 举报业务：学生举报违规需求 / 恶意逃单，管理员后台处理。
 */
@Service
@RequiredArgsConstructor
public class ReportService {

    private final ReportRepository reportRepository;

    public Page<Report> page(ReportStatus status, Pageable pageable) {
        return status == null
                ? reportRepository.findAllByOrderByCreatedAtDesc(pageable)
                : reportRepository.findByStatusOrderByCreatedAtDesc(status, pageable);
    }

    @Transactional
    public Report create(ServiceOrder order, User reporter, String reason, String detail) {
        if (reason == null || reason.isBlank()) {
            throw new BizException("请选择举报原因");
        }
        if (order == null) {
            throw new BizException("举报必须关联订单");
        }
        // 被举报人默认为订单中的“另一方”
        User target;
        if (order.getPublisher().getId().equals(reporter.getId())) {
            target = order.getAccepter();
        } else if (order.getAccepter() != null && order.getAccepter().getId().equals(reporter.getId())) {
            target = order.getPublisher();
        } else {
            throw new BizException("只有订单参与方可以举报该订单");
        }
        Report report = new Report();
        report.setOrder(order);
        report.setReporter(reporter);
        report.setTarget(target);
        report.setReason(reason.trim());
        report.setDetail(detail);
        report.setStatus(ReportStatus.PENDING);
        return reportRepository.save(report);
    }

    @Transactional
    public void handle(Long id, ReportStatus status, String remark, User admin) {
        Report report = reportRepository.findById(id).orElseThrow(() -> new BizException("举报记录不存在"));
        report.setStatus(status);
        report.setHandleRemark(remark);
        report.setHandler(admin.getUsername());
        report.setHandledAt(LocalDateTime.now());
        reportRepository.save(report);
    }

    public long countPending() {
        return reportRepository.countByStatus(ReportStatus.PENDING);
    }
}
