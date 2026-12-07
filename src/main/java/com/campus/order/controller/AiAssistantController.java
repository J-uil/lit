package com.campus.order.controller;

import com.campus.order.config.LoginInterceptor;
import com.campus.order.entity.User;
import com.campus.order.repository.UserRepository;
import com.campus.order.service.AiAssistantService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 页面右下角 AI 助手的问答接口。
 * 允许未登录访问（登录页也要能问），登录后会额外返回“我的订单”实时统计。
 */
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiAssistantController {

    private final AiAssistantService aiAssistantService;
    private final UserRepository userRepository;

    private User current(HttpSession session) {
        Object uid = session.getAttribute(LoginInterceptor.SESSION_UID);
        return uid == null ? null : userRepository.findById((Long) uid).orElse(null);
    }

    @PostMapping("/chat")
    public Map<String, Object> chat(@RequestParam(required = false) String message, HttpSession session) {
        try {
            return aiAssistantService.answer(message, current(session));
        } catch (Exception e) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("ok", false);
            body.put("reply", "助手开小差了，稍后再试，或者直接去「在线客服」找管理员。");
            body.put("quick", java.util.List.of("联系人工客服"));
            return body;
        }
    }
}
