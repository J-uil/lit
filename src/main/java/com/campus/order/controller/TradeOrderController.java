package com.campus.order.controller;

import com.campus.order.common.BizException;
import com.campus.order.config.LoginInterceptor;
import com.campus.order.entity.Product;
import com.campus.order.entity.TradeOrder;
import com.campus.order.entity.User;
import com.campus.order.service.TradeOrderService;
import com.campus.order.service.UserService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 意向订单 HTTP 入口：商品列表/发布、发起意向、卖家确认/拒绝、
 * 买家确认完成、取消、我的订单（按买家/卖家筛选）、详情（鉴权）。
 */
@Controller
@RequiredArgsConstructor
@RequestMapping("/trade")
public class TradeOrderController {

    private final TradeOrderService tradeOrderService;
    private final UserService userService;

    private User current(HttpSession session) {
        Object uid = session.getAttribute(LoginInterceptor.SESSION_UID);
        User user = uid == null ? null : userService.getById((Long) uid);
        if (user == null) {
            throw new BizException("请先登录后再操作");
        }
        return user;
    }

    /* ==================== 商品 ==================== */

    @GetMapping("/products")
    @ResponseBody
    public List<Map<String, Object>> products() {
        return tradeOrderService.productsOnSale().stream().map(this::productMap).toList();
    }

    @PostMapping("/products")
    public String publishProduct(@RequestParam String title,
                                @RequestParam BigDecimal price,
                                @RequestParam(required = false) String description,
                                HttpSession session) {
        tradeOrderService.publishProduct(title, description, price, current(session));
        return "redirect:/trade/products";
    }

    /* ==================== 订单动作 ==================== */

    @PostMapping("/orders/intent")
    public String intent(@RequestParam Long productId,
                         @RequestParam(required = false) String message,
                         HttpSession session) {
        tradeOrderService.createIntent(productId, current(session), message);
        return "redirect:/trade/orders";
    }

    @PostMapping("/orders/{id}/confirm")
    public String confirm(@PathVariable Long id, HttpSession session) {
        tradeOrderService.confirm(id, current(session));
        return "redirect:/trade/orders";
    }

    @PostMapping("/orders/{id}/reject")
    public String reject(@PathVariable Long id,
                         @RequestParam(required = false) String reason,
                         HttpSession session) {
        tradeOrderService.reject(id, current(session), reason);
        return "redirect:/trade/orders";
    }

    @PostMapping("/orders/{id}/complete")
    public String complete(@PathVariable Long id, HttpSession session) {
        tradeOrderService.complete(id, current(session));
        return "redirect:/trade/orders";
    }

    @PostMapping("/orders/{id}/cancel")
    public String cancel(@PathVariable Long id,
                         @RequestParam(required = false) String reason,
                         HttpSession session) {
        tradeOrderService.cancel(id, current(session), reason);
        return "redirect:/trade/orders";
    }

    /* ==================== 查询 ==================== */

    /** 我的订单：side=buyer 作为买家，side=seller 作为卖家，留空返回两者合并 */
    @GetMapping("/orders")
    @ResponseBody
    public List<Map<String, Object>> myOrders(@RequestParam(required = false) String side,
                                              HttpSession session) {
        return tradeOrderService.myOrders(current(session), side).stream()
                .map(this::orderMap).toList();
    }

    /** 订单详情：仅买卖双方和管理员可见（鉴权在 service 层） */
    @GetMapping("/orders/{id}")
    @ResponseBody
    public Map<String, Object> detail(@PathVariable Long id, HttpSession session) {
        return orderMap(tradeOrderService.detail(id, current(session)));
    }

    /* ==================== 序列化映射 ==================== */

    private Map<String, Object> productMap(Product p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("productNo", p.getProductNo());
        m.put("title", p.getTitle());
        m.put("description", p.getDescription());
        m.put("price", p.getPrice());
        m.put("status", p.getStatus().name());
        m.put("statusLabel", p.getStatus().getLabel());
        m.put("sellerId", p.getSeller().getId());
        m.put("sellerName", p.getSeller().getDisplayName());
        m.put("createdAt", p.getCreatedAt());
        return m;
    }

    private Map<String, Object> orderMap(TradeOrder o) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId());
        m.put("orderNo", o.getOrderNo());
        m.put("status", o.getStatus().name());
        m.put("statusLabel", o.getStatus().getLabel());
        m.put("message", o.getMessage());
        m.put("buyerId", o.getBuyer().getId());
        m.put("buyerName", o.getBuyer().getDisplayName());
        m.put("sellerId", o.getSeller().getId());
        m.put("sellerName", o.getSeller().getDisplayName());
        m.put("productId", o.getProduct().getId());
        m.put("productTitle", o.getProduct().getTitle());
        m.put("productPrice", o.getProduct().getPrice());
        m.put("cancelReason", o.getCancelReason());
        m.put("createdAt", o.getCreatedAt());
        m.put("confirmedAt", o.getConfirmedAt());
        m.put("rejectedAt", o.getRejectedAt());
        m.put("completedAt", o.getCompletedAt());
        m.put("cancelledAt", o.getCancelledAt());
        return m;
    }
}
