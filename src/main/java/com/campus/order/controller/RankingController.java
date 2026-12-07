package com.campus.order.controller;

import com.campus.order.common.Role;
import com.campus.order.config.LoginInterceptor;
import com.campus.order.entity.User;
import com.campus.order.repository.UserRepository;
import com.campus.order.service.UserService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

/**
 * 信誉分排行榜：发布者、接单者都可查看全体普通用户的信用分排名，信用记录透明公开。
 */
@Controller
@RequiredArgsConstructor
public class RankingController {

    private final UserRepository userRepository;
    private final UserService userService;

    @GetMapping("/ranking")
    public String ranking(HttpSession session, Model model) {
        List<User> ranking = userRepository.findRanking(Role.ADMIN);
        model.addAttribute("ranking", ranking);

        Object uid = session.getAttribute(LoginInterceptor.SESSION_UID);
        User me = uid == null ? null : userService.getById((Long) uid);
        model.addAttribute("me", me);
        return "ranking";
    }
}
