package com.campus.order.entity;

import com.campus.order.common.Role;
import com.campus.order.common.TimeUtil;
import com.campus.order.common.UserStatus;
import com.campus.order.common.UserType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户表：学生与管理员共用一张表，用 role 区分。
 * 关键字段：
 *  - verified：是否实名认证通过（未认证不能发布/接单）
 *  - creditScore：信用分，初始 100，违约扣分，低于 60 限制接单
 */
@Data
@Entity
@Table(name = "t_user")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 登录账号（唯一） */
    @Column(nullable = false, unique = true, length = 32)
    private String username;

    /** BCrypt 加密后的密码 */
    @Column(nullable = false, length = 100)
    private String password;

    /** 昵称 */
    @Column(length = 40)
    private String nickname;

    /** 手机号 */
    @Column(length = 20)
    private String phone;

    /** 头像访问路径，如 /uploads/xxx.jpg；为空时页面用昵称首字占位 */
    @Column(length = 255)
    private String avatar;

    /** 学号（注册时填写，实名认证可再校验） */
    @Column(length = 32)
    private String studentNo;

    /** 所在学院 */
    @Column(length = 60)
    private String college;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Role role = Role.STUDENT;

    /**
     * 平台身份：接单者 / 发布者。
     * 与 role 是两件事——role 决定有没有后台管理权限，userType 只决定界面上的身份标签。
     * 接单者与发布者都不显示后台管理入口。
     */
    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    private UserType userType = UserType.PUBLISHER;

    /** 是否已通过实名认证 */
    @Column(nullable = false)
    private boolean verified = false;

    /** 信用分：100 分为满分，违约扣分 */
    @Column(nullable = false)
    private Integer creditScore = 100;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private UserStatus status = UserStatus.ACTIVE;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime lastLoginAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (creditScore == null) {
            creditScore = 100;
        }
        if (role == null) {
            role = Role.STUDENT;
        }
        if (userType == null) {
            userType = UserType.PUBLISHER;
        }
        if (status == null) {
            status = UserStatus.ACTIVE;
        }
    }

    /** 页面显示用的名字：优先昵称，其次账号 */
    public String getDisplayName() {
        return (nickname != null && !nickname.isBlank()) ? nickname : username;
    }

    /** 头像文字：取昵称/账号首字 */
    public String getAvatarText() {
        String name = getDisplayName();
        return name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
    }

    /** 身份文案：接单者 / 发布者；老数据没填过时兜底显示“未设置” */
    public String getUserTypeLabel() {
        if (role == Role.ADMIN) {
            return "管理员";
        }
        return userType == null ? "未设置" : userType.getLabel();
    }

    /** 是否属于“接单者 / 发布者”这两类普通用户（这类账号不出现后台管理入口） */
    public boolean isPlainUser() {
        return role != Role.ADMIN;
    }

    public String getCreatedText() {
        return TimeUtil.full(this.createdAt);
    }

    /** 信用等级文案 */
    public String getCreditLevel() {
        int score = creditScore == null ? 0 : creditScore;
        if (score >= 90) {
            return "信用优秀";
        } else if (score >= 75) {
            return "信用良好";
        } else if (score >= 60) {
            return "信用一般";
        }
        return "信用较差（限制接单）";
    }
}
