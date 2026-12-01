package com.campus.order.common;

/**
 * 用户角色。
 * STUDENT：学生（既能发布需求，也能接单）
 * ADMIN：管理员（后台管理）
 */
public enum Role {
    STUDENT("学生"),
    ADMIN("管理员");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
