package com.campus.order.controller;

import com.campus.order.config.LoginInterceptor;
import com.campus.order.entity.User;
import com.campus.order.repository.UserRepository;
import com.campus.order.service.ClubChatService;
import com.campus.order.service.LostFoundChatService;
import com.campus.order.service.MarketChatService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 导航上的三个校园平台入口：闲置集市 / 社团活动 / 失物招领。
 * 失物招领的卡片带实拍照片，并挂一个四类角色共享的留言板。
 */
@Controller
@RequiredArgsConstructor
public class PlatformController {

    private final LostFoundChatService lostFoundChatService;
    private final ClubChatService clubChatService;
    private final MarketChatService marketChatService;
    private final UserRepository userRepository;

    private static Map<String, Object> row(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            m.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return m;
    }

    @GetMapping("/market")
    public String market(Model model) {
        List<Map<String, Object>> goods = goods();
        for (Map<String, Object> g : goods) {
            g.put("chatCount", marketChatService.list(String.valueOf(g.get("id"))).size());
        }
        model.addAttribute("goods", goods);
        return "market";
    }

    /** 闲置集市的商品（集市卡片与聊天频道共用同一份数据） */
    private List<Map<String, Object>> goods() {
        return new ArrayList<>(List.of(
                row("id", "g-01", "photo", "/images/market/mc-math.jpg", "icon", "📚", "tag", "在售", "cond", "9 成新",
                        "title", "高等数学（第七版）上下册",
                        "desc", "笔记齐全、无缺页，期末刚用完，送配套习题册。",
                        "price", "18.00", "seller", "罗锦涛", "place", "图书馆门口", "time", "今天 14:20"),
                row("id", "g-02", "photo", "/images/market/mc-bike.jpg", "icon", "🚲", "tag", "在售", "cond", "8 成新",
                        "title", "26 寸通勤自行车",
                        "desc", "链条刚上过油，刹车灵敏，送车锁和打气筒。",
                        "price", "260.00", "seller", "李哲", "place", "南门车棚", "time", "今天 11:05"),
                row("id", "g-03", "photo", "/images/market/mc-buds.jpg", "icon", "🎧", "tag", "在售", "cond", "95 新",
                        "title", "无线蓝牙耳机（带充电仓）",
                        "desc", "买重了，只拆封试听两次，配件发票都在。",
                        "price", "85.00", "seller", "周子航", "place", "8 栋楼下", "time", "昨天 20:40"),
                row("id", "g-04", "photo", "/images/market/mc-book.jpg", "icon", "📖", "tag", "在售", "cond", "全新",
                        "title", "考研英语真题（2015—2025）",
                        "desc", "塑封未拆，多买了一套，原价出。",
                        "price", "25.00", "seller", "王雨", "place", "3 栋 208", "time", "昨天 16:12"),
                row("id", "g-05", "photo", "/images/market/mc-fridge.jpg", "icon", "🧊", "tag", "已预定", "cond", "7 成新",
                        "title", "宿舍小冰箱 桌面款",
                        "desc", "制冷正常、声音很小，毕业清仓，需自提。",
                        "price", "150.00", "seller", "杨思远", "place", "6 栋 501", "time", "12-10 18:30"),
                row("id", "g-06", "photo", "/images/market/mc-lamp.jpg", "icon", "💡", "tag", "在售", "cond", "9 成新",
                        "title", "护眼台灯（三档调光）",
                        "desc", "宿舍换了大灯，闲置出，灯泡全新。",
                        "price", "20.00", "seller", "陈晨", "place", "二食堂门口", "time", "12-10 09:15")
        ));
    }

    /** 闲置集市聊天频道：左侧商品频道列表，右侧对话 */
    @GetMapping("/market/chat")
    public String marketChat(@RequestParam(required = false) String c,
                             Model model,
                             HttpSession session) {
        List<Map<String, Object>> channels = goods();
        String activeId = (c == null || c.isBlank()) ? String.valueOf(channels.get(0).get("id")) : c;
        Map<String, Object> active = channels.get(0);
        for (Map<String, Object> g : channels) {
            g.put("chatCount", marketChatService.list(String.valueOf(g.get("id"))).size());
            if (String.valueOf(g.get("id")).equals(activeId)) {
                active = g;
            }
        }
        Object uid = session.getAttribute(LoginInterceptor.SESSION_UID);
        model.addAttribute("channels", channels);
        model.addAttribute("active", active);
        model.addAttribute("activeId", activeId);
        model.addAttribute("messages", marketChatService.list(activeId));
        model.addAttribute("myUid", uid == null ? -1L : uid);
        return "market-chat";
    }

    /** 在商品频道里发消息 */
    @PostMapping("/market/chat/{id}/send")
    public String sendMarketChat(@PathVariable("id") String id,
                                 @RequestParam("text") String text,
                                 HttpSession session,
                                 RedirectAttributes ra) {
        Object uid = session.getAttribute(LoginInterceptor.SESSION_UID);
        User user = uid == null ? null : userRepository.findById((Long) uid).orElse(null);
        if (user == null) {
            return "redirect:/login";
        }
        if (text != null && !text.trim().isEmpty()) {
            marketChatService.add(id, user, text);
        }
        return "redirect:/market/chat?c=" + id + "#bottom";
    }

    @GetMapping("/clubs")
    public String clubs(Model model) {
        List<Map<String, Object>> clubs = clubs();
        for (Map<String, Object> c : clubs) {
            c.put("talkCount", clubChatService.list(String.valueOf(c.get("id"))).size());
        }
        model.addAttribute("clubs", clubs);
        return "clubs";
    }

    /** 社团活动数据（列表页与讨论区共用） */
    private List<Map<String, Object>> clubs() {
        return new ArrayList<>(List.of(
                row("id", "c-01", "photo", "/images/clubs/cl-anime.jpg", "video", "/videos/club-anime.mp4", "icon", "🎨", "status", "报名中", "tone", "chip-green",
                        "name", "动漫社 2026 春季招新",
                        "host", "动漫社 · 社长 王雨",
                        "time", "周五 19:00", "place", "学生活动中心 302",
                        "desc", "现场有手绘墙、cos 试装和抽奖，零基础也欢迎，扫码进群即可。"),
                row("id", "c-02", "photo", "/images/clubs/cl-basket.jpg", "video", "/videos/club-basket.mp4", "icon", "🏀", "status", "报名中", "tone", "chip-green",
                        "name", "院际篮球友谊赛（3v3）",
                        "host", "篮球社 · 体育部",
                        "time", "周六 15:00", "place", "东区篮球场",
                        "desc", "每队 3—4 人，可跨班组队，冠军队有奖品和证书。"),
                row("id", "c-03", "photo", "/images/clubs/cl-photo.jpg", "video", "/videos/club-photo.mp4", "icon", "📷", "status", "进行中", "tone", "chip-blue",
                        "name", "秋日校园摄影展征稿",
                        "host", "摄影社",
                        "time", "截止 12-20", "place", "线上投稿 + 图书馆一层展出",
                        "desc", "主题「光落在校园里」，每人限投 3 张，手机作品同样可以参评。"),
                row("id", "c-04", "photo", "/images/clubs/cl-volunteer.jpg", "video", "/videos/club-volunteer.mp4", "icon", "🤝", "status", "报名中", "tone", "chip-green",
                        "name", "社区志愿服务日",
                        "host", "青年志愿者协会",
                        "time", "周日 09:00", "place", "校门口集合 · 幸福社区",
                        "desc", "陪伴老人、整理图书角，计 4 小时志愿时长，统一发车。"),
                row("id", "c-05", "photo", "/images/clubs/cl-guitar.jpg", "video", "/videos/club-guitar.mp4", "icon", "🎸", "status", "即将开始", "tone", "chip-orange",
                        "name", "吉他社零基础体验课",
                        "host", "吉他社",
                        "time", "周四 18:30", "place", "艺术楼 B105",
                        "desc", "社里提供 10 把琴，先到先得；一节课能弹会一首完整的歌。")
        ));
    }

    /** 单个社团活动的讨论区 */
    @GetMapping("/clubs/{id}/discuss")
    public String clubDiscuss(@PathVariable("id") String id, Model model, HttpSession session) {
        List<Map<String, Object>> clubs = clubs();
        Map<String, Object> active = null;
        for (Map<String, Object> c : clubs) {
            c.put("talkCount", clubChatService.list(String.valueOf(c.get("id"))).size());
            if (String.valueOf(c.get("id")).equals(id)) {
                active = c;
            }
        }
        if (active == null) {
            return "redirect:/clubs";
        }
        Object uid = session.getAttribute(LoginInterceptor.SESSION_UID);
        model.addAttribute("clubs", clubs);
        model.addAttribute("active", active);
        model.addAttribute("activeId", id);
        model.addAttribute("messages", clubChatService.list(id));
        model.addAttribute("myUid", uid == null ? -1L : uid);
        return "club-discuss";
    }

    /** 在社团活动讨论区发消息 */
    @PostMapping("/clubs/{id}/discuss/send")
    public String sendClubDiscuss(@PathVariable("id") String id,
                                  @RequestParam("text") String text,
                                  HttpSession session) {
        Object uid = session.getAttribute(LoginInterceptor.SESSION_UID);
        User user = uid == null ? null : userRepository.findById((Long) uid).orElse(null);
        if (user == null) {
            return "redirect:/login";
        }
        if (text != null && !text.trim().isEmpty()) {
            clubChatService.add(id, user, text);
        }
        return "redirect:/clubs/" + id + "/discuss#bottom";
    }


    @GetMapping("/lostfound")
    public String lostfound(Model model) {
        String campus = "昆明嵩明县滇池学院";
        List<Map<String, Object>> items = new ArrayList<>(List.of(
                row("id", "lf-01", "photo", "/images/lost/lf-bag.jpg", "icon", "👜",
                        "kind", "寻物", "title", "黑色斜挎包（内有钱包）",
                        "desc", "在图书馆三楼靠窗座位落下，包里有校园卡和钥匙，捡到请务必联系我。",
                        "place", campus + " · 图书馆三楼", "date", "2026-12-11", "hot", true, "ago", "今天"),
                row("id", "lf-02", "photo", "/images/lost/lf-idcard.jpg", "icon", "🪪",
                        "kind", "拾获", "title", "身份证（尾号 4821）",
                        "desc", "在体育馆门口台阶上捡到，已塑封保存，凭姓名后两位核对领取。",
                        "place", campus + " · 体育馆门口", "date", "2026-12-10", "hot", true, "ago", "1 天前"),
                row("id", "lf-03", "photo", "/images/lost/lf-umbrella.jpg", "icon", "☂️",
                        "kind", "寻物", "title", "黑色长柄雨伞",
                        "desc", "上周下雨落在教学楼 A 座 201，伞柄刻了一个「哲」字。",
                        "place", campus + " · 教学楼 A201", "date", "2026-12-08", "hot", true, "ago", "3 天前"),
                row("id", "lf-04", "photo", "/images/lost/lf-airpods.jpg", "icon", "🎧",
                        "kind", "拾获", "title", "AirPods 左耳 + 充电仓",
                        "desc", "操场看台第三排捡到，能正常配对，已消毒，描述刻字即可领取。",
                        "place", campus + " · 操场看台", "date", "2026-12-07", "hot", true, "ago", "4 天前"),
                row("id", "lf-05", "photo", "/images/lost/lf-keys.jpg", "icon", "🔑",
                        "kind", "拾获", "title", "钥匙串（挂小熊挂件）",
                        "desc", "三把钥匙加一个门禁扣，在二食堂一楼取餐口捡到，已交服务台。",
                        "place", campus + " · 二食堂一楼", "date", "2026-12-05", "hot", false, "ago", ""),
                row("id", "lf-06", "photo", "/images/lost/lf-tote.jpg", "icon", "👜",
                        "kind", "寻物", "title", "米色帆布包（内有实验报告）",
                        "desc", "包里有蓝色实验报告册和一支黑色钢笔，对我很重要，麻烦捡到的同学联系。",
                        "place", campus + " · 实验楼 B 座", "date", "2026-12-03", "hot", false, "ago", ""),
                row("id", "lf-07", "photo", "/images/lost/lf-backpack.jpg", "icon", "🎒",
                        "kind", "寻物", "title", "灰色双肩包（电脑包）",
                        "desc", "在 6 栋楼下长椅旁丢失，包内有充电器和 U 盘，U 盘资料很重要。",
                        "place", campus + " · 6 栋楼下", "date", "2026-11-30", "hot", false, "ago", ""),
                row("id", "lf-08", "photo", "/images/lost/lf-band.jpg", "icon", "⌚",
                        "kind", "拾获", "title", "小米手环 8（粉色表带）",
                        "desc", "在田径场跑道边捡到，屏幕有轻微划痕，可解锁后确认归属。",
                        "place", campus + " · 田径场", "date", "2026-11-27", "hot", false, "ago", ""),
                row("id", "lf-09", "photo", "/images/lost/lf-powerbank.jpg", "icon", "📱",
                        "kind", "拾获", "title", "充电宝（白色 10000mAh）",
                        "desc", "教三 301 后排桌上遗留，已放在宿管处，凭外观描述认领。",
                        "place", campus + " · 教三 301", "date", "2026-11-24", "hot", false, "ago", ""),
                row("id", "lf-10", "photo", "/images/lost/lf-scarf.jpg", "icon", "🧣",
                        "kind", "寻物", "title", "米白色围巾",
                        "desc", "晚自习后在图书馆一层大厅丢失，羊毛材质，边角有个小刺绣。",
                        "place", campus + " · 图书馆一层", "date", "2026-11-20", "hot", false, "ago", ""),
                row("id", "lf-11", "photo", "/images/lost/lf-card.jpg", "icon", "🪪",
                        "kind", "拾获", "title", "校园一卡通（尾号 3721）",
                        "desc", "在食堂二楼餐盘回收处捡到，卡面有贴纸，已交前台登记。",
                        "place", campus + " · 二食堂二楼", "date", "2026-11-15", "hot", false, "ago", ""),
                row("id", "lf-12", "photo", "/images/lost/lf-corgi.jpg", "icon", "🐾",
                        "kind", "寻物", "title", "走失的小狗（柯基）",
                        "desc", "黄白柯基，脖子上有蓝色项圈，11 号下午在宿舍区走失，见到请联系。",
                        "place", campus + " · 宿舍区", "date", "2026-11-11", "hot", false, "ago", "")
        ));
        for (Map<String, Object> item : items) {
            item.put("messages", lostFoundChatService.list(String.valueOf(item.get("id"))));
        }
        model.addAttribute("campus", campus);
        model.addAttribute("items", items);
        return "lostfound";
    }

    /** 失物卡片下发留言：四个角色（接单者 / 发布者 / 管理员 / 超级管理员）共用 */
    @PostMapping("/lostfound/{id}/message")
    public String postLostFoundMessage(@PathVariable("id") String id,
                                       @RequestParam("text") String text,
                                       HttpSession session,
                                       RedirectAttributes ra) {
        Object uid = session.getAttribute(LoginInterceptor.SESSION_UID);
        User user = uid == null ? null : userRepository.findById((Long) uid).orElse(null);
        if (user == null) {
            ra.addAttribute("err", "请先登录再留言");
            return "redirect:/login";
        }
        if (text == null || text.trim().isEmpty()) {
            ra.addFlashAttribute("err", "留言内容不能为空");
            return "redirect:/lostfound#" + id;
        }
        lostFoundChatService.add(id, user, text);
        ra.addFlashAttribute("msg", "留言已发布，四类角色都能看到");
        return "redirect:/lostfound#" + id;
    }
}
