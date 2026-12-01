package com.campus.order.config;

import com.campus.order.common.Role;
import com.campus.order.entity.User;
import com.campus.order.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * 登录拦截器：未登录访问受保护页面时跳转到登录页，并记住原始地址。
 */
@Component
@RequiredArgsConstructor
public class LoginInterceptor implements HandlerInterceptor {

    public static final String SESSION_UID = "uid";

    private final UserRepository userRepository;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        HttpSession session = request.getSession(false);
        Long uid = session == null ? null : (Long) session.getAttribute(SESSION_UID);
        User user = uid == null ? null : userRepository.findById(uid).orElse(null);

        if (user == null) {
            String target = request.getRequestURI();
            String query = request.getQueryString();
            if (query != null) {
                target = target + "?" + query;
            }
            String encoded = URLEncoder.encode(target, StandardCharsets.UTF_8);
            response.sendRedirect(request.getContextPath() + "/login?redirect=" + encoded);
            return false;
        }
        return true;
    }

    /** 管理员权限判断（供 AdminInterceptor 复用） */
    public static boolean isAdmin(User user) {
        return user != null && user.getRole() == Role.ADMIN;
    }
}
