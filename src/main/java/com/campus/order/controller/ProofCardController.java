package com.campus.order.controller;

import com.campus.order.config.LoginInterceptor;
import com.campus.order.entity.RealNameAuth;
import com.campus.order.entity.User;
import com.campus.order.repository.RealNameAuthRepository;
import com.campus.order.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * 演示用「学生身份证明」卡片：根据认证记录实时生成 SVG。
 * 卡面上的姓名 / 学号 / 院系永远跟随提交认证的本人，不再所有人共用一张写死“罗锦涛”的图。
 */
@Controller
@RequiredArgsConstructor
public class ProofCardController {

    private final RealNameAuthRepository authRepository;
    private final UserRepository userRepository;

    @GetMapping("/proof/student-card/{id}.svg")
    public ResponseEntity<String> studentCard(@PathVariable Long id, HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Long uid = session == null ? null : (Long) session.getAttribute(LoginInterceptor.SESSION_UID);
        if (uid == null) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        RealNameAuth auth = authRepository.findById(id).orElse(null);
        if (auth == null) {
            return ResponseEntity.notFound().build();
        }
        User viewer = userRepository.findById(uid).orElse(null);
        boolean isOwner = auth.getUser() != null && auth.getUser().getId().equals(uid);
        boolean isAdmin = LoginInterceptor.isAdmin(viewer);
        if (!isOwner && !isAdmin) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        String svg = build(auth);
        return ResponseEntity.ok()
                .contentType(new MediaType("image", "svg+xml", StandardCharsets.UTF_8))
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .body(svg);
    }

    private String build(RealNameAuth a) {
        String name = text(a.getRealName());
        String no = text(a.getStudentNo());
        String college = text(a.getCollege());
        String avatar = a.getUser() == null ? null : a.getUser().getAvatar();
        if (avatar != null && avatar.startsWith("/avatars/")) {
            // 内联成 data URI：SVG 以 <img> 方式加载时也能显示本人头像
            String data = inlineImage(avatar);
            if (data != null) {
                avatar = data;
            }
        }

        String photo = avatar == null || avatar.isBlank()
                ? "<circle cx=\"118\" cy=\"200\" r=\"52\" fill=\"#dbe6ff\" stroke=\"#a9c1f0\" stroke-width=\"2\"/>"
                  + "<text x=\"118\" y=\"212\" fill=\"#7b93c9\" font-size=\"26\" text-anchor=\"middle\""
                  + " font-family=\"Microsoft YaHei, sans-serif\">照片</text>"
                : "<defs><clipPath id=\"ava\"><circle cx=\"118\" cy=\"200\" r=\"52\"/></clipPath></defs>"
                  + "<image href=\"" + esc(avatar) + "\" x=\"66\" y=\"148\" width=\"104\" height=\"104\""
                  + " preserveAspectRatio=\"xMidYMid slice\" clip-path=\"url(#ava)\"/>"
                  + "<circle cx=\"118\" cy=\"200\" r=\"52\" fill=\"none\" stroke=\"#a9c1f0\" stroke-width=\"2\"/>";

        return """
                <svg xmlns="http://www.w3.org/2000/svg" width="640" height="400" viewBox="0 0 640 400">
                  <defs>
                    <linearGradient id="bg" x1="0" y1="0" x2="1" y2="1">
                      <stop offset="0" stop-color="#eef4ff"/>
                      <stop offset="1" stop-color="#dfe9ff"/>
                    </linearGradient>
                  </defs>
                  <rect width="640" height="400" fill="url(#bg)"/>
                  <rect x="24" y="24" width="592" height="352" rx="14" fill="#ffffff" stroke="#c9d8f5" stroke-width="2"/>
                  <rect x="24" y="24" width="592" height="64" rx="14" fill="#2b6cf6"/>
                  <rect x="24" y="60" width="592" height="28" fill="#2b6cf6"/>
                  <text x="48" y="66" fill="#ffffff" font-size="23" font-family="Microsoft YaHei, sans-serif" font-weight="bold">校园接单平台 · 学生身份证明</text>
                  %s
                  <text x="200" y="150" fill="#1f2a44" font-size="21" font-family="Microsoft YaHei, sans-serif">姓　　名：%s</text>
                  <text x="200" y="192" fill="#1f2a44" font-size="21" font-family="Microsoft YaHei, sans-serif">学　　号：%s</text>
                  <text x="200" y="234" fill="#1f2a44" font-size="21" font-family="Microsoft YaHei, sans-serif">院　　系：%s</text>
                  <text x="200" y="276" fill="#1f2a44" font-size="21" font-family="Microsoft YaHei, sans-serif">证件状态：已注册在籍</text>
                  <text x="48" y="348" fill="#8a94a6" font-size="14" font-family="Microsoft YaHei, sans-serif">本图为系统按本人认证信息生成的演示卡面，真实学生证照片由用户上传，仅管理员可见。</text>
                </svg>
                """.formatted(photo, esc(name), esc(no), esc(college));
    }

    /** 把 classpath:static 下的头像读成 data URI；读不到就返回 null，回退成文字占位 */
    private String inlineImage(String path) {
        try {
            Resource res = new ClassPathResource("static" + path);
            if (!res.exists()) {
                return null;
            }
            byte[] bytes = res.getInputStream().readAllBytes();
            String mime = path.toLowerCase().endsWith(".png") ? "image/png" : "image/jpeg";
            return "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(bytes);
        } catch (Exception e) {
            return null;
        }
    }

    private String text(String v) {
        return v == null || v.isBlank() ? "—" : v;
    }

    private String esc(String v) {
        return v == null ? "" : v.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }
}
