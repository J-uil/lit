package com.campus.order.controller;

import com.campus.order.common.OrderStatus;
import com.campus.order.entity.Category;
import com.campus.order.entity.ServiceOrder;
import com.campus.order.repository.BrowseHistoryRepository;
import com.campus.order.repository.CategoryRepository;
import com.campus.order.repository.OrderRepository;
import com.campus.order.repository.UserRepository;
import com.campus.order.service.AnnouncementService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 首页与公告（无需登录）。
 */
@Controller
@RequiredArgsConstructor
public class HomeController {

    private final CategoryRepository categoryRepository;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final BrowseHistoryRepository browseRepository;
    private final AnnouncementService announcementService;

    @GetMapping("/")
    public String index(@RequestParam(required = false) String denied, Model model) {
        List<Category> categories = categoryRepository.findAllByEnabledTrueOrderBySortOrderAsc();
        List<ServiceOrder> latest = orderRepository.findTop6ByStatusOrderByCreatedAtDesc(OrderStatus.PENDING);

        model.addAttribute("categories", categories);
        model.addAttribute("latestOrders", latest);
        model.addAttribute("announcements", announcementService.latest());
        model.addAttribute("denied", denied != null);

        // 首页数据看板
        model.addAttribute("totalOrders", orderRepository.count());
        model.addAttribute("pendingOrders", orderRepository.countByStatus(OrderStatus.PENDING));
        model.addAttribute("completedOrders", orderRepository.countByStatus(OrderStatus.COMPLETED));
        model.addAttribute("verifiedUsers", userRepository.countByVerifiedTrue());
        model.addAttribute("totalViews", browseRepository.sumViewTimes());
        return "home";
    }

    @GetMapping("/announcements")
    public String announcements(Model model) {
        model.addAttribute("list", announcementService.listAll());
        return "announcements";
    }

    @GetMapping("/announcements/{id}")
    public String announcementDetail(@PathVariable Long id, Model model) {
        model.addAttribute("a", announcementService.read(id));
        return "announcement-detail";
    }
}
