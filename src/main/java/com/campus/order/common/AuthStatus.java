package com.campus.order.common;

/**
 * 实名认证状态。
 * NONE：未提交；PENDING：待审核；APPROVED：已通过；REJECTED：已驳回。
 */
public enum AuthStatus {
    NONE("未认证", "gray"),
    PENDING("待审核", "orange"),
    APPROVED("已认证", "green"),
    REJECTED("已驳回", "red");

    private final String label;
    /** 前端标签颜色：gray / orange / green / red / blue */
    private final String color;

    AuthStatus(String label, String color) {
        this.label = label;
        this.color = color;
    }

    public String getLabel() {
        return label;
    }

    public String getColor() {
        return color;
    }
}
