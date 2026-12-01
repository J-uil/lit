package com.campus.order.common;

/**
 * 平台身份（与学生 / 管理员的 role 无关，只用来区分这个账号更偏“接单”还是“发单”）。
 * role 决定有没有后台管理权限，userType 只决定界面上怎么称呼他。
 */
public enum UserType {
    TAKER("接单者", "有空就接单：代拿、代跑腿、代写、代处理都能接"),
    PUBLISHER("发布者", "有需求就发单：写明报酬与截止时间，等同学来接");

    private final String label;
    private final String hint;

    UserType(String label, String hint) {
        this.label = label;
        this.hint = hint;
    }

    public String getLabel() {
        return label;
    }

    public String getHint() {
        return hint;
    }

    /** 容错解析：前端传错值时不抛异常，交给调用方兜底 */
    public static UserType parse(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return UserType.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
