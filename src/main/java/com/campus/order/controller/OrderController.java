package com.campus.order.controller;

import com.campus.order.common.OrderStatus;
import com.campus.order.common.PageUtil;
import com.campus.order.common.UserStatus;
import com.campus.order.config.LoginInterceptor;
import com.campus.order.dto.OrderForm;
import com.campus.order.entity.OrderLog;
import com.campus.order.entity.Review;
import com.campus.order.entity.ServiceOrder;
import com.campus.order.entity.User;
import com.campus.order.repository.CategoryRepository;
import com.campus.order.service.ChatService;
import com.campus.order.service.OrderService;
import com.campus.order.service.ReportService;
import com.campus.order.service.UploadService;
import com.campus.order.service.UserService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 订单大厅、订单详情以及接单/提交/确认/取消等操作。
 */
@Controller
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final UserService userService;
    private final ReportService reportService;
    private final ChatService chatService;
    private final CategoryRepository categoryRepository;
    private final UploadService uploadService;

    /** 从 session 取当前用户 */
    private User current(HttpSession session) {
        Object uid = session.getAttribute(LoginInterceptor.SESSION_UID);
        return uid == null ? null : userService.getById((Long) uid);
    }

    /** 把 /orders 上的 status 文本安全地转成枚举，非法值当作“全部” */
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

    /* ==================== 订单大厅 ==================== */

    @GetMapping("/orders")
    public String list(@RequestParam(required = false) String kw,
                       @RequestParam(required = false) Long categoryId,
                       @RequestParam(required = false) String status,
                       @RequestParam(defaultValue = "0") int page,
                       Model model) {
        OrderStatus st = parseStatus(status);
        Page<ServiceOrder> result = orderService.search(kw, categoryId, st, PageRequest.of(Math.max(page, 0), 8));

        model.addAttribute("page", result);
        model.addAttribute("pages", PageUtil.numbers(result));
        model.addAttribute("kw", kw);
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("status", st);
        model.addAttribute("categories", categoryRepository.findAllByEnabledTrueOrderBySortOrderAsc());
        model.addAttribute("statusList", List.of(OrderStatus.PENDING, OrderStatus.ACCEPTED,
                OrderStatus.IN_PROGRESS, OrderStatus.SUBMITTED, OrderStatus.COMPLETED));
        return "orders";
    }

    /* ==================== 发布需求 ==================== */

    @GetMapping("/orders/new")
    public String newOrder(HttpSession session, Model model) {
        User me = current(session);
        model.addAttribute("form", new OrderForm());
        model.addAttribute("categories", categoryRepository.findAllByEnabledTrueOrderBySortOrderAsc());
        model.addAttribute("verified", me != null && me.isVerified());
        model.addAttribute("myCredit", me == null ? 0 : me.getCreditScore());
        return "order-new";
    }

    @PostMapping("/orders/new")
    public String publish(@Valid @ModelAttribute("form") OrderForm form,
                          BindingResult binding,
                          HttpSession session,
                          Model model) {
        User me = current(session);
        if (binding.hasErrors()) {
            model.addAttribute("categories", categoryRepository.findAllByEnabledTrueOrderBySortOrderAsc());
            model.addAttribute("verified", me != null && me.isVerified());
            model.addAttribute("myCredit", me == null ? 0 : me.getCreditScore());
            return "order-new";
        }
        ServiceOrder order = orderService.publish(form, me);
        return "redirect:/orders/" + order.getId() + "?created=1";
    }

    /* ==================== 订单详情 ==================== */

    @GetMapping("/orders/{id}")
    public String detail(@PathVariable Long id,
                         @RequestParam(required = false) String created,
                         HttpSession session,
                         Model model) {
        User me = current(session);
        ServiceOrder order = orderService.getById(id);

        // 每次打开详情都记一条浏览记录（后台管理员查看不计入）
        if (me != null && me.getStatus() != UserStatus.BANNED && !"ADMIN".equals(String.valueOf(me.getRole()))) {
            orderService.recordBrowse(me, order);
        }

        List<OrderLog> logs = orderService.logs(order);
        List<Review> reviews = orderService.orderReviews(order.getId());
        Review myReview = me == null ? null : orderService.myReviewOfOrder(id, me.getId());

        boolean isPublisher = me != null && order.getPublisher().getId().equals(me.getId());
        boolean isAccepter = me != null && order.getAccepter() != null && order.getAccepter().getId().equals(me.getId());
        boolean canAccept = me != null && !isPublisher && order.getStatus() == OrderStatus.PENDING
                && me.isVerified() && me.getStatus() != UserStatus.BANNED
                && me.getCreditScore() != null && me.getCreditScore() >= 60;
        // 不能接单的原因（仅在已登录、非发布者、订单仍待接单时给出提示）
        String acceptReason = null;
        if (me != null && !isPublisher && order.getStatus() == OrderStatus.PENDING) {
            if (!me.isVerified()) {
                acceptReason = "你还未完成实名认证，认证通过后才能接单";
            } else if (me.getStatus() == UserStatus.BANNED) {
                acceptReason = "账号已被封禁，暂时无法接单，请联系管理员";
            } else if (me.getCreditScore() == null || me.getCreditScore() < 60) {
                acceptReason = "信用分低于 60 分，暂时无法接单，请先处理违约记录";
            }
        }
        boolean canConfirm = isPublisher && order.getStatus() == OrderStatus.SUBMITTED;
        boolean canSubmit = isAccepter && (order.getStatus() == OrderStatus.ACCEPTED || order.getStatus() == OrderStatus.IN_PROGRESS);
        boolean canStart = isAccepter && order.getStatus() == OrderStatus.ACCEPTED;
        boolean canCancel = (isPublisher && (order.getStatus() == OrderStatus.PENDING || order.getStatus() == OrderStatus.ACCEPTED
                || order.getStatus() == OrderStatus.IN_PROGRESS))
                || (isAccepter && (order.getStatus() == OrderStatus.ACCEPTED || order.getStatus() == OrderStatus.IN_PROGRESS));
        boolean canReview = (isPublisher || isAccepter) && order.getStatus() == OrderStatus.COMPLETED && myReview == null;

        model.addAttribute("order", order);
        model.addAttribute("logs", logs);
        model.addAttribute("reviews", reviews);
        model.addAttribute("myReview", myReview);
        model.addAttribute("me", me);
        model.addAttribute("isPublisher", isPublisher);
        model.addAttribute("isAccepter", isAccepter);
        model.addAttribute("canAccept", canAccept);
        model.addAttribute("acceptReason", acceptReason);
        model.addAttribute("canConfirm", canConfirm);
        model.addAttribute("canSubmit", canSubmit);
        model.addAttribute("canStart", canStart);
        model.addAttribute("canCancel", canCancel);
        model.addAttribute("canReview", canReview);
        model.addAttribute("created", created != null);
        // 订单沟通：买家、卖家、管理员三方都能进同一个聊天室
        boolean canChat = chatService.canChat(me, order);
        model.addAttribute("canChat", canChat);
        model.addAttribute("chatMessages", canChat ? chatService.messages(id) : List.of());
        model.addAttribute("isAdminViewer", me != null && me.getRole() == com.campus.order.common.Role.ADMIN);
        return "order-detail";
    }

    /* ==================== 状态流转操作 ==================== */

    @PostMapping("/orders/{id}/accept")
    public String accept(@PathVariable Long id, HttpSession session) {
        orderService.accept(id, current(session));
        return "redirect:/orders/" + id;
    }

    @PostMapping("/orders/{id}/start")
    public String start(@PathVariable Long id, HttpSession session) {
        orderService.start(id, current(session));
        return "redirect:/orders/" + id;
    }

    @PostMapping("/orders/{id}/submit")
    public String submit(@PathVariable Long id,
                         @RequestParam String finishProof,
                         @RequestParam(value = "finishImage", required = false) MultipartFile finishImage,
                         HttpSession session) {
        // 送达照片选填：传了就存到 uploads，并把访问路径写进订单
        User me = current(session);
        String imagePath = null;
        if (finishImage != null && !finishImage.isEmpty()) {
            imagePath = uploadService.save(finishImage);
        }
        orderService.submit(id, me, finishProof, imagePath);
        return "redirect:/orders/" + id;
    }

    @PostMapping("/orders/{id}/confirm")
    public String confirm(@PathVariable Long id, HttpSession session) {
        orderService.confirm(id, current(session));
        return "redirect:/orders/" + id;
    }

    @PostMapping("/orders/{id}/cancel")
    public String cancel(@PathVariable Long id,
                         @RequestParam(required = false) String reason,
                         HttpSession session) {
        orderService.cancel(id, current(session), reason);
        return "redirect:/orders/" + id;
    }

    /* ==================== 评价与举报 ==================== */

    @PostMapping("/orders/{id}/review")
    public String review(@PathVariable Long id,
                         @RequestParam(defaultValue = "5") int rating,
                         @RequestParam(required = false) String content,
                         HttpSession session) {
        orderService.addReview(id, current(session), rating, content);
        return "redirect:/orders/" + id;
    }

    @PostMapping("/orders/{id}/report")
    public String report(@PathVariable Long id,
                         @RequestParam String reason,
                         @RequestParam(required = false) String detail,
                         HttpSession session) {
        ServiceOrder order = orderService.getById(id);
        reportService.create(order, current(session), reason, detail);
        return "redirect:/orders/" + id;
    }
}
