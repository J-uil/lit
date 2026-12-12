package com.campus.order.service;

import com.campus.order.entity.User;
import org.springframework.stereotype.Service;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 社团活动的讨论区。
 * 每个活动一个讨论频道，接单者 / 发布者 / 管理员 / 超级管理员都能看、都能发言，
 * 演示环境用内存存储，同一进程内所有角色看到的是同一份聊天记录。
 */
@Service
public class ClubChatService {

    private static final int MAX_PER_CLUB = 60;
    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");

    private final Map<String, List<Map<String, Object>>> store = new ConcurrentHashMap<>();

    public ClubChatService() {
        seed("c-01",
                msg(0L, "王雨", "发布者", "chip-green", "王", "招新摊位在活动中心 302，今晚七点开始，先到先领周边。", "10:12"),
                msg(0L, "陈晨", "接单者", "chip-orange", "陈", "完全没画过画也能来吗？想学手绘。", "10:30"),
                msg(0L, "王雨", "发布者", "chip-green", "王", "可以，现场有零基础体验区，画材社里出。", "10:33"));
        seed("c-02",
                msg(0L, "李哲", "发布者", "chip-green", "李", "3v3 友谊赛还差 2 队，可跨班组队，今晚截止报名。", "09:40"),
                msg(0L, "周子航", "接单者", "chip-orange", "周", "我们宿舍四个人，能拆成两队报吗？", "09:52"),
                msg(0L, "系统管理员", "管理员", "chip-blue", "系", "提醒：赛前热身 10 分钟，球衣穿深色或浅色统一一下即可。", "10:05"));
        seed("c-03",
                msg(0L, "赵一鸣", "接单者", "chip-orange", "赵", "手机拍的秋叶能投吗？", "昨天 20:18"),
                msg(0L, "王雨", "发布者", "chip-green", "王", "可以，手机作品单独评一个奖，每人限 3 张。", "昨天 20:26"));
        seed("c-04",
                msg(0L, "陈晨", "接单者", "chip-orange", "陈", "志愿时长怎么算？能开证明吗？", "12-10 19:02"),
                msg(0L, "超级管理员", "超级管理员", "chip-purple", "超", "4 小时统一录入系统，活动结束三天内可下载证明。", "12-10 19:15"));
        seed("c-05",
                msg(0L, "罗锦涛", "接单者", "chip-orange", "罗", "没有琴能去吗？想先感受一下。", "12-10 09:48"),
                msg(0L, "杨思远", "发布者", "chip-green", "杨", "社里备了 10 把琴，先到先得，也可以自带。", "12-10 09:55"));
    }

    public List<Map<String, Object>> list(String clubId) {
        return store.getOrDefault(clubId, List.of());
    }

    public void add(String clubId, User user, String text) {
        List<Map<String, Object>> list = store.computeIfAbsent(clubId, k -> new ArrayList<>());
        String clean = text == null ? "" : text.trim();
        if (clean.length() > 120) {
            clean = clean.substring(0, 120);
        }
        list.add(msg(user.getId(), user.getDisplayName(), user.getIdentityLabel(), user.getIdentityColor(),
                user.getAvatarText(), clean, LocalTime.now().format(HM)));
        while (list.size() > MAX_PER_CLUB) {
            list.remove(0);
        }
    }

    private void seed(String clubId, Map<String, Object>... messages) {
        store.put(clubId, new ArrayList<>(List.of(messages)));
    }

    private static Map<String, Object> msg(Long uid, String name, String roleLabel, String roleColor,
                                           String letter, String text, String time) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("uid", uid);
        m.put("name", name);
        m.put("roleLabel", roleLabel);
        m.put("roleColor", roleColor);
        m.put("letter", letter);
        m.put("text", text);
        m.put("time", time);
        return m;
    }
}
