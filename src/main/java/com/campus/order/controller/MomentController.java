package com.campus.order.controller;

import com.campus.order.common.BizException;
import com.campus.order.common.PageUtil;
import com.campus.order.common.Role;
import com.campus.order.config.LoginInterceptor;
import com.campus.order.entity.Moment;
import com.campus.order.entity.User;
import com.campus.order.repository.MomentRepository;
import com.campus.order.repository.UserRepository;
import com.campus.order.service.MomentService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 随手拍（类朋友圈）：发布者、接单者发照片 + 配文，其他人点赞、评论互动。
 */
@Controller
@RequiredArgsConstructor
public class MomentController {

    private final MomentService momentService;
    private final MomentRepository momentRepository;
    private final UserRepository userRepository;

    private User current(HttpSession session) {
        Object uid = session.getAttribute(LoginInterceptor.SESSION_UID);
        return uid == null ? null : userRepository.findById((Long) uid).orElse(null);
    }

    /** 信息流首页 */
    @GetMapping("/moments")
    public String page(@RequestParam(defaultValue = "0") int page, Model model, HttpSession session) {
        User me = current(session);
        if (me == null) {
            return "redirect:/login?redirect=/moments";
        }
        Page<Moment> result = momentService.feed(page, 10);
        List<Map<String, Object>> cards = new ArrayList<>();
        for (Moment m : result.getContent()) {
            Map<String, Object> card = new LinkedHashMap<>();
            card.put("moment", m);
            card.put("images", m.getImages());
            card.put("liked", momentService.likedBy(m.getId(), me.getId()));
            card.put("likeCount", momentService.likeCount(m.getId()));
            card.put("comments", momentService.comments(m.getId()));
            card.put("commentCount", momentService.commentCount(m.getId()));
            card.put("mine", m.getAuthor() != null && me.getId().equals(m.getAuthor().getId()));
            card.put("canDelete", (m.getAuthor() != null && me.getId().equals(m.getAuthor().getId()))
                    || me.getRole() == Role.ADMIN);
            cards.add(card);
        }
        model.addAttribute("me", me);
        model.addAttribute("cards", cards);
        model.addAttribute("page", result);
        model.addAttribute("pages", PageUtil.numbers(result));
        return "moments";
    }

    /** 发布一条随手拍 */
    @PostMapping("/moments")
    public String publish(@RequestParam(required = false) String content,
                          @RequestParam(required = false) List<MultipartFile> images,
                          HttpSession session,
                          RedirectAttributes ra) {
        User me = current(session);
        if (me == null) {
            return "redirect:/login?redirect=/moments";
        }
        try {
            momentService.publish(me, content, images);
            ra.addFlashAttribute("msg", "发布成功，快去看看大家的互动吧");
        } catch (BizException e) {
            ra.addFlashAttribute("err", e.getMessage());
        }
        return "redirect:/moments";
    }

    /** 点赞 / 取消点赞 */
    @PostMapping("/moments/{id}/like")
    public String like(@PathVariable Long id, HttpSession session, RedirectAttributes ra) {
        User me = current(session);
        if (me == null) {
            return "redirect:/login?redirect=/moments";
        }
        Moment m = momentRepository.findById(id).orElse(null);
        if (m == null) {
            ra.addFlashAttribute("err", "这条随手拍已经被删除了");
        } else {
            momentService.toggleLike(me, m);
        }
        return "redirect:/moments?page=0#m" + id;
    }

    /** 评论 */
    @PostMapping("/moments/{id}/comment")
    public String comment(@PathVariable Long id,
                          @RequestParam String content,
                          HttpSession session,
                          RedirectAttributes ra) {
        User me = current(session);
        if (me == null) {
            return "redirect:/login?redirect=/moments";
        }
        Moment m = momentRepository.findById(id).orElse(null);
        if (m == null) {
            ra.addFlashAttribute("err", "这条随手拍已经被删除了");
            return "redirect:/moments";
        }
        try {
            momentService.comment(me, m, content);
        } catch (BizException e) {
            ra.addFlashAttribute("err", e.getMessage());
        }
        return "redirect:/moments#m" + id;
    }

    /** 删除（作者本人或管理员） */
    @PostMapping("/moments/{id}/delete")
    public String delete(@PathVariable Long id, HttpSession session, RedirectAttributes ra) {
        User me = current(session);
        if (me == null) {
            return "redirect:/login?redirect=/moments";
        }
        Moment m = momentRepository.findById(id).orElse(null);
        if (m == null) {
            return "redirect:/moments";
        }
        try {
            momentService.remove(me, m);
            ra.addFlashAttribute("msg", "已删除");
        } catch (BizException e) {
            ra.addFlashAttribute("err", e.getMessage());
        }
        return "redirect:/moments";
    }
}
