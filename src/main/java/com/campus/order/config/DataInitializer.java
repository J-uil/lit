package com.campus.order.config;

import com.campus.order.common.AuthStatus;
import com.campus.order.common.FaceCheckStatus;
import com.campus.order.common.Gender;
import com.campus.order.common.OrderAction;
import com.campus.order.common.OrderStatus;
import com.campus.order.common.ReportStatus;
import com.campus.order.common.Role;
import com.campus.order.common.SupportStatus;
import com.campus.order.common.UserStatus;
import com.campus.order.common.UserType;
import com.campus.order.common.ViolationType;
import com.campus.order.entity.*;
import com.campus.order.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

/**
 * 演示数据初始化：首次启动（数据库为空）时自动写入管理员、分类、示例用户与示例订单，
 * 这样启动后不需要手工造数据，直接能看到完整效果。
 * 如果数据库里已经有用户，则不会重复写入。
 */
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final OrderRepository orderRepository;
    private final OrderLogRepository logRepository;
    private final BrowseHistoryRepository browseRepository;
    private final RealNameAuthRepository authRepository;
    private final AnnouncementRepository announcementRepository;
    private final ReportRepository reportRepository;
    private final ViolationRepository violationRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final SupportConversationRepository supportConversationRepository;
    private final SupportMessageRepository supportMessageRepository;
    private final FriendshipRepository friendshipRepository;
    private final PrivateMessageRepository privateMessageRepository;
    private final PasswordEncoder passwordEncoder;

    private int seq = 0;

    @Override
    public void run(String... args) {
        if (userRepository.count() > 0) {
            ensureSuperAdmin();   // 老库也要补一个超级管理员账号
            ensureNamedSuperAdmin("whh123", "12345678", "超管 whh");  // 指定超级管理员
            ensureAvatars();      // 老库账号也要补头像
            refreshDemoCards();   // 老库的示例学生证改为按本人信息生成
            ensureDemoFriends();  // 老库也补几条好友与私聊示例
            normalizeStudentNos(); // 老库的 8 位学号统一补成 11 位
            ensureDemoTakers();   // 老库也补 4 个接单者演示账号
            refreshCategories();  // 老库分类同步为贴近校园真实行情的描述与参考价
            return; // 已有数据，不再初始化
        }

        /* ---------- 1. 服务分类（价格贴近校内真实行情） ---------- */
        Category take = category("TAKE", "代拿", "📦", "快递、外卖、文件代取（菜鸟驿站 / 丰巢 / 西门）", 5, "¥3-8/件");
        Category run = category("RUN", "代跑腿", "🏃", "食堂带饭、买奶茶、打印送件、校内跑腿", 8, "¥5-12/单");
        Category write = category("WRITE", "代写", "✍️", "策划书、PPT、简历、排版（禁代考代写论文）", 30, "¥30-150/份");
        Category other = category("OTHER", "代处理", "🛠", "代办手续、排队、搬东西、装系统修电脑", 12, "¥10-30/次");

        /* ---------- 2. 用户 ---------- */
        User admin = user("admin", "admin123", "平台管理员", Role.ADMIN, true, 100, Gender.UNKNOWN);
        User s1 = user("student01", "123456", "罗锦涛", Role.STUDENT, true, 100, Gender.MALE);
        User s2 = user("student02", "123456", "李哲", Role.STUDENT, true, 95, Gender.MALE);
        User s3 = user("student03", "123456", "王雨", Role.STUDENT, false, 100, Gender.FEMALE);
        User s4 = user("student04", "123456", "陈晨", Role.STUDENT, true, 90, Gender.FEMALE);

        /* ---------- 3. 实名认证记录 ---------- */
        auth(s1, "罗锦涛", "530321200403121234", "20230101101", "计算机学院", AuthStatus.APPROVED);
        auth(s2, "李哲", "530102200301051236", "20230215102", "机械工程学院", AuthStatus.APPROVED);
        auth(s4, "陈晨", "530111200212230018", "20220308104", "外国语学院", AuthStatus.APPROVED);
        // 待审核：用于演示后台“实名认证审核”
        auth(s3, "王雨", "530125200405200026", "20230412103", "经济管理学院", AuthStatus.PENDING);

        /* ---------- 3.1 四位接单者演示账号（资料齐全、均已实名） ---------- */
        ensureDemoTakers();

        /* ---------- 4. 示例订单 ---------- */
        LocalDateTime now = LocalDateTime.now();

        // 待接单
        ServiceOrder o1 = order("帮拿菜鸟驿站快递到 2 栋 301", "有两个中通快递，取件码 8-3-2，麻烦送到宿舍楼下并打电话。",
                take, s1, null, 5, now.plusHours(3), OrderStatus.PENDING);
        log(o1, s1, OrderAction.CREATE, "罗锦涛 发布了「帮拿菜鸟驿站快递到 2 栋 301」，等待接单", now.minusMinutes(25));

        ServiceOrder o2 = order("代跑腿：一食堂二楼麻辣香锅", "中午 12 点前帮我打一份麻辣香锅（微辣，加宽粉），送到 5 栋楼下。",
                run, s2, null, 8, now.plusHours(2), OrderStatus.PENDING);
        log(o2, s2, OrderAction.CREATE, "李哲 发布了「代跑腿：一食堂二楼麻辣香锅」，等待接单", now.minusMinutes(40));

        ServiceOrder o3 = order("帮忙排队办校园卡补办", "校园卡丢了，需要去行政楼 2 楼排队办理，材料我已经准备好放在门卫。",
                other, s3, null, 15, now.plusHours(6), OrderStatus.PENDING);
        log(o3, s3, OrderAction.CREATE, "王雨 发布了「帮忙排队办校园卡补办」，等待接单", now.minusMinutes(12));

        ServiceOrder o4 = order("打印并装订实验报告（3 份）", "文件已发邮箱，需要彩色打印 3 份并装订，晚上 7 点前送到实验室 A305。",
                take, s1, null, 6, now.plusHours(5), OrderStatus.PENDING);
        log(o4, s1, OrderAction.CREATE, "罗锦涛 发布了「打印并装订实验报告（3 份）」，等待接单", now.minusMinutes(8));

        // 已接单
        ServiceOrder o5 = order("代写社团活动策划书初稿", "需要一份校园音乐节活动策划书，约 1500 字，含流程和预算表，明天中午前给我初稿。",
                write, s2, s4, 30, now.plusDays(1), OrderStatus.ACCEPTED);
        log(o5, s2, OrderAction.CREATE, "李哲 发布了「代写社团活动策划书初稿」，等待接单", now.minusHours(3));
        log(o5, s4, OrderAction.ACCEPT, "陈晨 接单（信用分 90），订单已锁定给他", now.minusHours(2).minusMinutes(20));

        // 进行中
        ServiceOrder o6 = order("去教务处代交纸质材料", "需要把 3 份盖章材料交到教务处 402，回执拍照发我。",
                other, s3, s2, 10, now.plusDays(1), OrderStatus.IN_PROGRESS);
        log(o6, s3, OrderAction.CREATE, "王雨 发布了「去教务处代交纸质材料」，等待接单", now.minusHours(5));
        log(o6, s2, OrderAction.ACCEPT, "李哲 接单（信用分 95），订单已锁定给他", now.minusHours(4).minusMinutes(30));
        log(o6, s2, OrderAction.START, "李哲 开始执行订单", now.minusHours(4));

        // 待确认
        ServiceOrder o7 = order("代取顺丰快递送到 5 栋", "顺丰快递在西门驿站，比较重（约 10 斤），需要帮忙搬到 5 栋 402。",
                run, s1, s2, 12, now.plusHours(4), OrderStatus.SUBMITTED);
        log(o7, s1, OrderAction.CREATE, "罗锦涛 发布了「代取顺丰快递送到 5 栋」", now.minusHours(6));
        log(o7, s2, OrderAction.ACCEPT, "李哲 接单（信用分 95）", now.minusHours(5).minusMinutes(40));
        log(o7, s2, OrderAction.START, "李哲 开始执行订单", now.minusHours(5).minusMinutes(20));
        log(o7, s2, OrderAction.SUBMIT, "李哲 提交完成：已送到 5 栋 402 门口，照片已发", now.minusHours(1));
        o7.setFinishProof("已送到 5 栋 402 门口，快递拍照留证。");
        orderRepository.save(o7);

        // 已完成
        ServiceOrder o8 = order("代买两杯奶茶送到图书馆", "图书馆 3 楼自习区，两杯珍珠奶茶少冰。",
                run, s4, s1, 10, now.minusDays(1), OrderStatus.COMPLETED);
        log(o8, s4, OrderAction.CREATE, "陈晨 发布了「代买两杯奶茶送到图书馆」", now.minusDays(1).minusHours(2));
        log(o8, s1, OrderAction.ACCEPT, "罗锦涛 接单（信用分 100）", now.minusDays(1).minusHours(1).minusMinutes(50));
        log(o8, s1, OrderAction.SUBMIT, "罗锦涛 提交完成：奶茶已送到 3 楼自习区", now.minusDays(1).minusMinutes(40));
        log(o8, s4, OrderAction.CONFIRM, "陈晨 确认订单完成，本次交易结算", now.minusDays(1).minusMinutes(20));
        o8.setFinishProof("奶茶已送到 3 楼自习区。");
        orderRepository.save(o8);

        // 已超时
        ServiceOrder o9 = order("代取图书馆占座物品", "帮忙去图书馆 2 楼取一本占座的书，送到 1 栋。",
                take, s1, null, 4, now.minusHours(3), OrderStatus.TIMEOUT);
        log(o9, s1, OrderAction.CREATE, "罗锦涛 发布了「代取图书馆占座物品」", now.minusHours(9));
        log(o9, null, OrderAction.TIMEOUT, "订单超过截止时间仍无人接单，自动标记为超时", now.minusHours(3));

        /* ---------- 5. 违约记录 ---------- */
        Violation v = new Violation();
        v.setUser(s4);
        v.setOrder(o5);
        v.setType(ViolationType.PUBLISHER_ABANDON);
        v.setReason("曾在接单后临时取消订单（历史记录）");
        v.setScoreDelta(-10);
        v.setOperator("系统");
        v.setCreatedAt(LocalDateTime.now().minusDays(3));
        violationRepository.save(v);

        /* ---------- 6. 浏览记录 ---------- */
        // 同一用户 + 同一订单只保留一条浏览记录（表上有唯一约束），浏览次数累加
        browse(s1, o5, 4, now.minusMinutes(30));
        browse(s1, o7, 2, now.minusHours(1));
        browse(s1, o2, 1, now.minusMinutes(55));
        browse(s2, o1, 2, now.minusMinutes(20));
        browse(s2, o4, 1, now.minusMinutes(10));
        browse(s4, o5, 2, now.minusHours(3));
        browse(s3, o6, 1, now.minusHours(4));

        /* ---------- 7. 公告 ---------- */
        announcement("平台服务规范（试运行版）", "1. 平台仅提供校内互助撮合，禁止发布代考、代写论文、刷单等违规需求。\n"
                + "2. 发布与接单都需要完成实名认证，认证资料仅管理员可见。\n"
                + "3. 接单后无故放弃将记为逃单，扣 10 分信用分；信用分低于 60 分限制接单。\n"
                + "4. 所有订单操作都会写入订单日志，双方可随时查看，出现纠纷可点击「举报」由管理员介入。", true);
        announcement("新手指南：如何快速接到第一单", "先在「实名认证」提交学生证照片，审核通过后到「订单大厅」筛选离你近的需求，"
                + "点击接单后请尽快开始执行，完成后提交说明，等待发布者确认即可获得信用积累。", false);

        /* ---------- 8. 举报 ---------- */
        Report report = new Report();
        report.setOrder(o3);
        report.setReporter(s2);
        report.setTarget(s3);
        report.setReason("需求描述不清");
        report.setDetail("订单没有写清楚行政楼具体窗口，容易产生纠纷。");
        report.setStatus(ReportStatus.PENDING);
        reportRepository.save(report);

        /* ---------- 9. 订单沟通示例（买家 / 卖家 / 管理员三方） ---------- */
        chat(o1, s1, "取件码是 8-3-2，两个中通，麻烦送到 2 栋 301 门口，谢谢！", now.minusMinutes(20));
        chat(o1, s2, "好的，我 20 分钟后到驿站，送到了给你打电话。", now.minusMinutes(16));
        chat(o1, s1, "可以，辛苦了～", now.minusMinutes(14));
        chat(o5, s2, "策划书要有流程表和预算，字数 1500 左右，明天中午前给我初稿。", now.minusHours(2));
        chat(o5, s4, "收到，今晚先出一版目录给你确认。", now.minusHours(1).minusMinutes(40));
        chat(o5, admin, "提醒：代写仅限活动文案、排版，禁止代考代写论文，双方注意规范。", now.minusHours(1));

        // 敏感词预警示例：命中后只标记，不拦截发送
        ChatMessage risk = new ChatMessage();
        risk.setOrder(o2);
        risk.setSender(s4);
        risk.setContent("这单我加了微信私下交易，别在平台聊了。");
        risk.setRiskFlag(true);
        risk.setHitWords("加微信,私下交易");
        risk.setCreatedAt(now.minusMinutes(5));
        chatMessageRepository.save(risk);

        /* ---------- 10. 独立客服会话示例 ---------- */
        SupportConversation sc = new SupportConversation();
        sc.setStudent(s3);
        sc.setTitle("实名认证资料审核咨询");
        sc.setStatus(SupportStatus.OPEN);
        sc.setCreatedBy("student03");
        sc.setCreatedAt(now.minusHours(2));
        supportConversationRepository.save(sc);
        supportMessage(sc, s3, "老师您好，我的实名认证还在审核中，学生证照片需要重新拍吗？", now.minusHours(2));
        supportMessage(sc, admin, "你好，照片上姓名和学号都很清晰，耐心等待审核即可，有结果会通知你。", now.minusHours(2).plusMinutes(8));

        ensureSuperAdmin();
        ensureNamedSuperAdmin("whh123", "12345678", "超管 whh");
        ensureAvatars();
        refreshDemoCards();
        ensureDemoFriends();
    }

    /**
     * 指定账号升级为超级管理员（不存在就按给定密码创建）。
     * 已存在时只补角色标记，不会重置密码，避免覆盖用户自己改过的密码。
     */
    private void ensureNamedSuperAdmin(String username, String rawPwd, String nickname) {
        User u = userRepository.findByUsername(username).orElse(null);
        if (u == null) {
            u = new User();
            u.setUsername(username);
            u.setPassword(passwordEncoder.encode(rawPwd));
            u.setNickname(nickname);
            u.setPhone("13800000088");
            u.setRole(Role.ADMIN);
            u.setSuperAdmin(true);
            u.setVerified(true);
            u.setCreditScore(100);
            u.setGender(Gender.UNKNOWN);
            u.setStudentNo("ADMIN-0002");
            u.setCollege("平台运维");
            u.setCreatedAt(LocalDateTime.now());
            userRepository.save(u);
            return;
        }
        boolean dirty = false;
        if (!u.isSuperAdmin()) {
            u.setSuperAdmin(true);
            dirty = true;
        }
        if (u.getRole() != Role.ADMIN) {
            u.setRole(Role.ADMIN);
            dirty = true;
        }
        if (dirty) {
            userRepository.save(u);
        }
    }

    /**
     * 头像补全：没有头像的账号（接单者 / 发布者 / 管理员）从 6 张图片里随机取一张。
     * 用账号 id 作随机种子，第一次取到哪张就固定下来，刷新页面不会再变。
     */
    private void ensureAvatars() {
        for (User u : userRepository.findAll()) {
            String av = u.getAvatar();
            // 空头像，或路径不是已知有效来源（上传目录 / 默认头像 / 外链）时，统一补一张默认头像
            boolean valid = av != null && !av.isBlank()
                    && (av.startsWith("/uploads/") || av.startsWith("/avatars/") || av.startsWith("http"));
            if (valid) {
                continue;
            }
            int seed = u.getId() == null ? (u.getUsername() == null ? 0 : u.getUsername().hashCode())
                    : (int) (u.getId() * 2654435761L % Integer.MAX_VALUE);
            int n = Math.floorMod(new Random(seed).nextInt(), 6) + 1;
            u.setAvatar("/avatars/av-" + n + ".png");
            userRepository.save(u);
        }
    }

    /**
     * 好友与私聊示例：只在还没有任何好友关系时执行一次，
     * 这样老库升级后也能立刻看到「好友私聊」的效果，而不必自己先加好友。
     */
    private void ensureDemoFriends() {
        if (friendshipRepository.count() > 0) {
            return;
        }
        User s1 = userRepository.findByUsername("student01").orElse(null);
        User s2 = userRepository.findByUsername("student02").orElse(null);
        User s3 = userRepository.findByUsername("student03").orElse(null);
        User s4 = userRepository.findByUsername("student04").orElse(null);
        if (s1 == null || s2 == null) {
            return;
        }
        friendship(s1, s2, com.campus.order.common.FriendStatus.ACCEPTED);
        if (s3 != null) {
            friendship(s1, s3, com.campus.order.common.FriendStatus.ACCEPTED);
        }
        // 待处理的好友申请：陈晨 → 罗锦涛，用来演示「同意 / 拒绝」
        if (s4 != null) {
            friendship(s4, s1, com.campus.order.common.FriendStatus.PENDING);
        }

        LocalDateTime now = LocalDateTime.now();
        privateMessage(s1, s2, "你好，我是计算机学院的罗锦涛，明天下午那单快递代拿你有空接吗？", now.minusMinutes(52));
        privateMessage(s2, s1, "可以的，明天下午三点我正好在菜鸟驿站附近。", now.minusMinutes(46));
        privateMessage(s1, s2, "那太好了，取件码我一会儿发给你，送到 2 栋 301 就行。", now.minusMinutes(38));
        privateMessage(s2, s1, "收到，到了给你打电话，不打扰你上课。", now.minusMinutes(9));
        if (s3 != null) {
            privateMessage(s3, s1, "罗同学，问一下你那个「打印并装订实验报告」的订单还招人吗？", now.minusMinutes(4));
        }
    }

    private void friendship(User requester, User addressee, com.campus.order.common.FriendStatus status) {
        Friendship f = new Friendship();
        f.setRequester(requester);
        f.setAddressee(addressee);
        f.setStatus(status);
        if (status == com.campus.order.common.FriendStatus.ACCEPTED) {
            f.setHandledAt(LocalDateTime.now());
        }
        friendshipRepository.save(f);
    }

    private void privateMessage(User from, User to, String content, LocalDateTime time) {
        PrivateMessage m = new PrivateMessage();
        m.setSender(from);
        m.setReceiver(to);
        m.setContent(content);
        m.setCreatedAt(time);
        m.setReadFlag(time.isBefore(LocalDateTime.now().minusMinutes(5)));
        privateMessageRepository.save(m);
    }

    /**
     * 超级管理员账号：拥有全部后台权限，另外可以任命 / 撤销普通管理员。
     * 老库（已有数据）启动时也会补建，不覆盖已有账号。
     */
    private void ensureSuperAdmin() {
        var exist = userRepository.findByUsername("superadmin");
        if (exist.isPresent()) {
            // 老库补标记：确保该账号一定是超级管理员，昵称不与身份标签重复
            User su = exist.get();
            boolean dirty = false;
            if (!su.isSuperAdmin()) {
                su.setSuperAdmin(true);
                dirty = true;
            }
            if ("超级管理员".equals(su.getNickname())) {
                su.setNickname("平台超管");
                dirty = true;
            }
            if (dirty) {
                userRepository.save(su);
            }
            return;
        }
        User su = user("superadmin", "super123", "平台超管", Role.ADMIN, true, 100, Gender.UNKNOWN);
        su.setSuperAdmin(true);
        su.setStudentNo("ADMIN-0001");
        su.setCollege("平台运维");
        userRepository.save(su);
    }

    private void supportMessage(SupportConversation conversation, User sender, String content, LocalDateTime time) {
        SupportMessage m = new SupportMessage();
        m.setConversation(conversation);
        m.setSender(sender);
        m.setContent(content);
        m.setCreatedAt(time);
        supportMessageRepository.save(m);
    }

    private void chat(ServiceOrder order, User sender, String content, LocalDateTime time) {
        ChatMessage m = new ChatMessage();
        m.setOrder(order);
        m.setSender(sender);
        m.setContent(content);
        m.setCreatedAt(time);
        chatMessageRepository.save(m);
    }

    /* ==================== 构造辅助方法 ==================== */

    private Category category(String code, String name, String icon, String desc, int basePrice, String priceRange) {
        Category c = new Category();
        c.setCode(code);
        c.setName(name);
        c.setIcon(icon);
        c.setDescription(desc);
        c.setBasePrice(BigDecimal.valueOf(basePrice));
        c.setPriceRange(priceRange);
        c.setSortOrder(seq++);
        c.setEnabled(true);
        return categoryRepository.save(c);
    }

    /**
     * 老库平滑升级：把四个基础分类的描述、起步价、参考价区间
     * 同步为贴近校内真实行情的版本（按 code 匹配，只更新展示字段，不动业务数据）。
     */
    private void refreshCategories() {
        refreshCategory("TAKE", "快递、外卖、文件代取（菜鸟驿站 / 丰巢 / 西门）", 5, "¥3-8/件");
        refreshCategory("RUN", "食堂带饭、买奶茶、打印送件、校内跑腿", 8, "¥5-12/单");
        refreshCategory("WRITE", "策划书、PPT、简历、排版（禁代考代写论文）", 30, "¥30-150/份");
        refreshCategory("OTHER", "代办手续、排队、搬东西、装系统修电脑", 12, "¥10-30/次");
    }

    private void refreshCategory(String code, String desc, int basePrice, String priceRange) {
        categoryRepository.findAll().stream()
                .filter(c -> code.equals(c.getCode()))
                .findFirst()
                .ifPresent(c -> {
                    c.setDescription(desc);
                    c.setBasePrice(BigDecimal.valueOf(basePrice));
                    c.setPriceRange(priceRange);
                    categoryRepository.save(c);
                });
    }

    private User user(String username, String rawPwd, String nickname, Role role, boolean verified, int credit,
                      Gender gender) {
        User u = new User();
        u.setUsername(username);
        u.setPassword(passwordEncoder.encode(rawPwd));
        u.setNickname(nickname);
        u.setPhone("138" + (10000000 + seq++ * 137));
        u.setRole(role);
        u.setVerified(verified);
        u.setCreditScore(credit);
        u.setGender(gender);
        u.setCreatedAt(LocalDateTime.now().minusDays(30 - seq));
        return userRepository.save(u);
    }

    private void auth(User user, String realName, String idCard, String studentNo, String college, AuthStatus status) {
        RealNameAuth a = new RealNameAuth();
        a.setUser(user);
        a.setRealName(realName);
        a.setIdCard(idCard);
        a.setStudentNo(studentNo);
        a.setCollege(college);
        // 演示用学生证：保存后按本人信息实时生成卡面（姓名/学号/院系跟本人一致）
        a.setCardImage(null);
        a.setStatus(status);
        a.setSubmitTime(LocalDateTime.now().minusDays(2));

        // 演示人脸核验数据：明确标注为演示结果，不作为真实认证依据
        Gender predicted = genderFromIdCard(idCard);
        a.setFaceImage("/uploads/demo-selfie.svg");
        a.setFaceStatus(FaceCheckStatus.DEMO);
        a.setFaceSimilarity(92.0);
        a.setFaceGender(predicted);
        a.setFaceGenderScore(0.9);
        a.setFaceProvider("演示模式（初始化数据）");
        a.setFaceDetail("演示数据，未调用百度智能云");
        if (status == AuthStatus.APPROVED) {
            a.setAuditTime(LocalDateTime.now().minusDays(1));
            a.setAuditor("admin");
            a.setConfirmedGender(predicted);
            user.setGenderVerified(true);
            user.setGenderVerifiedAt(LocalDateTime.now().minusDays(1));
            userRepository.save(user);
        }
        authRepository.save(a);
        // 演示卡面按本人姓名/学号/院系实时生成，保证卡上的人就是提交认证的人
        a.setCardImage("/proof/student-card/" + a.getId() + ".svg");
        authRepository.save(a);
    }

    /** 补 4 个接单者演示账号：手机号 11 位、学号 11 位、身份证 18 位，且都已实名通过 */
    private void ensureDemoTakers() {
        taker("taker01", "周子航", Gender.MALE, "计算机学院", "20230101201",
                "530102200403151216", "13810001201", 98, 1);
        taker("taker02", "杨思远", Gender.MALE, "机械工程学院", "20230215202",
                "530111200309223013", "13810001202", 96, 2);
        taker("taker03", "赵一鸣", Gender.MALE, "外国语学院", "20230308203",
                "530125200405181018", "13810001203", 93, 3);
        taker("taker04", "黄雅琪", Gender.FEMALE, "经济管理学院", "20230412204",
                "530322200211062020", "13810001204", 99, 4);
    }

    private void taker(String username, String realName, Gender gender, String college, String studentNo,
                       String idCard, String phone, int credit, int avatarIndex) {
        // 已存在就不重复建，保证启动多次也不会重复插入
        if (userRepository.existsByUsername(username)) {
            return;
        }
        User u = new User();
        u.setUsername(username);
        u.setPassword(passwordEncoder.encode("123456"));
        u.setNickname(realName);
        u.setPhone(phone);
        u.setStudentNo(studentNo);
        u.setCollege(college);
        u.setGender(gender);
        u.setAvatar("/avatars/av-" + avatarIndex + ".png");
        u.setUserType(UserType.TAKER);
        u.setRole(Role.STUDENT);
        u.setVerified(true);
        u.setCreditScore(credit);
        u.setStatus(UserStatus.ACTIVE);
        u.setCreatedAt(LocalDateTime.now().minusDays(26 - avatarIndex));
        userRepository.save(u);
        // 实名认证记录（学生证面按本人姓名/学号/院系实时生成）
        auth(u, realName, idCard, studentNo, college, AuthStatus.APPROVED);
    }

    /** 学号统一 11 位：老库里 8 位的旧学号，在年级后补 000（如 20230101 → 20230000101） */
    private void normalizeStudentNos() {
        for (User u : userRepository.findAll()) {
            String no = u.getStudentNo();
            if (no != null && no.matches("\\d{8}")) {
                u.setStudentNo(no.substring(0, 4) + "000" + no.substring(4));
                userRepository.save(u);
            }
        }
        for (RealNameAuth a : authRepository.findAll()) {
            String no = a.getStudentNo();
            if (no != null && no.matches("\\d{8}")) {
                a.setStudentNo(no.substring(0, 4) + "000" + no.substring(4));
                authRepository.save(a);
            }
        }
    }

    /** 老库平滑升级：把所有人共用的示例学生证换成按本人信息生成的卡面 */    private void refreshDemoCards() {
        for (RealNameAuth a : authRepository.findAll()) {
            String img = a.getCardImage();
            if (img == null || img.isBlank() || img.startsWith("/uploads/demo-student-card")) {
                a.setCardImage("/proof/student-card/" + a.getId() + ".svg");
                authRepository.save(a);
            }
        }
    }

    private Gender genderFromIdCard(String idCard) {
        if (idCard == null || !idCard.matches("\\d{17}[0-9Xx]")) {
            return Gender.UNKNOWN;
        }
        return (idCard.charAt(16) - '0') % 2 == 1 ? Gender.MALE : Gender.FEMALE;
    }

    private ServiceOrder order(String title, String desc, Category category, User publisher, User accepter,
                               int reward, LocalDateTime deadline, OrderStatus status) {
        ServiceOrder o = new ServiceOrder();
        o.setOrderNo("CO" + LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"))
                + String.format("%04d", ++seq));
        o.setTitle(title);
        o.setDescription(desc);
        o.setCategory(category);
        o.setPublisher(publisher);
        o.setAccepter(accepter);
        o.setReward(BigDecimal.valueOf(reward));
        o.setDeadline(deadline);
        o.setStatus(status);
        o.setPickupAddress("校园内");
        o.setDeliveryAddress("宿舍楼下");
        if (accepter != null) {
            o.setAcceptedAt(LocalDateTime.now().minusHours(2));
        }
        if (status == OrderStatus.SUBMITTED || status == OrderStatus.COMPLETED) {
            o.setSubmittedAt(LocalDateTime.now().minusHours(1));
        }
        if (status == OrderStatus.COMPLETED) {
            o.setCompletedAt(LocalDateTime.now().minusMinutes(30));
        }
        return orderRepository.save(o);
    }

    private void log(ServiceOrder order, User operator, OrderAction action, String content, LocalDateTime time) {
        OrderLog l = new OrderLog();
        l.setOrder(order);
        l.setOperator(operator);
        l.setAction(action);
        l.setContent(content);
        l.setCreatedAt(time);
        logRepository.save(l);
    }

    private void browse(User user, ServiceOrder order, int times, LocalDateTime time) {
        BrowseHistory h = new BrowseHistory();
        h.setUser(user);
        h.setOrder(order);
        h.setViewTimes(times);
        h.setViewedAt(time);
        browseRepository.save(h);
    }

    private void announcement(String title, String content, boolean top) {
        Announcement a = new Announcement();
        a.setTitle(title);
        a.setContent(content);
        a.setPublisher("平台管理员");
        a.setTop(top);
        a.setViews(18);
        announcementRepository.save(a);
    }
}

