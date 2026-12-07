package com.campus.order.controller;

import com.campus.order.common.BizException;
import com.campus.order.common.UserStatus;
import com.campus.order.config.LoginInterceptor;
import com.campus.order.entity.LobbyMessage;
import com.campus.order.entity.User;
import com.campus.order.repository.LobbyMessageRepository;
import com.campus.order.repository.UserRepository;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 公共聊天室（大厅）。
 * 导航栏「公告」之后的入口，发布者、接单者、管理员、超级管理员共用一个聊天室，
 * 消息带身份标签，所有人可见、可发言。轮询式接口，部署不需要 WebSocket。
 */
@Controller
@RequiredArgsConstructor
public class LobbyController {

    private final LobbyMessageRepository lobbyRepository;
    private final UserRepository userRepository;

    /** static/backgrounds 下的照片数量：每次进入随机换一张作为背景 */
    private static final int BG_COUNT = 13;

    /** 会话里记录「大厅已读到哪条消息」，用于导航角标未读数 */
    private static final String SESSION_LOBBY_SEEN = "lobbySeenId";

    private User current(HttpSession session) {
        Object uid = session.getAttribute(LoginInterceptor.SESSION_UID);
        return uid == null ? null : userRepository.findById((Long) uid).orElse(null);
    }

    private List<Map<String, Object>> toJson(List<LobbyMessage> list, Long meId) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (LobbyMessage m : list) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", m.getId());
            row.put("senderId", m.getSender() == null ? null : m.getSender().getId());
            row.put("sender", m.getSenderName());
            row.put("avatar", m.getSender() == null ? null : m.getSender().getAvatar());
            row.put("avatarText", m.getSender() == null ? "?" : m.getSender().getAvatarText());
            row.put("role", m.getIdentityLabel());
            row.put("roleColor", m.getIdentityColor());
            row.put("gender", m.getSenderGenderSymbol());
            row.put("content", m.getContent());
            row.put("time", m.getTimeText());
            row.put("mine", meId != null && m.getSender() != null && meId.equals(m.getSender().getId()));
            row.put("admin", m.getSender() != null && m.getSender().getRole() != null
                    && "ADMIN".equals(m.getSender().getRole().name()));
            rows.add(row);
        }
        return rows;
    }

    private List<LobbyMessage> latest() {
        List<LobbyMessage> list = new ArrayList<>(lobbyRepository.findTop60ByOrderByIdDesc());
        Collections.reverse(list);
        return list;
    }

    /** 聊天室页面 */
    @GetMapping("/lobby")
    public String page(Model model, HttpSession session) {
        User me = current(session);
        if (me == null) {
            return "redirect:/login";
        }
        model.addAttribute("messages", latest());
        model.addAttribute("me", me);
        long admins = userRepository.findAll().stream()
                .filter(u -> u.getRole() != null && "ADMIN".equals(u.getRole().name())).count();
        long students = userRepository.count() - admins;
        model.addAttribute("adminCount", admins);
        model.addAttribute("studentCount", students);
        model.addAttribute("bgCount", BG_COUNT);
        return "lobby";
    }

    /** 轮询拉取最近消息 */
    @GetMapping("/lobby/messages")
    @ResponseBody
    public Map<String, Object> messages(HttpSession session) {
        User me = current(session);
        Map<String, Object> body = new LinkedHashMap<>();
        if (me == null) {
            body.put("ok", false);
            body.put("msg", "请先登录");
            return body;
        }
        body.put("ok", true);
        List<LobbyMessage> list = latest();
        body.put("messages", toJson(list, me.getId()));
        // 页面打开即视为已读：把已读位置推到最新一条，导航角标随之清零
        if (!list.isEmpty()) {
            session.setAttribute(SESSION_LOBBY_SEEN, list.get(list.size() - 1).getId());
        }
        return body;
    }

    /** 导航栏「聊天室」角标：从没进过大厅时以当前最新消息为基线，不提示历史消息 */
    @GetMapping("/lobby/unread")
    @ResponseBody
    public Map<String, Object> unread(HttpSession session) {
        User me = current(session);
        Map<String, Object> body = new LinkedHashMap<>();
        if (me == null) {
            body.put("ok", false);
            body.put("count", 0);
            return body;
        }
        Object seen = session.getAttribute(SESSION_LOBBY_SEEN);
        List<LobbyMessage> top = lobbyRepository.findTop60ByOrderByIdDesc();
        long newest = top.isEmpty() ? 0 : top.get(0).getId();
        if (seen == null) {
            session.setAttribute(SESSION_LOBBY_SEEN, newest);
            body.put("ok", true);
            body.put("count", 0);
            return body;
        }
        long base = ((Number) seen).longValue();
        long count = base >= newest ? 0 : lobbyRepository.countByIdGreaterThanAndSender_IdNot(base, me.getId());
        body.put("ok", true);
        body.put("count", count);
        return body;
    }

    /** 发言 */
    @PostMapping("/lobby/messages")
    @ResponseBody
    public ResponseEntity<?> send(@RequestParam String content, HttpSession session) {
        User me = current(session);
        Map<String, Object> body = new LinkedHashMap<>();
        if (me == null) {
            return ResponseEntity.status(401).body(Map.of("ok", false, "msg", "请先登录"));
        }
        try {
            String text = content == null ? "" : content.trim();
            if (text.isEmpty()) {
                throw new BizException("说点什么再发送吧");
            }
            if (text.length() > 300) {
                throw new BizException("单条消息最多 300 字");
            }
            if (me.getStatus() != null && me.getStatus() != UserStatus.ACTIVE) {
                throw new BizException("账号已被封禁，不能在大厅发言");
            }
            LobbyMessage m = new LobbyMessage();
            m.setSender(me);
            m.setContent(text);
            lobbyRepository.save(m);
            body.put("ok", true);
            body.put("message", toJson(List.of(m), me.getId()).get(0));
        } catch (BizException e) {
            body.put("ok", false);
            body.put("msg", e.getMessage());
        }
        return ResponseEntity.ok(body);
    }

    /** 超级管理员清空大厅（普通管理员无此按钮，接口也做二次校验） */
    @PostMapping("/lobby/clear")
    public String clear(HttpSession session) {
        User me = current(session);
        if (me != null && me.isSuperAdmin()) {
            lobbyRepository.deleteAll();
        }
        return "redirect:/lobby";
    }
}

