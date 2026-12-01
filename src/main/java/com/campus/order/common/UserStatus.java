package com.campus.order.common;

/**
 * 账号状态。
 * ACTIVE：正常；BANNED：封禁（不能发布、接单、评论）
 */
public enum UserStatus {
    ACTIVE("正常"),
    BANNED("已封禁");

    private final String label;

    UserStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
