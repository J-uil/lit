package com.campus.order.common;

/**
 * 违约（逃单）类型。
 */
public enum ViolationType {
    ACCEPTER_ABANDON("接单后放弃（逃单）"),
    PUBLISHER_ABANDON("发布者中途取消"),
    TIMEOUT("超时未处理"),
    FAKE_ORDER("虚假/违规需求");

    private final String label;

    ViolationType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
