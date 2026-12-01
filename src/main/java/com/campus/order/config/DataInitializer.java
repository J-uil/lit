package com.campus.order.config;

import com.campus.order.common.AuthStatus;
import com.campus.order.common.OrderAction;
import com.campus.order.common.OrderStatus;
import com.campus.order.common.ReportStatus;
import com.campus.order.common.Role;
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
    private final PasswordEncoder passwordEncoder;

    private int seq = 0;

    @Override
    public void run(String... args) {
        if (userRepository.count() > 0) {
            return; // 已有数据，不再初始化
        }

        /* ---------- 1. 服务分类 ---------- */
        Category take = category("TAKE", "代拿", "📦", "快递、外卖、文件代拿代取", 5);
        Category run = category("RUN", "代跑腿", "🏃", "食堂打饭、排队、校内跑腿", 8);
        Category write = category("WRITE", "代写", "✍️", "策划书、活动文案、排版代写（禁止代考代写论文）", 20);
        Category other = category("OTHER", "代处理", "🛠", "代办手续、代排队、代交材料等", 10);

        /* ---------- 2. 用户 ---------- */
        User admin = user("admin", "admin123", "平台管理员", Role.ADMIN, true, 100);
        User s1 = user("student01", "123456", "罗锦涛", Role.STUDENT, true, 100);
        User s2 = user("student02", "123456", "李哲", Role.STUDENT, true, 95);
        User s3 = user("student03", "123456", "王雨", Role.STUDENT, false, 100);
        User s4 = user("student04", "123456", "陈晨", Role.STUDENT, true, 90);

        /* ---------- 3. 实名认证记录 ---------- */
        auth(s1, "罗锦涛", "530321200403121234", "20230101", "计算机学院", AuthStatus.APPROVED);
        auth(s2, "李哲", "530102200301051236", "20230215", "机械工程学院", AuthStatus.APPROVED);
        auth(s4, "陈晨", "530111200212230018", "20220308", "外国语学院", AuthStatus.APPROVED);
        // 待审核：用于演示后台“实名认证审核”
        auth(s3, "王雨", "530125200405200026", "20230412", "经济管理学院", AuthStatus.PENDING);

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
    }

    /* ==================== 构造辅助方法 ==================== */

    private Category category(String code, String name, String icon, String desc, int basePrice) {
        Category c = new Category();
        c.setCode(code);
        c.setName(name);
        c.setIcon(icon);
        c.setDescription(desc);
        c.setBasePrice(BigDecimal.valueOf(basePrice));
        c.setSortOrder(seq++);
        c.setEnabled(true);
        return categoryRepository.save(c);
    }

    private User user(String username, String rawPwd, String nickname, Role role, boolean verified, int credit) {
        User u = new User();
        u.setUsername(username);
        u.setPassword(passwordEncoder.encode(rawPwd));
        u.setNickname(nickname);
        u.setPhone("138" + (10000000 + seq++ * 137));
        u.setRole(role);
        u.setVerified(verified);
        u.setCreditScore(credit);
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
        // 演示用学生证占位图（上传目录 uploads 已映射为 /uploads/**）
        a.setCardImage("/uploads/demo-student-card.svg");
        a.setStatus(status);
        a.setSubmitTime(LocalDateTime.now().minusDays(2));
        if (status == AuthStatus.APPROVED) {
            a.setAuditTime(LocalDateTime.now().minusDays(1));
            a.setAuditor("admin");
        }
        authRepository.save(a);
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
