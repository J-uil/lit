package com.campus.order.controller;

import com.campus.order.common.BizException;
import com.campus.order.common.PageUtil;
import com.campus.order.common.Role;
import com.campus.order.config.LoginInterceptor;
import com.campus.order.entity.ChatMessage;
import com.campus.order.entity.ServiceOrder;
import com.campus.order.entity.SupportConversation;
import com.campus.order.entity.SupportMessage;
import com.campus.order.entity.User;
import com.campus.order.repository.OrderRepository;
import com.campus.order.repository.UserRepository;
import com.campus.order.service.ChatService;
import com.campus.order.service.SupportService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 订单沟通 + 独立客服工作台。
 * 学生端与后台共用轮询式 JSON 接口，部署无需 WebSocket。
 */
@Controller
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;
    private final SupportService supportService;
    private final com.campus.order.service.FriendService friendService;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;

    private User current(HttpSession session) {
        Object uid = session.getAttribute(LoginInterceptor.SESSION_UID);
        return uid == null ? null : userRepository.findById((Long) uid).orElse(null);
    }

    /** 把订单消息转成前端好用的结构，避免模板和 JS 各写一套字段 */
    private List<Map<String, Object>> toJson(List<ChatMessage> list, Long meId) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (ChatMessage m : list) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", m.getId());
            row.put("senderId", m.getSender() == null ? null : m.getSender().getId());
            row.put("sender", m.getSenderName());
            row.put("avatar", m.getSender() == null ? null : m.getSender().getAvatar());
            row.put("avatarText", m.getSender() == null ? "?" : m.getSender().getAvatarText());
            row.put("role", m.getSenderRoleLabel());
            row.put("roleColor", m.getSenderRoleColor());
            row.put("gender", m.getSenderGenderSymbol());
            row.put("content", m.getContent());
            row.put("time", m.getTimeText());
            row.put("mine", meId != null && m.getSender() != null && meId.equals(m.getSender().getId()));
            row.put("admin", m.getSender() != null && m.getSender().getRole() == Role.ADMIN);
            row.put("riskFlag", m.isRiskFlag());
            row.put("hitWords", m.getHitWords());
            rows.add(row);
        }
        return rows;
    }

    /** 客服消息 JSON */
    private List<Map<String, Object>> toSupportJson(List<SupportMessage> list, Long meId) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (SupportMessage m : list) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", m.getId());
            row.put("senderId", m.getSender() == null ? null : m.getSender().getId());
            row.put("sender", m.getSenderName());
            row.put("avatar", m.getSender() == null ? null : m.getSender().getAvatar());
            row.put("avatarText", m.getSender() == null ? "?" : m.getSender().getAvatarText());
            row.put("role", m.getSenderRoleLabel());
            row.put("roleColor", "客服".equals(m.getSenderRoleLabel()) ? "chip-purple" : "chip-blue");
            row.put("gender", m.getSender() == null ? "" : m.getSender().getGenderSymbol());
            row.put("content", m.getContent());
            row.put("time", m.getTimeText());
            row.put("mine", meId != null && m.getSender() != null && meId.equals(m.getSender().getId()));
            row.put("admin", m.getSender() != null && m.getSender().getRole() == Role.ADMIN);
            row.put("riskFlag", m.isRiskFlag());
            row.put("hitWords", m.getHitWords());
            rows.add(row);
        }
        return rows;
    }

    /* ==================== 学生端：订单详情页聊天室 ==================== */

    @GetMapping("/orders/{id}/messages")
    @ResponseBody
    public ResponseEntity<?> listMessages(@PathVariable Long id, HttpSession session) {
        User me = current(session);
        ServiceOrder order = orderRepository.findById(id).orElse(null);
        if (order == null) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "msg", "订单不存在"));
        }
        if (!chatService.canChat(me, order)) {
            return ResponseEntity.status(403).body(Map.of("ok", false, "msg", "只有买家、卖家和管理员可以查看这条沟通"));
        }
        long unreadBefore = chatService.unread(me, id);
        chatService.markRead(me, id);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", true);
        body.put("orderId", id);
        body.put("unreadBefore", unreadBefore);
        body.put("messages", toJson(chatService.messages(id), me.getId()));
        return ResponseEntity.ok(body);
    }

    @PostMapping("/orders/{id}/messages")
    @ResponseBody
    public Map<String, Object> sendMessage(@PathVariable Long id,
                                           @RequestParam String content,
                                           HttpSession session) {
        Map<String, Object> body = new LinkedHashMap<>();
        User me = current(session);
        try {
            ChatMessage m = chatService.send(id, me, content);
            body.put("ok", true);
            body.put("message", toJson(List.of(m), me.getId()).get(0));
        } catch (BizException e) {
            body.put("ok", false);
            body.put("msg", e.getMessage());
        }
        return body;
    }

    /** 页面角标用的未读数 */
    @GetMapping("/chat/unread")
    @ResponseBody
    public Map<String, Object> unread(HttpSession session) {
        User me = current(session);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", true);
        body.put("total", chatService.totalUnread(me) + (me != null && me.getRole() != Role.ADMIN
                ? supportService.unreadForStudent(me.getId()) : supportService.unreadForAdmin()));
        body.put("chatUnread", chatService.totalUnread(me));
        body.put("supportUnread", me == null ? 0 : (me.getRole() == Role.ADMIN
                ? supportService.unreadForAdmin() : supportService.unreadForStudent(me.getId())));
        // 好友私聊的未读数：只用于提示音 / 提示文案，导航栏不加角标（角标只给聊天室）
        body.put("privateUnread", me == null ? 0 : friendService.unreadTotal(me.getId()));
        return body;
    }

    /* ==================== 后台：订单聊天工作台 ==================== */

    @GetMapping("/admin/chat")
    public String chatPage(@RequestParam(required = false) Long orderId, Model model, HttpSession session) {
        User me = current(session);
        List<Map<String, Object>> sessions = new ArrayList<>();
        for (ChatMessage m : chatService.conversations(100)) {
            Map<String, Object> s = new LinkedHashMap<>();
            s.put("order", m.getOrder());
            s.put("last", m);
            s.put("count", chatService.count(m.getOrder().getId()));
            s.put("unread", chatService.unread(me, m.getOrder().getId()));
            sessions.add(s);
        }
        model.addAttribute("sessions", sessions);

        ServiceOrder selected = null;
        if (orderId != null) {
            selected = orderRepository.findById(orderId).orElse(null);
        } else if (!sessions.isEmpty()) {
            selected = (ServiceOrder) sessions.get(0).get("order");
        }
        if (selected != null) {
            model.addAttribute("order", selected);
            model.addAttribute("messages", chatService.messages(selected.getId()));
            model.addAttribute("msgCount", chatService.count(selected.getId()));
            chatService.markRead(me, selected.getId());
        }
        model.addAttribute("totalUnread", chatService.totalUnread(me));
        model.addAttribute("pendingRisk", chatService.pendingRiskCount());
        model.addAttribute("supportUnread", supportService.unreadForAdmin());
        return "admin/chat";
    }

    @GetMapping("/admin/chat/{id}/messages")
    @ResponseBody
    public Map<String, Object> adminList(@PathVariable Long id, HttpSession session) {
        User me = current(session);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", true);
        body.put("orderId", id);
        body.put("unreadBefore", chatService.unread(me, id));
        body.put("messages", toJson(chatService.messages(id), me == null ? null : me.getId()));
        chatService.markRead(me, id);
        return body;
    }

    @PostMapping("/admin/chat/{id}/messages")
    @ResponseBody
    public Map<String, Object> adminSend(@PathVariable Long id,
                                         @RequestParam String content,
                                         HttpSession session) {
        Map<String, Object> body = new LinkedHashMap<>();
        User me = current(session);
        try {
            ChatMessage m = chatService.send(id, me, content);
            body.put("ok", true);
            body.put("message", toJson(List.of(m), me.getId()).get(0));
        } catch (BizException e) {
            body.put("ok", false);
            body.put("msg", e.getMessage());
        }
        return body;
    }

    /* ==================== 后台：消息检索与导出 ==================== */

    @GetMapping("/admin/chat/search")
    public String searchMessages(@RequestParam(required = false) String kw,
                                 @RequestParam(required = false) Long orderId,
                                 @RequestParam(required = false) Long senderId,
                                 @RequestParam(required = false) String from,
                                 @RequestParam(required = false) String to,
                                 @RequestParam(required = false) String onlyRisk,
                                 @RequestParam(defaultValue = "0") int page,
                                 Model model) {
        Page<ChatMessage> result = chatService.search(kw, orderId, senderId,
                parseDate(from, false), parseDate(to, true),
                "1".equals(onlyRisk) || "true".equalsIgnoreCase(onlyRisk),
                PageRequest.of(Math.max(page, 0), 15));

        model.addAttribute("page", result);
        model.addAttribute("pages", PageUtil.numbers(result));
        model.addAttribute("kw", kw);
        model.addAttribute("orderId", orderId);
        model.addAttribute("senderId", senderId);
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        model.addAttribute("onlyRisk", onlyRisk);
        model.addAttribute("users", userRepository.findAll());
        model.addAttribute("orders", orderRepository.findAll(PageRequest.of(0, 100)).getContent());
        return "admin/chat-search";
    }

    @GetMapping("/admin/chat/export")
    public void exportMessages(@RequestParam(required = false) String kw,
                               @RequestParam(required = false) Long orderId,
                               @RequestParam(required = false) Long senderId,
                               @RequestParam(required = false) String from,
                               @RequestParam(required = false) String to,
                               @RequestParam(required = false) String onlyRisk,
                               HttpServletResponse response) throws IOException {
        Page<ChatMessage> result = chatService.search(kw, orderId, senderId,
                parseDate(from, false), parseDate(to, true),
                "1".equals(onlyRisk) || "true".equalsIgnoreCase(onlyRisk),
                PageRequest.of(0, 10000));

        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=chat-messages.csv");
        PrintWriter writer = new PrintWriter(new OutputStreamWriter(response.getOutputStream(), StandardCharsets.UTF_8));
        writer.print('\uFEFF'); // Excel 识别 UTF-8
        writer.println("时间,订单编号,订单标题,发送人,角色,内容,敏感词,预警处理");
        for (ChatMessage m : result.getContent()) {
            writer.println(String.join(",",
                    csv(m.getFullTimeText()),
                    csv(m.getOrder().getOrderNo()),
                    csv(m.getOrder().getTitle()),
                    csv(m.getSenderName()),
                    csv(m.getSenderRoleLabel()),
                    csv(m.getContent()),
                    csv(m.getHitWords() == null ? "" : m.getHitWords()),
                    csv(m.getRiskLabel().isEmpty() ? "正常" : m.getRiskLabel())));
        }
        writer.flush();
        writer.close();
    }

    private String csv(String value) {
        String v = value == null ? "" : value.replace("\r", " ").replace("\n", " ");
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }

    private java.time.LocalDateTime parseDate(String value, boolean endOfDay) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            LocalDate date = LocalDate.parse(value.trim());
            return endOfDay ? date.atTime(23, 59, 59) : date.atStartOfDay();
        } catch (Exception e) {
            return null;
        }
    }

    /* ==================== 后台：敏感词预警 ==================== */

    @GetMapping("/admin/chat/alerts")
    public String alerts(@RequestParam(defaultValue = "0") int page, Model model) {
        Page<ChatMessage> result = chatService.search(null, null, null, null, null, true,
                PageRequest.of(Math.max(page, 0), 15));
        model.addAttribute("page", result);
        model.addAttribute("pages", PageUtil.numbers(result));
        model.addAttribute("pendingRisk", chatService.pendingRiskCount());
        return "admin/chat-alerts";
    }

    @PostMapping("/admin/chat/{id}/risk-handle")
    public String handleRisk(@PathVariable Long id,
                             @RequestParam(required = false) String remark,
                             HttpSession session) {
        chatService.handleRisk(id, current(session), remark);
        return "redirect:/admin/chat/alerts";
    }

    /* ==================== 独立客服工作台（管理员） ==================== */

    @GetMapping("/admin/support")
    public String adminSupport(@RequestParam(required = false) String status,
                               @RequestParam(required = false) Long id,
                               Model model) {
        List<SupportConversation> list = supportService.conversations(status, PageRequest.of(0, 100));
        model.addAttribute("conversations", list);
        model.addAttribute("status", status);
        model.addAttribute("users", userRepository.findAll());

        SupportConversation selected = null;
        if (id != null) {
            selected = supportService.get(id);
        } else if (!list.isEmpty()) {
            selected = list.get(0);
        }
        if (selected != null) {
            model.addAttribute("conversation", selected);
            model.addAttribute("messages", supportService.messages(selected.getId()));
            model.addAttribute("msgCount", supportService.count(selected.getId()));
        }
        model.addAttribute("unread", supportService.unreadForAdmin());
        return "admin/support";
    }

    @PostMapping("/admin/support")
    public String createSupport(@RequestParam Long studentId,
                                @RequestParam String title,
                                HttpSession session) {
        SupportConversation c = supportService.create(studentId, title, current(session));
        return "redirect:/admin/support?id=" + c.getId();
    }

    @GetMapping("/admin/support/{id}/messages")
    @ResponseBody
    public Map<String, Object> adminSupportMessages(@PathVariable Long id, HttpSession session) {
        User me = current(session);
        SupportConversation c = supportService.get(id);
        Map<String, Object> body = new LinkedHashMap<>();
        if (!supportService.canAccess(me, c)) {
            body.put("ok", false);
            body.put("msg", "无权查看这个会话");
            return body;
        }
        body.put("ok", true);
        body.put("messages", toSupportJson(supportService.messages(id), me == null ? null : me.getId()));
        supportService.markRead(me, id);
        return body;
    }

    @PostMapping("/admin/support/{id}/messages")
    @ResponseBody
    public Map<String, Object> adminSupportSend(@PathVariable Long id,
                                                @RequestParam String content,
                                                HttpSession session) {
        Map<String, Object> body = new LinkedHashMap<>();
        User me = current(session);
        try {
            SupportMessage m = supportService.send(id, me, content);
            body.put("ok", true);
            body.put("message", toSupportJson(List.of(m), me.getId()).get(0));
        } catch (BizException e) {
            body.put("ok", false);
            body.put("msg", e.getMessage());
        }
        return body;
    }

    @PostMapping("/admin/support/{id}/close")
    public String closeSupport(@PathVariable Long id) {
        supportService.close(id);
        return "redirect:/admin/support";
    }

    /* ==================== 学生端：在线客服 ==================== */

    @GetMapping("/my/support")
    public String mySupport(@RequestParam(required = false) Long id, Model model, HttpSession session) {
        User me = current(session);
        List<SupportConversation> list = supportService.conversations(null, PageRequest.of(0, 50)).stream()
                .filter(c -> c.getStudent() != null && c.getStudent().getId().equals(me.getId()))
                .toList();
        model.addAttribute("conversations", list);
        model.addAttribute("unread", supportService.unreadForStudent(me.getId()));

        SupportConversation selected = null;
        if (id != null) {
            selected = supportService.get(id);
            if (!supportService.canAccess(me, selected)) {
                selected = null;
            }
        } else if (!list.isEmpty()) {
            selected = list.get(0);
        }
        if (selected != null) {
            model.addAttribute("conversation", selected);
            model.addAttribute("messages", supportService.messages(selected.getId()));
            model.addAttribute("msgCount", supportService.count(selected.getId()));
        }
        return "my-support";
    }

    @PostMapping("/my/support")
    public String createMySupport(@RequestParam String title, HttpSession session) {
        User me = current(session);
        SupportConversation c = supportService.create(me.getId(), title, me);
        return "redirect:/my/support?id=" + c.getId();
    }

    @GetMapping("/my/support/{id}/messages")
    @ResponseBody
    public Map<String, Object> mySupportMessages(@PathVariable Long id, HttpSession session) {
        User me = current(session);
        SupportConversation c = supportService.get(id);
        Map<String, Object> body = new LinkedHashMap<>();
        if (!supportService.canAccess(me, c)) {
            body.put("ok", false);
            body.put("msg", "无权查看这个会话");
            return body;
        }
        body.put("ok", true);
        body.put("messages", toSupportJson(supportService.messages(id), me.getId()));
        supportService.markRead(me, id);
        return body;
    }

    @PostMapping("/my/support/{id}/messages")
    @ResponseBody
    public Map<String, Object> mySupportSend(@PathVariable Long id,
                                             @RequestParam String content,
                                             HttpSession session) {
        Map<String, Object> body = new LinkedHashMap<>();
        User me = current(session);
        try {
            SupportMessage m = supportService.send(id, me, content);
            body.put("ok", true);
            body.put("message", toSupportJson(List.of(m), me.getId()).get(0));
        } catch (BizException e) {
            body.put("ok", false);
            body.put("msg", e.getMessage());
        }
        return body;
    }
}

