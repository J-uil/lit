package com.campus.order.controller;

import com.campus.order.common.AuthStatus;
import com.campus.order.common.OrderStatus;
import com.campus.order.common.PageUtil;
import com.campus.order.common.ReportStatus;
import com.campus.order.common.Role;
import com.campus.order.common.UserStatus;
import com.campus.order.config.LoginInterceptor;
import com.campus.order.entity.Announcement;
import com.campus.order.entity.BrowseHistory;
import com.campus.order.entity.OrderLog;
import com.campus.order.entity.RealNameAuth;
import com.campus.order.entity.ServiceOrder;
import com.campus.order.entity.User;
import com.campus.order.repository.BrowseHistoryRepository;
import com.campus.order.repository.OrderRepository;
import com.campus.order.repository.ReportRepository;
import com.campus.order.repository.RealNameAuthRepository;
import com.campus.order.repository.UserRepository;
import com.campus.order.repository.ViolationRepository;
import com.campus.order.service.AnnouncementService;
import com.campus.order.service.FaceRecognitionService;
import com.campus.order.service.OrderService;
import com.campus.order.service.ReportService;
import com.campus.order.service.StatsService;
import com.campus.order.service.UserService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 后台管理：数据看板、用户管理、实名审核、订单监管、违约与举报、公告、浏览记录。
 */
@Controller
@RequiredArgsConstructor
public class AdminController {

    private final UserService userService;
    private final FaceRecognitionService faceService;
    private final OrderService orderService;
    private final StatsService statsService;
    private final ReportService reportService;
    private final AnnouncementService announcementService;
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final RealNameAuthRepository authRepository;
    private final ViolationRepository violationRepository;
    private final ReportRepository reportRepository;
    private final BrowseHistoryRepository browseRepository;

    private User current(HttpSession session) {
        Object uid = session.getAttribute(LoginInterceptor.SESSION_UID);
        return uid == null ? null : userRepository.findById((Long) uid).orElse(null);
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

    /* ==================== 数据看板 ==================== */

    @GetMapping("/admin/dashboard")
    public String dashboard(Model model) {
        Map<String, Object> stats = statsService.dashboard();
        model.addAttribute("stats", stats);

        /* 最新订单同时算出“该单报酬占全站总额的百分比”，表格里用迷你柱形展示每一行的占比 */
        List<ServiceOrder> latest = orderRepository.search(null, null, null,
                PageRequest.of(0, 6)).getContent();
        BigDecimal total = (BigDecimal) stats.get("fundTotal");
        List<Map<String, Object>> latestRows = new ArrayList<>();
        for (ServiceOrder o : latest) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("order", o);
            row.put("share", total == null || total.compareTo(BigDecimal.ZERO) == 0
                    ? BigDecimal.ZERO
                    : o.getReward().multiply(BigDecimal.valueOf(100)).divide(total, 1, RoundingMode.HALF_UP));
            latestRows.add(row);
        }
        model.addAttribute("latestRows", latestRows);

        model.addAttribute("pendingAuthList", authRepository.findByStatusOrderBySubmitTimeAsc(AuthStatus.PENDING));
        model.addAttribute("pendingReportList", reportRepository.findByStatusOrderByCreatedAtDesc(
                ReportStatus.PENDING, PageRequest.of(0, 4)).getContent());
        model.addAttribute("pendingCount", authRepository.countByStatus(AuthStatus.PENDING));
        return "admin/dashboard";
    }

    /* ==================== 用户管理 ==================== */

    @GetMapping("/admin/users")
    public String users(@RequestParam(required = false) String kw,
                        @RequestParam(required = false) String status,
                        @RequestParam(defaultValue = "0") int page,
                        Model model) {
        UserStatus st = null;
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            try {
                st = UserStatus.valueOf(status);
            } catch (Exception ignored) {
                st = null;
            }
        }
        Page<User> result = userRepository.search(
                (kw == null || kw.isBlank()) ? null : kw.trim(), st, PageRequest.of(Math.max(page, 0), 10));
        model.addAttribute("page", result);
        model.addAttribute("pages", PageUtil.numbers(result));
        model.addAttribute("kw", kw);
        model.addAttribute("status", st);
        model.addAttribute("statusList", List.of(UserStatus.ACTIVE, UserStatus.BANNED));
        return "admin/users";
    }

    @PostMapping("/admin/users/{id}/ban")
    public String banUser(@PathVariable Long id) {
        userService.toggleBan(id);
        return "redirect:/admin/users";
    }

    /** 超级管理员：任命 / 撤销普通管理员（超管自身不可被撤销） */
    @PostMapping("/admin/users/{id}/admin")
    public String toggleAdmin(@PathVariable Long id, HttpSession session) {
        User me = current(session);
        User target = userRepository.findById(id).orElse(null);
        if (me != null && me.isSuperAdmin() && target != null && !target.isSuperAdmin()) {
            target.setRole(target.getRole() == Role.ADMIN ? Role.STUDENT : Role.ADMIN);
            userRepository.save(target);
        }
        return "redirect:/admin/users";
    }

    @PostMapping("/admin/users/{id}/credit")
    public String adjustCredit(@PathVariable Long id,
                               @RequestParam int delta,
                               @RequestParam(required = false) String reason,
                               HttpSession session) {
        userService.adjustCredit(id, delta, reason == null ? "管理员手动调整" : reason, current(session));
        return "redirect:/admin/users";
    }

    /* ==================== 实名认证审核 ==================== */

    @GetMapping("/admin/auths")
    public String auths(@RequestParam(required = false) String status, Model model) {
        AuthStatus st = null;
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            try {
                st = AuthStatus.valueOf(status);
            } catch (Exception ignored) {
                st = null;
            }
        }
        List<RealNameAuth> list = st == null
                ? authRepository.findAllByOrderBySubmitTimeDesc()
                : authRepository.findByStatusOrderBySubmitTimeAsc(st);
        model.addAttribute("list", list);
        model.addAttribute("status", st);
        model.addAttribute("pendingCount", authRepository.countByStatus(AuthStatus.PENDING));
        model.addAttribute("statusList", List.of(AuthStatus.PENDING, AuthStatus.APPROVED, AuthStatus.REJECTED));
        model.addAttribute("faceConfigured", faceService.configured());
        model.addAttribute("faceProvider", faceService.providerName());
        return "admin/auths";
    }

    @PostMapping("/admin/auths/{id}/approve")
    public String approve(@PathVariable Long id,
                          @RequestParam(required = false) String confirmedGender,
                          HttpSession session) {
        userService.approveAuth(id, current(session), com.campus.order.common.Gender.parse(confirmedGender));
        return "redirect:/admin/auths?status=PENDING";
    }

    @PostMapping("/admin/auths/{id}/reject")
    public String reject(@PathVariable Long id,
                         @RequestParam(required = false) String reason,
                         HttpSession session) {
        userService.rejectAuth(id, current(session), reason);
        return "redirect:/admin/auths?status=PENDING";
    }

    /* ==================== 订单监管 ==================== */

    @GetMapping("/admin/orders")
    public String orders(@RequestParam(required = false) String kw,
                         @RequestParam(required = false) String status,
                         @RequestParam(defaultValue = "0") int page,
                         Model model) {
        OrderStatus st = parseStatus(status);
        Page<ServiceOrder> result = orderService.search(kw, null, st, PageRequest.of(Math.max(page, 0), 10));
        model.addAttribute("page", result);
        model.addAttribute("pages", PageUtil.numbers(result));
        model.addAttribute("kw", kw);
        model.addAttribute("status", st);
        model.addAttribute("statusList", List.of(OrderStatus.PENDING, OrderStatus.ACCEPTED, OrderStatus.IN_PROGRESS,
                OrderStatus.SUBMITTED, OrderStatus.COMPLETED, OrderStatus.CANCELLED, OrderStatus.TIMEOUT));
        return "admin/orders";
    }

    @GetMapping("/admin/orders/{id}")
    public String orderDetail(@PathVariable Long id, Model model) {
        ServiceOrder order = orderService.getById(id);
        List<OrderLog> logs = orderService.logs(order);
        model.addAttribute("order", order);
        model.addAttribute("logs", logs);
        model.addAttribute("reviews", orderService.orderReviews(id));
        return "admin/order-detail";
    }

    @PostMapping("/admin/orders/{id}/cancel")
    public String cancelOrder(@PathVariable Long id,
                              @RequestParam(required = false) String reason,
                              HttpSession session) {
        orderService.adminCancel(id, current(session), reason);
        return "redirect:/admin/orders/" + id;
    }

    /* ==================== 违约记录 ==================== */

    @GetMapping("/admin/violations")
    public String violations(@RequestParam(defaultValue = "0") int page, Model model) {
        Page<com.campus.order.entity.Violation> result =
                violationRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(Math.max(page, 0), 10));
        model.addAttribute("page", result);
        model.addAttribute("pages", PageUtil.numbers(result));
        return "admin/violations";
    }

    /* ==================== 举报处理 ==================== */

    @GetMapping("/admin/reports")
    public String reports(@RequestParam(required = false) String status,
                          @RequestParam(defaultValue = "0") int page,
                          Model model) {
        ReportStatus st = null;
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            try {
                st = ReportStatus.valueOf(status);
            } catch (Exception ignored) {
                st = null;
            }
        }
        Page<com.campus.order.entity.Report> result =
                reportService.page(st, PageRequest.of(Math.max(page, 0), 10));
        model.addAttribute("page", result);
        model.addAttribute("pages", PageUtil.numbers(result));
        model.addAttribute("status", st);
        model.addAttribute("statusList", List.of(ReportStatus.PENDING, ReportStatus.HANDLED, ReportStatus.REJECTED));
        return "admin/reports";
    }

    @PostMapping("/admin/reports/{id}/handle")
    public String handleReport(@PathVariable Long id,
                               @RequestParam String status,
                               @RequestParam(required = false) String remark,
                               HttpSession session) {
        reportService.handle(id, ReportStatus.valueOf(status), remark, current(session));
        return "redirect:/admin/reports";
    }

    /* ==================== 浏览记录（全站） ==================== */

    @GetMapping("/admin/browse")
    public String browse(@RequestParam(defaultValue = "0") int page, Model model) {
        Page<BrowseHistory> result =
                browseRepository.findAllByOrderByViewedAtDesc(PageRequest.of(Math.max(page, 0), 12));
        model.addAttribute("page", result);
        model.addAttribute("pages", PageUtil.numbers(result));
        model.addAttribute("totalViews", browseRepository.sumViewTimes());
        model.addAttribute("hotOrders", browseRepository.findHotOrders(PageRequest.of(0, 6)));
        return "admin/browse";
    }

    /* ==================== 公告管理 ==================== */

    @GetMapping("/admin/announcements")
    public String announcements(Model model) {
        model.addAttribute("list", announcementService.listAll());
        return "admin/announcements";
    }

    @PostMapping("/admin/announcements")
    public String publishAnnouncement(@RequestParam String title,
                                      @RequestParam String content,
                                      @RequestParam(defaultValue = "false") boolean top,
                                      HttpSession session) {
        announcementService.publish(title, content, top, current(session));
        return "redirect:/admin/announcements";
    }

    @PostMapping("/admin/announcements/{id}/delete")
    public String deleteAnnouncement(@PathVariable Long id) {
        announcementService.delete(id);
        return "redirect:/admin/announcements";
    }

    @PostMapping("/admin/announcements/{id}/top")
    public String topAnnouncement(@PathVariable Long id) {
        announcementService.toggleTop(id);
        return "redirect:/admin/announcements";
    }
}
