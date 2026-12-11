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
 * 失物招领卡片下的留言板。
 * 演示项目用内存存储（进程内共享），所以接单者、发布者、管理员、超级管理员
 * 只要在同一个服务里登录，看到和发出的留言是同一份。
 */
@Service
public class LostFoundChatService {

    /** 每条失物最多保留的留言数，防止无限增长 */
    private static final int MAX_PER_ITEM = 40;
    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");

    private final Map<String, List<Map<String, Object>>> store = new ConcurrentHashMap<>();

    public LostFoundChatService() {
        seed("lf-01",
                msg("李哲", "接单者", "chip-orange", "李", "我上午也在三楼，看到你的包被前台收走了，去问问看。", "13:40"),
                msg("罗锦涛", "发布者", "chip-green", "罗", "谢谢！我刚给前台打了电话，确认在他们那儿。", "13:52"));
        seed("lf-02",
                msg("周子航", "接单者", "chip-orange", "周", "是不是尾号 4821？我同学今天在体育馆也捡到过一张。", "11:05"),
                msg("系统管理员", "管理员", "chip-blue", "系", "已登记在体育馆服务台，失主带学生证来核对即可。", "11:20"),
                msg("超级管理员", "超级管理员", "chip-purple", "超", "这条信息已置顶，两小时内没有认领会转入长期保管。", "11:26"));
        seed("lf-03",
                msg("王雨", "接单者", "chip-orange", "王", "伞柄刻的是「哲」字吧？我在 A 座值班室看到一把很像的。", "昨天 19:10"),
                msg("李哲", "发布者", "chip-green", "李", "对，就是我的！明天一早去值班室拿。", "昨天 19:24"));
        seed("lf-04",
                msg("陈晨", "接单者", "chip-orange", "陈", "充电仓在吗？我丢的只有一只左耳，说不定能配上。", "昨天 16:40"),
                msg("杨思远", "发布者", "chip-green", "杨", "仓和耳机都在，刻字我发你了，核对得上就行。", "昨天 16:58"));
        seed("lf-05",
                msg("系统管理员", "管理员", "chip-blue", "系", "已收到二食堂服务台移交，钥匙串现在在 1 号窗口。", "12-05 15:02"));
        seed("lf-06",
                msg("罗锦涛", "发布者", "chip-green", "罗", "包里有我的实验报告，急用，麻烦帮忙留意一下。", "12-03 17:31"),
                msg("赵一鸣", "接单者", "chip-orange", "赵", "实验楼 B 座保洁阿姨说收了一个包，明早 8 点后可以去问。", "12-03 21:08"));
        seed("lf-07",
                msg("李哲", "发布者", "chip-green", "李", "U 盘里有课程设计，找到必有重谢。", "11-30 20:15"));
        seed("lf-08",
                msg("王雨", "接单者", "chip-orange", "王", "表带是粉色的吧？田径场器材室今天交了一只上来。", "11-27 18:12"));
        seed("lf-09",
                msg("系统管理员", "管理员", "chip-blue", "系", "已放宿管处，认领时报一下外壳颜色和容量即可。", "11-24 10:40"));
        seed("lf-10",
                msg("周子航", "接单者", "chip-orange", "周", "我在一层大厅见过一条米白的围巾，被挂在失物架上了。", "11-20 22:03"));
        seed("lf-11",
                msg("赵一鸣", "接单者", "chip-orange", "赵", "尾号 3721 这张我见过，卡面贴着卡通贴纸，已交前台。", "11-15 12:45"));
        seed("lf-12",
                msg("李哲", "接单者", "chip-orange", "李", "刚才在 6 栋后面看到一只蓝项圈柯基，正在往操场方向跑。", "11-11 18:20"),
                msg("罗锦涛", "发布者", "chip-green", "罗", "谢谢！我马上过去找，麻烦帮我盯一下。", "11-11 18:26"));
    }

    /** 某条失物信息下的留言列表（按时间先后） */
    public List<Map<String, Object>> list(String itemId) {
        return store.getOrDefault(itemId, List.of());
    }

    /** 当前登录用户追加一条留言，四个角色共用 */
    public void add(String itemId, User user, String text) {
        List<Map<String, Object>> list = store.computeIfAbsent(itemId, k -> new ArrayList<>());
        String clean = text == null ? "" : text.trim();
        if (clean.length() > 60) {
            clean = clean.substring(0, 60);
        }
        list.add(msg(user.getDisplayName(), user.getIdentityLabel(), user.getIdentityColor(),
                user.getAvatarText(), clean, LocalTime.now().format(HM)));
        while (list.size() > MAX_PER_ITEM) {
            list.remove(0);
        }
    }

    private void seed(String itemId, Map<String, Object>... messages) {
        List<Map<String, Object>> list = new ArrayList<>(List.of(messages));
        store.put(itemId, list);
    }

    private static Map<String, Object> msg(String name, String roleLabel, String roleColor,
                                           String letter, String text, String time) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("roleLabel", roleLabel);
        m.put("roleColor", roleColor);
        m.put("letter", letter);
        m.put("text", text);
        m.put("time", time);
        return m;
    }
}
