package com.campus.order.common;

/**
 * 意向订单状态（买家发起意向 → 卖家确认/拒绝 → 买家确认完成 → 取消）。
 *
 * INTENT     意向中：买家已发起，等待卖家确认
 * CONFIRMED  已确认：卖家确认，商品被预留
 * REJECTED   已拒绝：卖家拒绝该意向
 * COMPLETED  已完成：买家确认收货/完成，交易闭环
 * CANCELLED  已取消：买家/卖家取消、超时自动取消，或竞态中被其他订单挤掉
 */
public enum TradeOrderStatus {

    INTENT("意向中", "orange"),
    CONFIRMED("已确认", "blue"),
    REJECTED("已拒绝", "gray"),
    COMPLETED("已完成", "green"),
    CANCELLED("已取消", "red");

    private final String label;
    private final String color;

    TradeOrderStatus(String label, String color) {
        this.label = label;
        this.color = color;
    }

    public String getLabel() {
        return label;
    }

    public String getColor() {
        return color;
    }

    /** 是否仍处于进行中（未结束）：用于查重、鉴权与超时扫描 */
    public boolean isActive() {
        return this == INTENT || this == CONFIRMED;
    }
}
