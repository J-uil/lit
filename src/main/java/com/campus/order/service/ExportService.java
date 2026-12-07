package com.campus.order.service;

import com.campus.order.entity.ServiceOrder;
import com.campus.order.entity.User;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * 交易明细导出：把订单列表拼成 CSV（带 UTF-8 BOM，Excel / WPS 双击不乱码）。
 * 文件由浏览器下载到访问者自己的电脑，不落在服务器上。
 */
@Service
public class ExportService {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final String[] HEAD = {
            "订单号", "服务类型", "需求标题", "买家(发布者)", "买家性别",
            "卖家(接单者)", "卖家性别", "报酬(元)", "订单状态",
            "发布时间", "截止时间", "接单时间", "提交时间", "完成时间",
            "取消时间", "取消原因", "完成说明", "浏览次数"
    };

    /** 学生端：我发布的 + 我接的，多一列「我的角色」 */
    public byte[] studentCsv(List<ServiceOrder> published, List<ServiceOrder> accepted) {
        record Item(ServiceOrder order, String role) {
        }
        List<Item> items = new ArrayList<>();
        published.forEach(o -> items.add(new Item(o, "我发布的")));
        accepted.forEach(o -> items.add(new Item(o, "我接的单")));
        // 按发布时间倒序，方便对账
        items.sort(Comparator.comparing((Item i) -> i.order().getCreatedAt(),
                Comparator.nullsLast(Comparator.naturalOrder())).reversed());

        List<String[]> rows = new ArrayList<>();
        items.forEach(i -> rows.add(withRole(row(i.order()), i.role())));

        List<String> head = new ArrayList<>(Arrays.asList(HEAD));
        head.add(1, "我的角色");
        return toCsv(head.toArray(new String[0]), rows);
    }

    /** 后台：全量交易明细 */
    public byte[] adminCsv(List<ServiceOrder> orders) {
        List<String[]> rows = new ArrayList<>();
        orders.forEach(o -> rows.add(row(o)));
        return toCsv(HEAD, rows);
    }

    /** 一行数据（不含「我的角色」列） */
    private String[] row(ServiceOrder o) {
        User buyer = o.getPublisher();
        User seller = o.getAccepter();
        return new String[]{
                nvl(o.getOrderNo()),
                o.getCategory() == null ? "" : nvl(o.getCategory().getName()),
                nvl(o.getTitle()),
                buyer == null ? "" : nvl(buyer.getDisplayName()),
                gender(buyer),
                seller == null ? "待接单" : nvl(seller.getDisplayName()),
                gender(seller),
                o.getReward() == null ? "0.00" : o.getReward().setScale(2, RoundingMode.HALF_UP).toPlainString(),
                o.getStatus() == null ? "" : o.getStatus().getLabel(),
                time(o.getCreatedAt()), time(o.getDeadline()), time(o.getAcceptedAt()),
                time(o.getSubmittedAt()), time(o.getCompletedAt()), time(o.getCancelledAt()),
                nvl(o.getCancelReason()), nvl(o.getFinishProof()),
                o.getViewCount() == null ? "0" : String.valueOf(o.getViewCount())
        };
    }

    private String[] withRole(String[] base, String role) {
        List<String> list = new ArrayList<>(Arrays.asList(base));
        list.add(1, role);
        return list.toArray(new String[0]);
    }

    /**
     * 生成 CSV 字节：BOM + 表头 + 数据。
     * 字段里的逗号、引号会按 RFC4180 转义；换行替换为空格，保证一行一条记录。
     */
    private byte[] toCsv(String[] head, List<String[]> rows) {
        StringBuilder sb = new StringBuilder("\uFEFF");
        appendLine(sb, head);
        rows.forEach(r -> appendLine(sb, r));
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private void appendLine(StringBuilder sb, String[] cells) {
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(escape(cells[i]));
        }
        sb.append("\r\n");
    }

    private String escape(String v) {
        String s = v == null ? "" : v.replace("\r", " ").replace("\n", " ").trim();
        if (s.contains(",") || s.contains("\"") || s.startsWith(" ") || s.endsWith(" ")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    private String gender(User u) {
        if (u == null || u.getGender() == null) {
            return "未设置";
        }
        return switch (u.getGender()) {
            case MALE -> "男";
            case FEMALE -> "女";
            default -> "未设置";
        };
    }

    private String time(LocalDateTime t) {
        return t == null ? "" : FMT.format(t);
    }

    private String nvl(String s) {
        return s == null ? "" : s;
    }

    /** 下载文件名，带导出时间 */
    public String fileName(String prefix) {
        return prefix + "_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm")) + ".csv";
    }

    /** 金额合计，可用于导出提示 */
    public BigDecimal sum(List<ServiceOrder> orders) {
        return orders.stream()
                .map(ServiceOrder::getReward)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
