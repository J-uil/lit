package com.campus.order.config;

import com.campus.order.entity.User;
import com.campus.order.repository.UserRepository;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * 给所有页面注入当前登录用户与待审核数量，模板里可直接用 ${currentUser}。
 */
@ControllerAdvice
@RequiredArgsConstructor
public class CurrentUserAdvice {

    private final UserRepository userRepository;

    @ModelAttribute("currentUser")
    public User currentUser(HttpSession session) {
        Object uid = session.getAttribute(LoginInterceptor.SESSION_UID);
        if (uid == null) {
            return null;
        }
        return userRepository.findById((Long) uid).orElse(null);
    }
}
