package com.campus.order.common;

/**
 * 订单状态（贯穿“接单透明化”的完整生命周期）。
 *
 * PENDING   待接单  —— 发布者已发布，等待其他学生接单
 * ACCEPTED  已接单  —— 有人接单，尚未开始
 * IN_PROGRESS 进行中 —— 接单者已开始执行
 * SUBMITTED 待确认  —— 接单者提交完成，等待发布者确认
 * COMPLETED  已完成  —— 发布者确认（或超时自动确认）
 * CANCELLED  已取消
 * TIMEOUT    已超时  —— 超过截止时间仍无人接单
 */
public enum OrderStatus {
    PENDING("待接单", "orange"),
    ACCEPTED("已接单", "blue"),
    IN_PROGRESS("进行中", "blue"),
    SUBMITTED("待确认", "purple"),
    COMPLETED("已完成", "green"),
    CANCELLED("已取消", "gray"),
    TIMEOUT("已超时", "red");

    private final String label;
    private final String color;

    OrderStatus(String label, String color) {
        this.label = label;
        this.color = color;
    }

    public String getLabel() {
        return label;
    }

    public String getColor() {
        return color;
    }

    /** 是否处于“进行中”的可见状态（大厅里可接的单） */
    public boolean isOpen() {
        return this == PENDING;
    }
}
