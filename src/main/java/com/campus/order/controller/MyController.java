package com.campus.order.controller;

import com.campus.order.common.PageUtil;
import com.campus.order.config.LoginInterceptor;
import com.campus.order.entity.BrowseHistory;
import com.campus.order.entity.RealNameAuth;
import com.campus.order.entity.ServiceOrder;
import com.campus.order.entity.User;
import com.campus.order.repository.BrowseHistoryRepository;
import com.campus.order.repository.OrderRepository;
import com.campus.order.repository.ReviewRepository;
import com.campus.order.repository.ViolationRepository;
import com.campus.order.service.FaceRecognitionService;
import com.campus.order.service.OrderService;
import com.campus.order.service.UploadService;
import com.campus.order.service.UserService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * 个人中心：我的订单、浏览记录、实名认证、信用档案。
 */
@Controller
@RequiredArgsConstructor
public class MyController {

    private final UserService userService;
    private final FaceRecognitionService faceService;
    private final OrderService orderService;
    private final UploadService uploadService;
    private final OrderRepository orderRepository;
    private final BrowseHistoryRepository browseRepository;
    private final ViolationRepository violationRepository;
    private final ReviewRepository reviewRepository;

    private User current(HttpSession session) {
        Object uid = session.getAttribute(LoginInterceptor.SESSION_UID);
        return uid == null ? null : userService.getById((Long) uid);
    }

    /* ==================== 我的订单 ==================== */

    @GetMapping("/my/orders")
    public String myOrders(@RequestParam(defaultValue = "published") String tab,
                           @RequestParam(defaultValue = "0") int page,
                           HttpSession session,
                           Model model) {
        User me = current(session);
        PageRequest pr = PageRequest.of(Math.max(page, 0), 8);

        Page<ServiceOrder> result = "accepted".equals(tab)
                ? orderRepository.findByAccepter_IdOrderByCreatedAtDesc(me.getId(), pr)
                : orderRepository.findByPublisher_IdOrderByCreatedAtDesc(me.getId(), pr);

        model.addAttribute("page", result);
        model.addAttribute("pages", PageUtil.numbers(result));
        model.addAttribute("tab", "accepted".equals(tab) ? "accepted" : "published");
        model.addAttribute("publishedCount", orderRepository.countByPublisher_Id(me.getId()));
        model.addAttribute("acceptedCount", orderRepository.countByAccepter_Id(me.getId()));
        model.addAttribute("completedCount",
                orderRepository.countByAccepter_IdAndStatus(me.getId(), com.campus.order.common.OrderStatus.COMPLETED));
        return "my-orders";
    }

    /* ==================== 浏览记录 ==================== */

    @GetMapping("/my/history")
    public String history(HttpSession session, Model model) {
        User me = current(session);
        List<BrowseHistory> list = orderService.myBrowseHistory(me.getId());
        long totalTimes = list.stream().mapToInt(BrowseHistory::getViewTimes).sum();
        model.addAttribute("list", list);
        model.addAttribute("totalTimes", totalTimes);
        model.addAttribute("distinctCount", list.size());
        return "my-history";
    }

    /* ==================== 实名认证 ==================== */

    @GetMapping("/my/auth")
    public String authPage(HttpSession session, Model model) {
        User me = current(session);
        RealNameAuth auth = userService.getAuth(me.getId());
        model.addAttribute("auth", auth);
        model.addAttribute("verified", me.isVerified());
        model.addAttribute("credit", me.getCreditScore());
        model.addAttribute("faceConfigured", faceService.configured());
        model.addAttribute("faceProvider", faceService.providerName());
        return "my-auth";
    }

    @PostMapping("/my/auth")
    public String submitAuth(@RequestParam String realName,
                             @RequestParam String idCard,
                             @RequestParam String studentNo,
                             @RequestParam(required = false) String college,
                             @RequestParam("cardImage") MultipartFile cardImage,
                             @RequestParam("faceImage") MultipartFile faceImage,
                             HttpSession session) throws IOException {
        User me = current(session);
        // 人脸核验：配置密钥时调用百度，否则演示模式；异常在 FaceService 内部降级为人工复核
        var faceResult = faceService.verify(cardImage.getBytes(), faceImage.getBytes(), idCard);
        String cardUrl = uploadService.save(cardImage);
        String faceUrl = uploadService.save(faceImage);
        userService.submitAuth(me, realName, idCard, studentNo, college, cardUrl, faceUrl, faceResult);
        return "redirect:/my/auth?submitted=1";
    }

    /* ==================== 个人档案 ==================== */

    @GetMapping("/my/profile")
    public String profile(HttpSession session, Model model) {
        User me = current(session);
        Double avg = reviewRepository.avgRating(me.getId());
        model.addAttribute("me", me);
        model.addAttribute("publishedCount", orderRepository.countByPublisher_Id(me.getId()));
        model.addAttribute("acceptedCount", orderRepository.countByAccepter_Id(me.getId()));
        model.addAttribute("violations", violationRepository.findByUser_IdOrderByCreatedAtDesc(me.getId()));
        model.addAttribute("reviews", orderService.reviewsAbout(me.getId()));
        model.addAttribute("avgRating", avg == null ? "暂无" : String.format("%.1f", avg));
        model.addAttribute("reviewCount", reviewRepository.countByToUser_Id(me.getId()));
        model.addAttribute("browseCount", browseRepository.countByUser_Id(me.getId()));
        model.addAttribute("auth", userService.getAuth(me.getId()));
        model.addAttribute("genders", java.util.List.of(com.campus.order.common.Gender.MALE,
                com.campus.order.common.Gender.FEMALE, com.campus.order.common.Gender.UNKNOWN));
        return "my-profile";
    }

    @PostMapping("/my/profile")
    public String updateProfile(@RequestParam(required = false) String nickname,
                                @RequestParam(required = false) String phone,
                                @RequestParam(required = false) String gender,
                                HttpSession session) {
        User me = current(session);
        // 性别：资料页可以选择男 / 女 / 不公开
        com.campus.order.common.Gender g = com.campus.order.common.Gender.parse(gender);
        // 15 天冷静期在 UserService 里统一校验，超期抛业务异常由全局处理器提示
        userService.updateProfile(me, nickname, phone, g);
        return "redirect:/my/profile?updated=1";
    }
}
