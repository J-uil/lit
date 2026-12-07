package com.campus.order.controller;

import com.campus.order.common.BizException;
import com.campus.order.common.Role;
import com.campus.order.common.TimeUtil;
import com.campus.order.common.UserType;
import com.campus.order.config.LoginInterceptor;
import com.campus.order.entity.User;
import com.campus.order.service.UploadService;
import com.campus.order.service.UserService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 登录 / 注册 / 退出。
 */
@Controller
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;
    private final UploadService uploadService;

    @GetMapping("/login")
    public String loginPage(@RequestParam(required = false) String redirect,
                            HttpServletRequest request,
                            Model model) {
        model.addAttribute("redirect", redirect);
        // 读取浏览器里保存的“登录记录”：最近登录过的账号 + 昵称 + 上次登录时间
        List<Map<String, Object>> saved = readRememberedAccounts(request);
        model.addAttribute("rememberedAccounts", saved);
        if (!saved.isEmpty()) {
            // 默认回填最近一次的账号，下次登录不用再敲账号
            model.addAttribute("username", saved.get(0).get("username"));
        }
        return "login";
    }

    @PostMapping("/login")
    public String login(@RequestParam String username,
                        @RequestParam String password,
                        @RequestParam(required = false) String redirect,
                        @RequestParam(required = false) String remember,
                        HttpServletRequest request,
                        HttpServletResponse response,
                        HttpSession session,
                        Model model) {
        try {
            User user = userService.login(username, password);
            session.setAttribute(LoginInterceptor.SESSION_UID, user.getId());
            session.setMaxInactiveInterval(120 * 60);
            // 勾选了“记住账号”就把这次登录写进浏览器登录记录，下次自动回填
            boolean keep = remember != null && !"false".equalsIgnoreCase(remember) && !"0".equals(remember);
            if (keep) {
                writeRememberedAccount(request, response, user);
            } else {
                clearRememberedCookie(response);
            }
            if (user.getRole() == Role.ADMIN) {
                return "redirect:/admin/dashboard";
            }
            if (redirect != null && redirect.startsWith("/") && !redirect.startsWith("//")) {
                return "redirect:" + redirect;
            }
            return "redirect:/";
        } catch (BizException e) {
            model.addAttribute("err", e.getMessage());
            model.addAttribute("username", username);
            model.addAttribute("redirect", redirect);
            model.addAttribute("rememberedAccounts", readRememberedAccounts(request));
            return "login";
        }
    }

    /* ==================== 登录记录（记住账号） ==================== */
    /*
     * 实现思路：不使用 Session，也不把密码写进 Cookie（不安全）。
     * 只把“账号 / 昵称 / 上次登录时间 / 累计登录次数”编码后放进一个 30 天有效的 Cookie，
     * 登录页据此自动回填账号，并展示“最近登录”列表，点一下即可切换账号。
     */

    /** Cookie 名称 */
    private static final String COOKIE_ACCOUNTS = "campus_login_records";
    /** 登录记录保留 30 天 */
    private static final int REMEMBER_SECONDS = 30 * 24 * 60 * 60;
    /** 最多保留 3 个账号 */
    private static final int MAX_ACCOUNTS = 3;

    /** 读取并解析登录记录 Cookie（失败时返回空列表，不影响正常登录） */
    private List<Map<String, Object>> readRememberedAccounts(HttpServletRequest request) {
        List<Map<String, Object>> list = new ArrayList<>();
        if (request == null || request.getCookies() == null) {
            return list;
        }
        for (Cookie c : request.getCookies()) {
            if (!COOKIE_ACCOUNTS.equals(c.getName())) {
                continue;
            }
            String raw = c.getValue();
            if (raw == null || raw.isEmpty()) {
                continue;
            }
            try {
                raw = URLDecoder.decode(raw, StandardCharsets.UTF_8);
            } catch (Exception ignored) {
                continue;
            }
            for (String entry : raw.split("\n")) {
                String[] f = entry.split("\\|", -1);
                if (f.length < 4) {
                    continue;
                }
                String nickname = safeDecode(f[1]);
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("username", safeDecode(f[0]));
                item.put("nickname", nickname);
                item.put("initial", nickname.isEmpty() ? "同" : nickname.substring(0, 1));
                item.put("rawTime", f[2]);
                item.put("time", TimeUtil.full(fromMillis(f[2])));
                item.put("count", f[3]);
                list.add(item);
            }
        }
        return list;
    }

    /** 登录成功后更新登录记录：本次账号置顶，其余顺延，最多 MAX_ACCOUNTS 条 */
    private void writeRememberedAccount(HttpServletRequest request, HttpServletResponse response, User user) {
        List<Map<String, Object>> old = readRememberedAccounts(request);
        List<String[]> entries = new ArrayList<>();
        long count = 1;
        // 先保留已经存在的旧记录（除本次账号外）
        for (Map<String, Object> item : old) {
            String u = String.valueOf(item.get("username"));
            if (u.equalsIgnoreCase(user.getUsername())) {
                // 本次账号的累计登录次数 = 旧次数 + 1
                try {
                    count = Long.parseLong(String.valueOf(item.get("count"))) + 1;
                } catch (Exception ignored) {
                    count = 1;
                }
                continue;
            }
            entries.add(new String[]{encode(u), encode(String.valueOf(item.get("nickname"))),
                    String.valueOf(item.get("rawTime")), String.valueOf(item.get("count"))});
        }
        entries.add(0, new String[]{
                encode(user.getUsername()),
                encode(user.getDisplayName()),
                String.valueOf(System.currentTimeMillis()),
                String.valueOf(count)
        });
        if (entries.size() > MAX_ACCOUNTS) {
            entries = entries.subList(0, MAX_ACCOUNTS);
        }
        StringBuilder sb = new StringBuilder();
        for (String[] e : entries) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(e[0]).append('|').append(e[1]).append('|').append(e[2]).append('|').append(e[3]);
        }
        Cookie cookie = new Cookie(COOKIE_ACCOUNTS, URLEncoder.encode(sb.toString(), StandardCharsets.UTF_8));
        cookie.setPath("/");
        cookie.setMaxAge(REMEMBER_SECONDS);
        cookie.setHttpOnly(true);
        response.addCookie(cookie);
    }

    /** 取消“记住账号”：直接删除 Cookie */
    private void clearRememberedCookie(HttpServletResponse response) {
        Cookie cookie = new Cookie(COOKIE_ACCOUNTS, "");
        cookie.setPath("/");
        cookie.setMaxAge(0);
        response.addCookie(cookie);
    }

    private String encode(String v) {
        try {
            return URLEncoder.encode(v == null ? "" : v, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    private String safeDecode(String v) {
        try {
            return URLDecoder.decode(v, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return v;
        }
    }

    private LocalDateTime fromMillis(String millis) {
        try {
            return LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(Long.parseLong(millis)),
                    java.time.ZoneId.systemDefault());
        } catch (Exception e) {
            return null;
        }
    }

    @GetMapping("/register")
    public String registerPage(Model model) {
        // 性别单选项：只给“男 / 女”，允许不选（存 UNKNOWN）
        model.addAttribute("genderOptions", List.of(com.campus.order.common.Gender.MALE,
                com.campus.order.common.Gender.FEMALE));
        return "register";
    }

    @PostMapping("/register")
    public String register(@RequestParam String username,
                           @RequestParam String password,
                           @RequestParam String password2,
                           @RequestParam(required = false) String nickname,
                           @RequestParam(required = false) String phone,
                           @RequestParam(required = false) String studentNo,
                           @RequestParam(required = false) String college,
                           @RequestParam(required = false) String userType,
                           @RequestParam(required = false) String gender,
                           @RequestParam(required = false) MultipartFile avatar,
                           Model model) {
        // 校验失败回显时保留用户已填的文本字段
        model.addAttribute("username", username);
        model.addAttribute("nickname", nickname);
        model.addAttribute("phone", phone);
        model.addAttribute("studentNo", studentNo);
        model.addAttribute("college", college);
        model.addAttribute("userType", userType);
        model.addAttribute("gender", gender);
        model.addAttribute("genderOptions", List.of(com.campus.order.common.Gender.MALE,
                com.campus.order.common.Gender.FEMALE));
        if (!password.equals(password2)) {
            model.addAttribute("err", "两次输入的密码不一致");
            return "register";
        }
        // 身份（接单者 / 发布者）必须选择，传错值按未选择处理
        UserType type = UserType.parse(userType);
        if (type == null) {
            model.addAttribute("err", "请选择身份：接单者或发布者");
            return "register";
        }
        try {
            // 头像选填：上传成功后拿到 /uploads/xxx 路径
            String avatarUrl = (avatar != null && !avatar.isEmpty()) ? uploadService.save(avatar) : null;
            userService.register(username, password, nickname, phone, studentNo, college, avatarUrl, type,
                    com.campus.order.common.Gender.parse(gender));
            model.addAttribute("msg", "注册成功，请登录；首次使用请先完成实名认证");
            return "login";
        } catch (BizException e) {
            model.addAttribute("err", e.getMessage());
            return "register";
        }
    }

    @PostMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/";
    }
}
