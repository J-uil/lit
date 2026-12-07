package com.campus.order.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 定时任务：
 * 1）每 10 分钟检查一次超时未接单的订单 → 标记超时；
 * 2）每 10 分钟检查接单者提交满 24 小时仍未确认的订单 → 自动确认，防止恶意拖欠。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ScheduledTaskService {

    private final OrderService orderService;
    private final TradeOrderService tradeOrderService;

    @Scheduled(initialDelay = 60000, fixedDelay = 600000)
    public void handleTimeoutAndAutoConfirm() {
        int timeout = orderService.markTimeoutOrders();
        int autoConfirm = orderService.autoConfirmOrders();
        if (timeout > 0 || autoConfirm > 0) {
            log.info("定时任务：超时订单 {} 条，自动确认 {} 条", timeout, autoConfirm);
        }
    }

    /**
     * 意向订单超时扫描：每 10 分钟（fixedRate 600000ms）一次，
     * 自动取消超过 48 小时仍未被卖家确认的意向单。
     */
    @Scheduled(fixedRate = 600000)
    public void autoCancelExpiredTradeOrders() {
        tradeOrderService.autoCancelExpiredIntents();
    }
}
