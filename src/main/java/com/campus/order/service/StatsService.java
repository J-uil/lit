package com.campus.order.service;

import com.campus.order.common.AuthStatus;
import com.campus.order.common.OrderStatus;
import com.campus.order.common.ReportStatus;
import com.campus.order.common.UserStatus;
import com.campus.order.entity.ServiceOrder;
import com.campus.order.repository.BrowseHistoryRepository;
import com.campus.order.repository.OrderRepository;
import com.campus.order.repository.ReportRepository;
import com.campus.order.repository.UserRepository;
import com.campus.order.repository.ViolationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 后台数据统计：仪表盘卡片 + ECharts 图表数据。
 */
@Service
@RequiredArgsConstructor
public class StatsService {

    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final BrowseHistoryRepository browseRepository;
    private final ViolationRepository violationRepository;
    private final ReportRepository reportRepository;
    private final com.campus.order.repository.RealNameAuthRepository authRepository;

    public Map<String, Object> dashboard() {
        Map<String, Object> data = new LinkedHashMap<>();

        /* ---------- 顶部统计卡片 ---------- */
        data.put("totalUsers", userRepository.count());
        data.put("verifiedUsers", userRepository.countByVerifiedTrue());
        data.put("bannedUsers", userRepository.countByStatus(UserStatus.BANNED));
        data.put("totalOrders", orderRepository.count());
        data.put("pendingOrders", orderRepository.countByStatus(OrderStatus.PENDING));
        data.put("completedOrders", orderRepository.countByStatus(OrderStatus.COMPLETED));
        data.put("totalViews", browseRepository.sumViewTimes());
        data.put("pendingAuths", authRepository.countByStatus(AuthStatus.PENDING));
        data.put("pendingReports", reportRepository.countByStatus(ReportStatus.PENDING));
        data.put("totalViolations", violationRepository.count());

        LocalDateTime todayStart = LocalDate.now().atStartOfDay();
        data.put("todayOrders", orderRepository.countByCreatedAtBetween(todayStart, LocalDateTime.now().plusDays(1)));
        data.put("todayCompleted", orderRepository.countByStatusAndCreatedAtBetween(
                OrderStatus.COMPLETED, todayStart, LocalDateTime.now().plusDays(1)));

        /* ---------- 图表 1：订单状态分布 ---------- */
        List<Map<String, Object>> statusChart = new ArrayList<>();
        for (OrderStatus status : OrderStatus.values()) {
            long count = orderRepository.countByStatus(status);
            if (count > 0) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("name", status.getLabel());
                item.put("value", count);
                statusChart.add(item);
            }
        }
        data.put("statusChart", statusChart);

        /* ---------- 图表 2：服务类型占比 ---------- */
        List<Map<String, Object>> categoryChart = new ArrayList<>();
        for (Object[] row : orderRepository.countGroupByCategory()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", row[0]);
            item.put("value", row[1]);
            categoryChart.add(item);
        }
        data.put("categoryChart", categoryChart);

        /* ---------- 资金流动：按状态汇总金额 → 饼图 ---------- */
        // 先给每个状态准备 0，避免图表缺项
        Map<OrderStatus, BigDecimal> statusMoney = new LinkedHashMap<>();
        for (OrderStatus s : OrderStatus.values()) {
            statusMoney.put(s, BigDecimal.ZERO);
        }
        for (Object[] row : orderRepository.sumRewardGroupByStatus()) {
            statusMoney.put((OrderStatus) row[0], toMoney(row[1]));
        }
        BigDecimal totalMoney = BigDecimal.ZERO;
        for (BigDecimal v : statusMoney.values()) {
            totalMoney = totalMoney.add(v);
        }

        // 把 7 个状态合并成 4 个“资金流向”口径
        BigDecimal settled = statusMoney.get(OrderStatus.COMPLETED);                    // 已结算
        BigDecimal inTransit = statusMoney.get(OrderStatus.ACCEPTED)
                .add(statusMoney.get(OrderStatus.IN_PROGRESS))
                .add(statusMoney.get(OrderStatus.SUBMITTED));                            // 在途（已接单未确认）
        BigDecimal waiting = statusMoney.get(OrderStatus.PENDING);                       // 待成交（悬赏中）
        BigDecimal lost = statusMoney.get(OrderStatus.CANCELLED)
                .add(statusMoney.get(OrderStatus.TIMEOUT));                             // 流失（取消 / 超时）

        data.put("fundTotal", totalMoney);
        data.put("fundSettled", settled);
        data.put("fundInTransit", inTransit);
        data.put("fundWaiting", waiting);
        data.put("fundLost", lost);
        // 已结算率 / 流失率，给 KPI 卡片做小字说明
        data.put("settledRate", percent(settled, totalMoney));
        data.put("lostRate", percent(lost, totalMoney));

        List<Map<String, Object>> fundChart = new ArrayList<>();
        fundChart.add(fundItem("已结算", settled, totalMoney));
        fundChart.add(fundItem("在途资金", inTransit, totalMoney));
        fundChart.add(fundItem("待成交", waiting, totalMoney));
        fundChart.add(fundItem("已流失", lost, totalMoney));
        data.put("fundChart", fundChart);

        /* ---------- 每一行资金占比：按服务分类 → 柱形图 ---------- */
        List<Map<String, Object>> categoryFundChart = new ArrayList<>();
        for (Object[] row : orderRepository.sumRewardGroupByCategory()) {
            Map<String, Object> item = new LinkedHashMap<>();
            BigDecimal money = toMoney(row[1]);
            item.put("name", row[0]);
            item.put("value", money);
            item.put("count", row[2]);
            item.put("percent", percent(money, totalMoney));
            categoryFundChart.add(item);
        }
        data.put("categoryFundChart", categoryFundChart);

        /* ---------- 图表 3：近 7 天订单量 ---------- */        List<String> dayLabels = new ArrayList<>();
        List<Long> dayValues = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate day = LocalDate.now().minusDays(i);
            LocalDateTime start = day.atStartOfDay();
            LocalDateTime end = start.plusDays(1);
            dayLabels.add((day.getMonthValue()) + "/" + day.getDayOfMonth());
            dayValues.add(orderRepository.countByCreatedAtBetween(start, end));
        }
        data.put("dayLabels", dayLabels);
        data.put("dayValues", dayValues);

        /* ---------- 热门订单（按浏览记录） ---------- */
        List<Map<String, Object>> hotOrders = new ArrayList<>();
        for (Object[] row : browseRepository.findHotOrders(PageRequest.of(0, 6))) {
            ServiceOrder order = (ServiceOrder) row[0];
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("order", order);
            item.put("views", row[1]);
            hotOrders.add(item);
        }
        data.put("hotOrders", hotOrders);

        return data;
    }

    /* ==================== 资金统计的小工具 ==================== */

    /** 数据库返回的 sum() 可能是 BigDecimal / Double / Long，统一转成两位小数金额 */
    private BigDecimal toMoney(Object raw) {
        if (raw == null) {
            return BigDecimal.ZERO;
        }
        if (raw instanceof BigDecimal bd) {
            return bd.setScale(2, RoundingMode.HALF_UP);
        }
        if (raw instanceof Number n) {
            return BigDecimal.valueOf(n.doubleValue()).setScale(2, RoundingMode.HALF_UP);
        }
        return new BigDecimal(raw.toString()).setScale(2, RoundingMode.HALF_UP);
    }

    /** 占比（百分数，保留 1 位小数）；总额为 0 时返回 0 */
    private BigDecimal percent(BigDecimal part, BigDecimal total) {
        if (total == null || total.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        return part.multiply(BigDecimal.valueOf(100))
                .divide(total, 1, RoundingMode.HALF_UP);
    }

    /** 饼图单项：名称 + 金额（数值型，供 ECharts 直接使用）+ 占比 */
    private Map<String, Object> fundItem(String name, BigDecimal money, BigDecimal total) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("name", name);
        item.put("value", money);
        item.put("percent", percent(money, total));
        return item;
    }
}
