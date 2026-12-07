package com.campus.order.service;

import com.campus.order.common.OrderStatus;
import com.campus.order.entity.ChatMessage;
import com.campus.order.entity.ServiceOrder;
import com.campus.order.entity.User;
import com.campus.order.repository.ChatMessageRepository;
import com.campus.order.repository.OrderRepository;
import com.campus.order.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 后台「导出数据」：把平台数据整理成一份 Word 报告（.docx）。
 * 任何装了 Word / WPS / Pages 的电脑都能直接打开，不需要再转格式。
 */
@Service
@RequiredArgsConstructor
public class AdminReportService {

    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final ChatMessageRepository chatMessageRepository;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public byte[] buildDocx() {
        List<User> users = userRepository.findAllByOrderByIdAsc();
        List<ServiceOrder> orders = orderRepository.findAllByOrderByCreatedAtDesc();
        List<ChatMessage> chats = chatMessageRepository.findTop100ByOrderByIdDesc();

        DocxService doc = new DocxService();
        doc.title("校园接单服务平台 · 平台数据导出报告",
                "导出时间：" + FMT.format(LocalDateTime.now()) + "　　导出人：平台管理员");

        /* ---------- 一、平台概览 ---------- */
        long students = users.stream().filter(u -> u.isPlainUser()).count();
        long verified = users.stream().filter(User::isVerified).count();
        long completed = orders.stream().filter(o -> o.getStatus() == OrderStatus.COMPLETED).count();
        long pending = orders.stream().filter(o -> o.getStatus() == OrderStatus.PENDING).count();
        BigDecimal gmv = orders.stream().map(ServiceOrder::getReward)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal doneAmount = orders.stream()
                .filter(o -> o.getStatus() == OrderStatus.COMPLETED)
                .map(ServiceOrder::getReward).filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        doc.h1("一、平台概览");
        List<String[]> kv = new ArrayList<>();
        kv.add(new String[]{"注册用户", users.size() + " 人（学生 " + students + " 人，管理员 "
                + (users.size() - students) + " 人）"});
        kv.add(new String[]{"实名认证", verified + " 人已通过"});
        kv.add(new String[]{"订单总数", orders.size() + " 单（待接单 " + pending + " 单，已完成 " + completed + " 单）"});
        kv.add(new String[]{"报酬总额", "¥" + gmv.setScale(2, RoundingMode.HALF_UP).toPlainString()});
        kv.add(new String[]{"已完成金额", "¥" + doneAmount.setScale(2, RoundingMode.HALF_UP).toPlainString()});
        kv.add(new String[]{"沟通消息", chatMessageRepository.count() + " 条（下表列最近 100 条）"});
        doc.kvTable(kv);

        /* ---------- 二、用户信息 ---------- */
        doc.h1("二、用户信息（接单者 / 发布者 / 管理员）");
        List<String[]> uRows = new ArrayList<>();
        for (User u : users) {
            uRows.add(new String[]{
                    u.getUsername(),
                    nvl(u.getDisplayName()),
                    u.getGenderLabel(),
                    u.getUserTypeLabel(),
                    u.isVerified() ? "已实名" : "未实名",
                    String.valueOf(u.getCreditScore() == null ? 100 : u.getCreditScore()),
                    u.getStatus() == null ? "" : u.getStatus().getLabel(),
                    u.getCreatedText(),
                    u.getProfileUpdatedText()
            });
        }
        doc.table(new String[]{"账号", "昵称", "性别", "身份", "实名", "信用分", "状态", "注册时间", "资料最近修改"},
                uRows, new int[]{1500, 1500, 900, 1100, 1000, 1000, 1100, 2200, 2200});

        /* ---------- 三、订单交易明细 ---------- */
        doc.h1("三、订单交易明细");
        List<String[]> oRows = new ArrayList<>();
        for (ServiceOrder o : orders) {
            oRows.add(new String[]{
                    o.getOrderNo(),
                    o.getCategory() == null ? "" : o.getCategory().getName(),
                    nvl(o.getTitle()),
                    o.getPublisher() == null ? "" : nvl(o.getPublisher().getDisplayName()),
                    o.getAccepter() == null ? "待接单" : nvl(o.getAccepter().getDisplayName()),
                    "¥" + (o.getReward() == null ? "0.00" : o.getReward().setScale(2, RoundingMode.HALF_UP).toPlainString()),
                    o.getStatus() == null ? "" : o.getStatus().getLabel(),
                    o.getCreatedText(),
                    o.getCompletedText(),
                    o.getCancelReason() == null ? "" : o.getCancelReason()
            });
        }
        doc.table(new String[]{"订单号", "类型", "需求标题", "买家(发布者)", "卖家(接单者)", "报酬", "状态", "发布时间", "完成时间", "取消原因"},
                oRows, new int[]{1900, 900, 3000, 1300, 1300, 900, 900, 1800, 1800, 1500});

        /* ---------- 四、订单沟通记录 ---------- */
        doc.h1("四、订单沟通记录（最近 100 条）");
        List<String[]> cRows = new ArrayList<>();
        for (ChatMessage m : chats) {
            cRows.add(new String[]{
                    m.getOrder() == null ? "" : m.getOrder().getOrderNo(),
                    m.getOrder() == null ? "" : nvl(m.getOrder().getTitle()),
                    nvl(m.getSenderName()),
                    m.getSenderRoleLabel(),
                    nvl(m.getContent()),
                    m.getFullTimeText()
            });
        }
        doc.table(new String[]{"订单号", "订单标题", "发送人", "角色", "内容", "时间"},
                cRows, new int[]{1900, 3400, 1300, 1100, 5600, 1800});

        doc.text("说明：本报告由校园接单服务平台后台导出，数据与页面一致，可作为课程验收、答辩或对账材料。");
        return doc.toBytes();
    }

    /** 导出文件名 */
    public String fileName() {
        return "校园接单服务平台_数据导出_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm")) + ".docx";
    }

    private String nvl(String s) {
        return s == null ? "" : s;
    }
}
