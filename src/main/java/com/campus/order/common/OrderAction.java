package com.campus.order.common;

/**
 * 订单操作动作。每一次动作都会写入一条订单日志（t_order_log），
 * 从而保证“谁在什么时间做了什么”全程可查、可追溯。
 */
public enum OrderAction {
    CREATE("发布需求"),
    ACCEPT("接单"),
    START("开始执行"),
    SUBMIT("提交完成"),
    CONFIRM("确认完成"),
    AUTO_CONFIRM("超时自动确认"),
    CANCEL("取消订单"),
    ADMIN_CANCEL("管理员强制取消"),
    VIOLATION("违约记录"),
    TIMEOUT("订单超时");

    private final String label;

    OrderAction(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
