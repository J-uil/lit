package com.campus.order.controller;

import com.campus.order.common.Role;
import com.campus.order.config.LoginInterceptor;
import com.campus.order.entity.RealNameAuth;
import com.campus.order.entity.User;
import com.campus.order.repository.RealNameAuthRepository;
import com.campus.order.repository.UserRepository;
import com.campus.order.service.UserService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 信誉分排行榜：发布者、接单者都可查看全体普通用户的信用分排名，信用记录透明公开。
 */
@Controller
@RequiredArgsConstructor
public class RankingController {

    private final UserRepository userRepository;
    private final RealNameAuthRepository authRepository;
    private final UserService userService;

    @GetMapping("/ranking")
    public String ranking(HttpSession session, Model model) {
        List<User> users = userRepository.findRanking(Role.ADMIN);

        List<Map<String, Object>> rows = new ArrayList<>();
        for (User u : users) {
            RealNameAuth auth = authRepository.findByUser_Id(u.getId()).orElse(null);

            String college = firstNonBlank(u.getCollege(), auth == null ? null : auth.getCollege());
            String rawNo = firstNonBlank(u.getStudentNo(), auth == null ? null : auth.getStudentNo());
            String maskedNo = rawNo.isBlank() ? "未填学号" : maskNo(rawNo);

            Map<String, Object> row = new HashMap<>();
            row.put("user", u);
            row.put("college", college.isBlank() ? "未填学院" : college);
            row.put("maskedNo", maskedNo);
            rows.add(row);
        }

        model.addAttribute("rows", rows);

        Object uid = session.getAttribute(LoginInterceptor.SESSION_UID);
        User me = uid == null ? null : userService.getById((Long) uid);
        model.addAttribute("me", me);
        return "ranking";
    }

    private String firstNonBlank(String a, String b) {
        return (a != null && !a.isBlank()) ? a.trim() : (b == null ? "" : b.trim());
    }

    /** 学号脱敏：隐藏后三位，保留年级与前序序号 */
    private String maskNo(String no) {
        String n = no.trim();
        if (n.length() <= 3) {
            return "***";
        }
        return n.substring(0, n.length() - 3) + "***";
    }
}
