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
 * 闲置集市的商品聊天频道。
 * 每个商品一个频道，接单者 / 发布者 / 管理员 / 超级管理员都能进频道说话，
 * 演示环境用内存存储，同一进程内所有角色看到的是同一份聊天记录。
 */
@Service
public class MarketChatService {

    private static final int MAX_PER_CHANNEL = 60;
    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");

    private final Map<String, List<Map<String, Object>>> store = new ConcurrentHashMap<>();

    public MarketChatService() {
        seed("g-01",
                msg(0L, "罗锦涛", "发布者", "chip-green", "罗", "书还在的，上下册都有，习题册也送。", "14:22"),
                msg(0L, "李哲", "接单者", "chip-orange", "李", "同学，笔记多吗？我要给大一的弟弟用。", "14:31"),
                msg(0L, "罗锦涛", "发布者", "chip-green", "罗", "重点都标了，照片就是实拍，不糊。", "14:33"));
        seed("g-02",
                msg(0L, "李哲", "发布者", "chip-green", "李", "车可以骑，刹车昨天刚调过。", "11:12"),
                msg(0L, "周子航", "接单者", "chip-orange", "周", "能约今晚在南门车棚看车吗？", "11:20"),
                msg(0L, "系统管理员", "管理员", "chip-blue", "系", "提醒：面对面交易，建议校内公共区域当面付款。", "11:24"));
        seed("g-03",
                msg(0L, "周子航", "发布者", "chip-orange", "周", "耳机只试听过两次，发票在。", "昨天 20:45"),
                msg(0L, "陈晨", "接单者", "chip-orange", "陈", "支持连两台手机吗？", "昨天 21:02"));
        seed("g-04",
                msg(0L, "王雨", "发布者", "chip-green", "王", "还是塑封状态，真题一套不拆卖。", "昨天 16:20"));
        seed("g-05",
                msg(0L, "杨思远", "发布者", "chip-green", "杨", "冰箱要自提，六楼没有电梯，能接受再聊。", "12-10 18:40"),
                msg(0L, "超级管理员", "超级管理员", "chip-purple", "超", "该商品已被 2 人收藏，交易请保留聊天记录。", "12-10 19:05"));
        seed("g-06",
                msg(0L, "陈晨", "发布者", "chip-green", "陈", "台灯三档调光，灯管换过新的。", "12-10 09:30"),
                msg(0L, "赵一鸣", "接单者", "chip-orange", "赵", "今晚二食堂门口可以当面看灯吗？", "12-10 10:12"));
    }

    public List<Map<String, Object>> list(String channelId) {
        return store.getOrDefault(channelId, List.of());
    }

    public void add(String channelId, User user, String text) {
        List<Map<String, Object>> list = store.computeIfAbsent(channelId, k -> new ArrayList<>());
        String clean = text == null ? "" : text.trim();
        if (clean.length() > 120) {
            clean = clean.substring(0, 120);
        }
        list.add(msg(user.getId(), user.getDisplayName(), user.getIdentityLabel(), user.getIdentityColor(),
                user.getAvatarText(), clean, LocalTime.now().format(HM)));
        while (list.size() > MAX_PER_CHANNEL) {
            list.remove(0);
        }
    }

    private void seed(String channelId, Map<String, Object>... messages) {
        store.put(channelId, new ArrayList<>(List.of(messages)));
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
