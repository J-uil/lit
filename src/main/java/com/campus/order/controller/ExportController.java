package com.campus.order.controller;

import com.campus.order.common.OrderStatus;
import com.campus.order.config.LoginInterceptor;
import com.campus.order.entity.ServiceOrder;
import com.campus.order.entity.User;
import com.campus.order.repository.OrderRepository;
import com.campus.order.service.AdminReportService;
import com.campus.order.service.ExportService;
import com.campus.order.service.UserService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 交易明细导出：点一下就由浏览器下载 CSV 到自己电脑，换台机器登录同样能导出。
 * 学生端各自导出自己的订单，后台导出全站订单。
 */
@Controller
@RequiredArgsConstructor
public class ExportController {

    private final OrderRepository orderRepository;
    private final ExportService exportService;
    private final AdminReportService adminReportService;
    private final UserService userService;

    private User current(HttpSession session) {
        Object uid = session.getAttribute(LoginInterceptor.SESSION_UID);
        return uid == null ? null : userService.getById((Long) uid);
    }

    private OrderStatus parseStatus(String status) {
        if (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status)) {
            return null;
        }
        try {
            return OrderStatus.valueOf(status);
        } catch (Exception e) {
            return null;
        }
    }

    /* ==================== 学生端：我的交易明细 ==================== */

    @GetMapping("/my/orders/export")
    public ResponseEntity<byte[]> myOrders(HttpSession session) {
        User me = current(session);
        if (me == null) {
            return ResponseEntity.status(401).build();
        }
        List<ServiceOrder> published = orderRepository.findByPublisher_IdOrderByCreatedAtDesc(me.getId());
        List<ServiceOrder> accepted = orderRepository.findByAccepter_IdOrderByCreatedAtDesc(me.getId());

        byte[] body = exportService.studentCsv(published, accepted);
        return download(body, exportService.fileName("我的交易明细_" + me.getUsername()));
    }

    /* ==================== 后台：全站交易明细 ==================== */

    @GetMapping("/admin/orders/export")
    public ResponseEntity<byte[]> adminOrders(@RequestParam(required = false) String kw,
                                              @RequestParam(required = false) String status) {
        List<ServiceOrder> orders = orderRepository.searchAll(
                kw == null || kw.isBlank() ? null : kw.trim(), null, parseStatus(status));
        byte[] body = exportService.adminCsv(orders);
        return download(body, exportService.fileName("平台交易明细"));
    }

    /** CSV 下载（固定 text/csv） */
    private ResponseEntity<byte[]> download(byte[] body, String fileName) {
        return download(body, fileName, new MediaType("text", "csv", StandardCharsets.UTF_8));
    }

    /** 统一处理下载响应头：附件形式、文件名 UTF-8 编码，中文不乱码 */
    private ResponseEntity<byte[]> download(byte[] body, String fileName, MediaType mediaType) {
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
        String disposition = "attachment; filename=\"" + encoded + "\"; filename*=UTF-8''" + encoded;
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(mediaType)
                .contentLength(body.length)
                .body(body);
    }

    /* ==================== 后台：整站数据导出为 Word ==================== */

    /** 管理者顶栏「⬇ 导出数据」：一份 .docx 报告，任意电脑用 Word / WPS 直接打开 */
    @GetMapping("/admin/export/docx")
    public ResponseEntity<byte[]> adminDocx() {
        byte[] body = adminReportService.buildDocx();
        MediaType docx = new MediaType("application",
                "vnd.openxmlformats-officedocument.wordprocessingml.document");
        return download(body, adminReportService.fileName(), docx);
    }
}
