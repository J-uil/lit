package com.campus.order.controller;

import com.campus.order.common.BizException;
import com.campus.order.common.OrderStatus;
import com.campus.order.config.LoginInterceptor;
import com.campus.order.entity.PrivateMessage;
import com.campus.order.entity.Review;
import com.campus.order.entity.User;
import com.campus.order.repository.OrderRepository;
import com.campus.order.repository.ReviewRepository;
import com.campus.order.repository.UserRepository;
import com.campus.order.repository.ViolationRepository;
import com.campus.order.service.FriendService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 统一聊天页（微信式）：群聊与私聊合并在同一个会话列表里，但分区独立展示。
 *
 * /chat               聊天页：左侧「群聊」区固定放校园公共聊天室，下面「好友私聊」区放一对一好友
 * /chat?room=lobby    选中群聊（公共聊天室）
 * /chat?to={id}       选中某个好友，进入一对一私聊
 * /chat/{id}/messages 拉取与某个好友的对话（轮询）
 * /friends/search     找人（按昵称 / 账号 / 学号搜），可发好友申请
 * /u/{id}             注册用户主页：身份、信誉分、成交与评价
 */
@Controller
@RequiredArgsConstructor
public class FriendController {

    private final FriendService friendService;
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final ReviewRepository reviewRepository;
    private final ViolationRepository violationRepository;
    private final com.campus.order.repository.RealNameAuthRepository authRepository;
    private final com.campus.order.repository.LobbyMessageRepository lobbyRepository;

    private User current(HttpSession session) {
        Object uid = session.getAttribute(LoginInterceptor.SESSION_UID);
        return uid == null ? null : userRepository.findById((Long) uid).orElse(null);
    }

    private List<Map<String, Object>> toJson(List<PrivateMessage> list, Long meId) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (PrivateMessage m : list) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", m.getId());
            row.put("senderId", m.getSender() == null ? null : m.getSender().getId());
            row.put("sender", m.getSenderName());
            row.put("avatar", m.getSender() == null ? null : m.getSender().getAvatar());
            row.put("avatarText", m.getSender() == null ? "?" : m.getSender().getAvatarText());
            row.put("role", m.getSender() == null ? "同学" : m.getSender().getIdentityLabel());
            row.put("roleColor", m.getSender() == null ? "chip-gray" : m.getSender().getIdentityColor());
            row.put("gender", m.getSender() == null ? "" : m.getSender().getGenderSymbol());
            row.put("content", m.getContent());
            row.put("time", m.getTimeText());
            row.put("mine", meId != null && m.getSender() != null && meId.equals(m.getSender().getId()));
            rows.add(row);
        }
        return rows;
    }

    /* ==================== 统一聊天页（群聊 + 私聊） ==================== */

    @GetMapping("/chat")
    public String chat(@RequestParam(required = false) Long to,
                       @RequestParam(required = false) String room,
                       Model model, HttpSession session) {
        User me = current(session);
        if (me == null) {
            return "redirect:/login";
        }
        model.addAttribute("me", me);
        model.addAttribute("conversations", friendService.conversations(me));
        model.addAttribute("pending", friendService.pendingFor(me.getId()));
        model.addAttribute("pendingCount", friendService.pendingFor(me.getId()).size());
        model.addAttribute("bgCount", 13);

        /* ---- 群聊分区：校园公共聊天室的概览信息 ---- */
        List<com.campus.order.entity.LobbyMessage> latest =
                new ArrayList<>(lobbyRepository.findTop60ByOrderByIdDesc());
        com.campus.order.entity.LobbyMessage last = latest.isEmpty() ? null : latest.get(0);
        model.addAttribute("lobbyPreview", last == null
                ? "还没有人发言，来说第一句吧"
                : last.getSenderName() + "：" + last.getContent());
        model.addAttribute("lobbyTime", last == null ? "" : last.getTimeText());
        long admins = userRepository.findAll().stream()
                .filter(u -> u.getRole() != null && "ADMIN".equals(u.getRole().name())).count();
        model.addAttribute("adminCount", admins);
        model.addAttribute("studentCount", userRepository.count() - admins);

        /* ---- 右侧窗口：默认停在群聊，点好友才切到一对一 ---- */
        boolean lobbyMode = (to == null) && (room == null || room.isBlank() || "lobby".equalsIgnoreCase(room));
        model.addAttribute("room", lobbyMode ? "lobby" : "");
        model.addAttribute("lobbyMode", lobbyMode);

        if (to != null && !to.equals(me.getId())) {
            User peer = userRepository.findById(to).orElse(null);
            if (peer != null) {
                model.addAttribute("peer", peer);
                model.addAttribute("relation", friendService.relation(me.getId(), to));
                model.addAttribute("canChat", friendService.canChat(me.getId(), to));
                model.addAttribute("messages", friendService.conversation(me.getId(), to));
            }
        }
        return "chat";
    }

    @GetMapping("/chat/{peerId}/messages")
    @ResponseBody
    public Map<String, Object> messages(@PathVariable Long peerId, HttpSession session) {
        User me = current(session);
        Map<String, Object> body = new LinkedHashMap<>();
        if (me == null) {
            body.put("ok", false);
            body.put("msg", "请先登录");
            return body;
        }
        if (!friendService.canChat(me.getId(), peerId)) {
            body.put("ok", false);
            body.put("msg", "先加为好友才能私聊");
            body.put("messages", List.of());
            return body;
        }
        friendService.markRead(me.getId(), peerId);
        body.put("ok", true);
        body.put("messages", toJson(friendService.peekConversation(me.getId(), peerId), me.getId()));
        return body;
    }

    @PostMapping("/chat/{peerId}/messages")
    @ResponseBody
    public ResponseEntity<?> send(@PathVariable Long peerId, @RequestParam String content, HttpSession session) {
        User me = current(session);
        Map<String, Object> body = new LinkedHashMap<>();
        if (me == null) {
            return ResponseEntity.status(401).body(Map.of("ok", false, "msg", "请先登录"));
        }
        try {
            PrivateMessage m = friendService.send(me, peerId, content);
            body.put("ok", true);
            body.put("message", toJson(List.of(m), me.getId()).get(0));
        } catch (BizException e) {
            body.put("ok", false);
            body.put("msg", e.getMessage());
        }
        return ResponseEntity.ok(body);
    }

    /* ==================== 加好友 ==================== */

    @GetMapping("/friends/search")
    public String search(@RequestParam(required = false) String q, Model model, HttpSession session) {
        User me = current(session);
        if (me == null) {
            return "redirect:/login";
        }
        model.addAttribute("me", me);
        model.addAttribute("q", q == null ? "" : q);
        List<User> users = friendService.searchUsers(me.getId(), q);
        model.addAttribute("users", users);
        Map<Long, String> relations = new LinkedHashMap<>();
        Map<Long, String> colleges = new LinkedHashMap<>();
        for (User u : users) {
            relations.put(u.getId(), friendService.relation(me.getId(), u.getId()));
            String college = u.getCollege();
            if (college == null || college.isBlank()) {
                var auth = authRepository.findByUser_Id(u.getId()).orElse(null);
                if (auth != null && auth.getCollege() != null && !auth.getCollege().isBlank()) {
                    college = auth.getCollege();
                }
            }
            colleges.put(u.getId(), college == null || college.isBlank() ? "未填写学院" : college);
        }
        model.addAttribute("relations", relations);
        model.addAttribute("colleges", colleges);
        model.addAttribute("pendingCount", friendService.pendingFor(me.getId()).size());
        model.addAttribute("bgCount", 13);
        return "friends-search";
    }

    @PostMapping("/friends/request/{id}")
    public String request(@PathVariable Long id, HttpServletRequest request, HttpSession session, Model model) {
        User me = current(session);
        if (me == null) {
            return "redirect:/login";
        }
        try {
            friendService.request(me, id);
            model.addAttribute("msg", "好友申请已发送，等对方同意就能聊天了");
        } catch (BizException e) {
            model.addAttribute("err", e.getMessage());
        }
        // 申请是从哪个页面发出的，就回到哪个页面（主页 / 找人页 / 私聊页）
        String from = request.getHeader("Referer");
        if (from != null && from.contains("/chat")) {
            return "redirect:/chat?to=" + id;
        }
        return "redirect:/u/" + id;
    }

    @PostMapping("/friends/accept/{id}")
    public String accept(@PathVariable Long id, HttpSession session) {
        User me = current(session);
        if (me == null) {
            return "redirect:/login";
        }
        friendService.accept(me, id);
        return "redirect:/chat?to=" + id;
    }

    @PostMapping("/friends/reject/{id}")
    public String reject(@PathVariable Long id, HttpSession session) {
        User me = current(session);
        if (me == null) {
            return "redirect:/login";
        }
        friendService.reject(me, id);
        return "redirect:/chat";
    }

    @PostMapping("/friends/remove/{id}")
    public String remove(@PathVariable Long id, HttpSession session) {
        User me = current(session);
        if (me == null) {
            return "redirect:/login";
        }
        friendService.removeFriend(me, id);
        return "redirect:/u/" + id;
    }

    /* ==================== 用户主页 ==================== */

    @GetMapping("/u/{id}")
    public String profile(@PathVariable Long id, Model model, HttpSession session) {
        User me = current(session);
        User target = userRepository.findById(id).orElse(null);
        if (target == null) {
            model.addAttribute("err", "这位同学不存在或已注销");
            model.addAttribute("bgCount", 13);
            return "user-profile";
        }
        model.addAttribute("bgCount", 13);
        model.addAttribute("target", target);
        model.addAttribute("me", me);
        model.addAttribute("isSelf", me != null && me.getId().equals(target.getId()));
        model.addAttribute("relation", me == null ? "NONE" : friendService.relation(me.getId(), target.getId()));
        model.addAttribute("relationLabel", me == null ? "加为好友" : friendService.relationLabel(me.getId(), target.getId()));
        model.addAttribute("canChat", me != null && friendService.canChat(me.getId(), target.getId()));

        model.addAttribute("publishedCount", orderRepository.countByPublisher_Id(target.getId()));
        model.addAttribute("takenCount", orderRepository.countByAccepter_Id(target.getId()));
        model.addAttribute("completedCount", orderRepository.countByAccepter_IdAndStatus(target.getId(), OrderStatus.COMPLETED));
        model.addAttribute("friendCount", friendService.friendsOf(target.getId()).size());
        model.addAttribute("violationCount", violationRepository.countByUser_Id(target.getId()));

        Double avg = reviewRepository.avgRating(target.getId());
        long reviewCount = reviewRepository.countByToUser_Id(target.getId());
        model.addAttribute("avgRating", avg == null ? null : String.format("%.1f", avg));
        model.addAttribute("reviewCount", reviewCount);
        List<Review> reviews = reviewRepository.findByToUser_IdOrderByCreatedAtDesc(target.getId());
        model.addAttribute("reviews", reviews.size() > 3 ? reviews.subList(0, 3) : reviews);

        int score = target.getCreditScore() == null ? 0 : target.getCreditScore();
        model.addAttribute("creditPercent", Math.max(0, Math.min(100, score)));

        // 资料页的学院 / 学号以实名认证提交的信息为准（注册时可能没填）
        String college = target.getCollege();
        String studentNo = target.getStudentNo();
        var auth = authRepository.findByUser_Id(target.getId()).orElse(null);
        if (auth != null) {
            if ((college == null || college.isBlank()) && auth.getCollege() != null) {
                college = auth.getCollege();
            }
            if ((studentNo == null || studentNo.isBlank()) && auth.getStudentNo() != null) {
                studentNo = auth.getStudentNo();
            }
        }
        model.addAttribute("collegeText", college == null || college.isBlank() ? "未填写" : college);
        model.addAttribute("studentNoText", studentNo == null || studentNo.isBlank() ? "未填写"
                : (studentNo.length() > 4 ? studentNo.substring(0, 4) + "****" : studentNo));
        return "user-profile";
    }
}
