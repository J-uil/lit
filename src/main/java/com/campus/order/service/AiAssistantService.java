package com.campus.order.service;

import com.campus.order.common.OrderStatus;
import com.campus.order.entity.ServiceOrder;
import com.campus.order.entity.User;
import com.campus.order.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 页面右下角 AI 助手（规则式智能问答）。
 *
 * 设计取舍：课程/答辩环境经常没有外网，也没有大模型 API Key，
 * 所以这里用「关键词打分 + 平台知识库 + 登录用户订单统计」实现，
 * 完全离线可跑、响应稳定，不依赖任何第三方服务。
 */
@Service
@RequiredArgsConstructor
public class AiAssistantService {

    private final OrderRepository orderRepository;

    /** 一条知识：命中关键词 → 回答 + 推荐追问 + 可选跳转 */
    private record Rule(String[] keys, String answer, List<String> quick, String linkLabel, String linkUrl) {
    }

    private static final List<String> DEFAULT_QUICK = List.of(
            "怎么发布需求", "怎么接单赚钱", "实名认证怎么弄", "平台收费吗", "联系人工客服");

    private static final List<Rule> RULES = List.of(

            new Rule(new String[]{"你好", "您好", "在吗", "hello", "hi", "嗨"},
                    "你好呀，我是校园接单小助手。\n发布需求、接单流程、实名认证、导出明细这些问题都可以问我；如果问题比较特殊，我也可以帮你转在线客服。",
                    DEFAULT_QUICK, null, null),

            new Rule(new String[]{"这是什么", "平台介绍", "干什么", "有什么用", "介绍一下", "怎么用"},
                    "这是校园接单服务平台，同学之间互相帮忙的地方：\n· 发布者：把代拿快递、代跑腿、代写、代处理这类需求发出来，写明报酬和截止时间；\n· 接单者：在订单大厅挑合适的单子接，按流程完成后拿到报酬；\n· 管理员：负责实名审核、订单监管、纠纷和违规处理。\n全程有订单日志，谁在什么时候做了什么都能查到。",
                    List.of("怎么发布需求", "怎么接单赚钱", "实名认证怎么弄"), null, null),

            new Rule(new String[]{"发布", "发单", "下单", "怎么发", "需求怎么发"},
                    "发布需求四步：\n1. 登录后点顶部「发布需求」；\n2. 填标题、分类（代拿/代跑腿/代写/代处理等）、描述、报酬金额、截止时间；\n3. 提交后订单进入「待接单」，会出现在订单大厅；\n4. 有人接单后你会收到站内提示，在「我的订单」里跟进进度。\n小提示：写清地点、时间和交付标准，接单更快、也更少扯皮。",
                    List.of("报酬怎么定", "订单有哪些状态", "怎么和接单者沟通"), "去发布需求", "/orders/new"),

            new Rule(new String[]{"接单", "抢单", "怎么接", "赚钱", "兼职"},
                    "接单流程：\n1. 打开「订单大厅」，可按分类、关键词筛选，也能只看待接单；\n2. 进订单详情，确认报酬、截止时间和要求；\n3. 点「立即接单」→「开始执行」；\n4. 做完点「提交完成」，等发布者确认后订单变为已完成，然后可以互相评价。\n注意：接了单要按时交付，多次超时或差评会影响信用。",
                    List.of("订单有哪些状态", "怎么和发布者沟通", "被差评了怎么办"), "去订单大厅", "/orders"),

            new Rule(new String[]{"实名", "认证", "学生证", "审核"},
                    "实名认证：个人中心 →「实名认证」→ 填写真实姓名、学号，上传学生证照片 → 提交后由管理员审核。\n审核通过后昵称旁会显示「已实名」，接单和发布都会更受信任。\n如果超过一天还没通过，可以在「在线客服」里催一下。",
                    List.of("为什么必须实名", "联系人工客服"), "去实名认证", "/my/auth"),

            new Rule(new String[]{"收费", "手续费", "佣金", "要钱", "多少钱", "费用", "报酬"},
                    "平台本身不收取手续费，也没有会员费。\n订单里的「报酬」是你和对方约定的金额，平台只做记录和统计，不代收代付；建议当面或转账后，在订单里点确认完成。\n报酬参考（校内常见行情）：代拿快递 3-8 元/件，食堂带饭、代买奶茶 5-12 元/单，代办排队 10-30 元/次，策划书/PPT 30-150 元/份按量定价。",
                    List.of("怎么发布需求", "资金安全吗"), null, null),

            new Rule(new String[]{"状态", "流程", "进度", "待接单", "进行中", "待确认", "已完成", "取消"},
                    "订单状态一共七种：\n· 待接单：已发布，等人接；\n· 已接单：有人接了，还没开始；\n· 进行中：接单者已开始执行；\n· 待确认：接单者提交完成，等发布者确认；\n· 已完成：发布者确认（或超时自动确认）；\n· 已取消：双方协商取消；\n· 已超时：过了截止时间还没人接。\n在「我的订单」里能按状态筛选。",
                    List.of("我的订单", "怎么取消订单"), "看我的订单", "/my/orders"),

            new Rule(new String[]{"沟通", "聊天", "联系对方", "私聊", "消息"},
                    "每笔订单都有独立聊天室：进订单详情，页面底部就是「订单沟通」，发布者、接单者和管理员三方可见，消息会留档。\n订单以外的问题（比如实名、账号），请用顶部「在线客服」，那里是单独的人工客服通道。",
                    List.of("怎么联系管理员", "聊天记录会保存吗"), null, null),

            new Rule(new String[]{"导出", "下载", "明细", "表格", "csv", "word", "报表"},
                    "平台支持三种导出：\n1. 我的订单右上角「导出交易明细」→ 下载 CSV（Excel 可直接打开），多一列「我的角色」；\n2. 后台「订单监管」页的「导出明细」→ 全站订单 CSV；\n3. 后台顶栏「导出数据」→ 生成 Word 文档，包含平台概览、用户信息、订单明细和最近沟通记录。\n导出的文件在任何电脑上都能打开。",
                    List.of("我的订单", "后台怎么导出"), "去我的订单", "/my/orders"),

            new Rule(new String[]{"修改资料", "改资料", "改昵称", "冷静期", "15天", "十五天", "改手机号", "改性别"},
                    "发布者和接单者的资料修改有 15 天冷静期：\n· 第一次修改（昵称、手机号、性别）保存成功后开始计时；\n· 15 天内再次进入个人中心，表单会置灰，页面顶部黄色提示条会显示「还剩几天、什么时候可以再改」；\n· 满 15 天后自动解锁。\n这样是为了防止有人频繁换身份逃避信用记录。",
                    List.of("怎么联系管理员", "实名认证怎么弄"), "去个人中心", "/my/profile"),

            new Rule(new String[]{"性别", "男生", "女生", "头像"},
                    "性别在注册时选择，也可以在上面的资料修改里调整（同样受 15 天冷静期限制）。\n订单详情、聊天、后台用户列表都会显示性别徽章：男生蓝色 ♂、女生粉色 ♀，未填写则是灰色。",
                    List.of("修改资料", "实名认证怎么弄"), null, null),

            new Rule(new String[]{"投诉", "举报", "纠纷", "被骗", "退款", "差评", "违规"},
                    "遇到纠纷这样处理：\n1. 先在订单沟通里和对方把情况说清楚，保留聊天记录；\n2. 协商不成，在订单详情点「举报」，写清问题和诉求；\n3. 管理员会在后台「举报处理」里介入，核实后可对违规账号警告、限制或封禁；\n4. 涉及金额较大的，建议同时联系辅导员或学校保卫处。\n平台不代收款项，所以请尽量当面交付、当场确认。",
                    List.of("联系人工客服", "资金安全吗"), null, null),

            new Rule(new String[]{"评价", "评分", "好评", "信用"},
                    "订单完成后，双方可以互评 1-5 星并写评价，评分会累计到个人主页。\n多次差评或超时未交付，信用分会下降，严重时管理员会限制接单。想提升评分：按时交付、主动沟通、交付前拍照留证。",
                    List.of("怎么接单赚钱", "被差评了怎么办"), null, null),

            new Rule(new String[]{"登录", "注册", "密码", "账号", "忘记密码", "登不上"},
                    "账号说明：\n· 注册用学号或手机号，密码至少 6 位；\n· 演示账号：学生 student01 / 123456，管理员 admin / admin123；\n· 忘记密码目前需要联系管理员在后台重置，重置后用默认密码登录再自行修改。\n登录后学生进首页，管理员会自动进入后台看板。",
                    List.of("联系人工客服", "实名认证怎么弄"), "去登录", "/login"),

            new Rule(new String[]{"人工", "客服", "管理员", "电话", "找人", "转人工"},
                    "需要真人帮忙，有两条路：\n1. 「在线客服」：顶部导航进入，新建一个咨询，管理员会在这里回复，消息全程留档；\n2. 订单相关的问题，直接在订单详情底部「订单沟通」里 @ 管理员，管理员能看到所有订单会话。\n工作时间内一般当天回复。",
                    List.of("怎么发布需求", "怎么接单赚钱"), "去在线客服", "/my/support"),

            new Rule(new String[]{"安全", "隐私", "信息泄露", "靠谱"},
                    "几条安全建议：\n· 只在平台内沟通，不要提前私下转账；\n· 学生证照片只用于实名审核，不会公开展示；\n· 交接尽量选宿舍楼下、食堂这类人多的地方；\n· 感觉不对就点举报，管理员能查到完整订单日志和聊天记录。",
                    List.of("投诉举报", "平台收费吗"), null, null),

            new Rule(new String[]{"公告", "通知", "活动"},
                    "顶部「公告」里是平台发布的通知，比如放假安排、实名审核时间、违规处理结果。重要通知会在首页顶部横幅提示。",
                    List.of("平台介绍", "联系人工客服"), "看公告", "/announcements"),

            new Rule(new String[]{"谢谢", "感谢", "好的", "明白了", "再见", "拜拜"},
                    "不客气，随时来问。祝你接单顺利、交付准时～",
                    List.of("怎么发布需求", "怎么接单赚钱"), null, null)
    );

    /** 主入口：返回 reply / quick / link 三部分，前端直接渲染 */
    public Map<String, Object> answer(String message, User me) {
        String text = message == null ? "" : message.trim().toLowerCase();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", true);

        if (text.isEmpty()) {
            return fill(body, "你好，我是校园接单小助手，想了解哪方面？", DEFAULT_QUICK, null, null);
        }

        // 登录用户问“我的订单”，直接给实时统计，比背知识库更有用
        if (me != null && wantsMyOrders(text)) {
            return fill(body, myOrderSummary(me), List.of("订单有哪些状态", "怎么导出明细", "联系人工客服"),
                    "看我的订单", "/my/orders");
        }

        Rule best = null;
        int bestScore = 0;
        for (Rule r : RULES) {
            int score = 0;
            for (String k : r.keys()) {
                if (text.contains(k.toLowerCase())) {
                    score += k.length() * 2;   // 关键词越长越具体，权重越高
                }
            }
            if (score > bestScore) {
                bestScore = score;
                best = r;
            }
        }

        if (best != null && bestScore >= 2) {
            return fill(body, best.answer(), best.quick(), best.linkLabel(), best.linkUrl());
        }

        // 兜底：不硬猜，给出范围并引导转人工
        String reply = "这个问题我还没有把握答准，先给你几个常见入口：\n· 发布需求：顶部「发布需求」\n· 接单：顶部「订单大厅」\n· 实名认证、资料修改：个人中心\n· 账号、纠纷等特殊问题：在线客服\n也可以换个说法再问我，比如「怎么接单」「导出明细在哪」。";
        return fill(body, reply, DEFAULT_QUICK, "去在线客服", me == null ? "/login" : "/my/support");
    }

    private boolean wantsMyOrders(String text) {
        boolean hasOrder = text.contains("订单") || text.contains("单子");
        boolean hasMine = text.contains("我的") || text.contains("我发") || text.contains("我接")
                || text.contains("进度") || text.contains("统计");
        return hasOrder && hasMine;
    }

    private String myOrderSummary(User me) {
        List<ServiceOrder> published = orderRepository.findByPublisher_IdOrderByCreatedAtDesc(me.getId());
        List<ServiceOrder> accepted = orderRepository.findByAccepter_IdOrderByCreatedAtDesc(me.getId());

        long pending = published.stream().filter(o -> o.getStatus() == OrderStatus.PENDING).count();
        long doing = published.stream().filter(o -> o.getStatus() == OrderStatus.ACCEPTED
                || o.getStatus() == OrderStatus.IN_PROGRESS).count();
        long waitConfirm = published.stream().filter(o -> o.getStatus() == OrderStatus.SUBMITTED).count();
        long finished = published.stream().filter(o -> o.getStatus() == OrderStatus.COMPLETED).count();

        StringBuilder sb = new StringBuilder();
        sb.append(me.getDisplayName()).append("，你的订单情况：\n");
        sb.append("· 我发布的：").append(published.size()).append(" 单（待接单 ").append(pending)
                .append("、进行中 ").append(doing).append("、待确认 ").append(waitConfirm)
                .append("、已完成 ").append(finished).append("）\n");
        sb.append("· 我接的：").append(accepted.size()).append(" 单\n");

        if (waitConfirm > 0) {
            sb.append("有 ").append(waitConfirm).append(" 单接单者已提交，记得去确认，超时会自动确认。\n");
        }
        if (pending > 0) {
            sb.append("还有 ").append(pending).append(" 单没人接，可以适当提高报酬或放宽截止时间。\n");
        }
        sb.append("详细进度和导出在「我的订单」里。");
        return sb.toString();
    }

    private Map<String, Object> fill(Map<String, Object> body, String reply,
                                     List<String> quick, String linkLabel, String linkUrl) {
        body.put("reply", reply);
        body.put("quick", quick == null ? new ArrayList<>() : quick);
        if (linkLabel != null && linkUrl != null) {
            body.put("linkLabel", linkLabel);
            body.put("linkUrl", linkUrl);
        }
        return body;
    }
}
