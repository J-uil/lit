package com.campus.order.common;

/**
 * 举报处理状态。
 */
public enum ReportStatus {
    PENDING("待处理", "orange"),
    HANDLED("已处理", "green"),
    REJECTED("已驳回", "gray");

    private final String label;
    private final String color;

    ReportStatus(String label, String color) {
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
