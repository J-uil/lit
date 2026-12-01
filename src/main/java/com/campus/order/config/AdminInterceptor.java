package com.campus.order.config;

import com.campus.order.entity.User;
import com.campus.order.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 后台权限拦截器：/admin/** 只允许管理员访问，普通学生跳回首页。
 */
@Component
@RequiredArgsConstructor
public class AdminInterceptor implements HandlerInterceptor {

    private final UserRepository userRepository;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        HttpSession session = request.getSession(false);
        Long uid = session == null ? null : (Long) session.getAttribute(LoginInterceptor.SESSION_UID);
        User user = uid == null ? null : userRepository.findById(uid).orElse(null);

        if (user == null) {
            response.sendRedirect(request.getContextPath() + "/login?redirect=/admin/dashboard");
            return false;
        }
        if (!LoginInterceptor.isAdmin(user)) {
            response.sendRedirect(request.getContextPath() + "/?denied=1");
            return false;
        }
        return true;
    }
}
