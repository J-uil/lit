package com.campus.order.common;

/**
 * 好友关系状态（一个方向存一条记录：谁发起、谁接收）。
 *
 * PENDING  待对方同意
 * ACCEPTED 已成为好友，可以私聊
 * REJECTED 被拒绝（之后还可以再次申请）
 */
public enum FriendStatus {
    PENDING("待同意"),
    ACCEPTED("已通过"),
    REJECTED("已拒绝");

    private final String label;

    FriendStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
