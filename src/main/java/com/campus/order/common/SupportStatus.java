package com.campus.order.common;

/** 客服会话状态 */
public enum SupportStatus {

    OPEN("进行中", "chip-green"),
    CLOSED("已结束", "chip-gray");

    private final String label;
    private final String color;

    SupportStatus(String label, String color) {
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
