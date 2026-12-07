package com.campus.order.entity;

import com.campus.order.common.Gender;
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

    /** 性别：注册或资料页选择，仅用于买家 / 卖家卡片上的展示 */
    @Enumerated(EnumType.STRING)
    @Column(length = 8)
    private Gender gender = Gender.UNKNOWN;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Role role = Role.STUDENT;

    /**
     * 超级管理员：拥有全部管理员权限，另外可以任命 / 撤销其他管理员。
     * 只有 role = ADMIN 的账号才可能为 true。
     */
    @Column(nullable = false)
    private boolean superAdmin = false;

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

    /** 性别是否经过实名审核确认（人脸预测仅作参考，需管理员确认） */
    @Column(nullable = false)
    private boolean genderVerified = false;

    private LocalDateTime genderVerifiedAt;

    /** 信用分：100 分为满分，违约扣分 */
    @Column(nullable = false)
    private Integer creditScore = 100;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private UserStatus status = UserStatus.ACTIVE;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime lastLoginAt;

    /**
     * 最近一次修改个人资料（昵称 / 手机号 / 性别）的时间。
     * 接单者与发布者的资料有 15 天冷静期：改过一次后，15 天内不能再改。
     */
    private LocalDateTime profileUpdatedAt;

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
        if (gender == null) {
            gender = Gender.UNKNOWN;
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

    /** 学号脱敏展示：隐藏后三位，保留年级与前序序号；无学号返回空串 */
    public String getMaskedStudentNo() {
        String no = studentNo == null ? "" : studentNo.trim();
        if (no.isEmpty()) {
            return "";
        }
        if (no.length() <= 3) {
            return "***";
        }
        return no.substring(0, no.length() - 3) + "***";
    }

    /** 身份文案：接单者 / 发布者；老数据没填过时兜底显示“未设置” */
    public String getUserTypeLabel() {
        if (superAdmin) {
            return "超级管理员";
        }
        if (role == Role.ADMIN) {
            return "管理员";
        }
        return userType == null ? "未设置" : userType.getLabel();
    }

    /** 聊天 / 列表里的身份标签，超管、管理员、发布者、接单者四类 */
    public String getIdentityLabel() {
        return getUserTypeLabel();
    }

    /** 身份标签配色：超管紫、管理员蓝、接单者橙、发布者绿 */
    public String getIdentityColor() {
        if (superAdmin) {
            return "chip-purple";
        }
        if (role == Role.ADMIN) {
            return "chip-blue";
        }
        return userType == UserType.TAKER ? "chip-orange" : "chip-green";
    }

    /* ---------- 性别展示（页面上统一用这三个方法，避免模板里判空） ---------- */

    public String getGenderLabel() {
        return gender == null ? Gender.UNKNOWN.getLabel() : gender.getLabel();
    }

    public String getGenderSymbol() {
        return gender == null ? Gender.UNKNOWN.getSymbol() : gender.getSymbol();
    }

    public String getGenderColor() {
        return gender == null ? Gender.UNKNOWN.getColor() : gender.getColor();
    }

    /** 未设置性别时不显示徽章，避免每张卡片都挂一个灰色“未设置” */
    public boolean isGenderSet() {
        return gender != null && gender != Gender.UNKNOWN;
    }

    /** 性别认证徽章文案 */
    public String getGenderVerifiedLabel() {
        return genderVerified ? "性别已认证" : "性别未认证";
    }

    public String getGenderVerifiedColor() {
        return genderVerified ? "chip-green" : "chip-gray";
    }

    /** 是否属于“接单者 / 发布者”这两类普通用户（这类账号不出现后台管理入口） */
    public boolean isPlainUser() {
        return role != Role.ADMIN;
    }

    public String getCreatedText() {
        return TimeUtil.full(this.createdAt);
    }

    /* ---------- 资料修改 15 天冷静期 ---------- */

    /** 冷静期天数 */
    public static final int PROFILE_COOLDOWN_DAYS = 15;

    /** 还剩几天才能再次修改；0 表示现在就可以改 */
    public int getProfileCooldownLeftDays() {
        if (profileUpdatedAt == null) {
            return 0;
        }
        LocalDateTime next = profileUpdatedAt.plusDays(PROFILE_COOLDOWN_DAYS);
        if (!LocalDateTime.now().isBefore(next)) {
            return 0;
        }
        // 不足一天也按一天算，避免显示“还剩 0 天”却不能改
        long hours = java.time.Duration.between(LocalDateTime.now(), next).toHours();
        return (int) Math.max(1, Math.ceil(hours / 24.0));
    }

    /** 是否处于冷静期，资料锁定 */
    public boolean isProfileLocked() {
        return getProfileCooldownLeftDays() > 0;
    }

    /** 下次可修改的日期文案 */
    public String getNextProfileUpdateText() {
        if (profileUpdatedAt == null) {
            return "现在可以修改";
        }
        return TimeUtil.full(profileUpdatedAt.plusDays(PROFILE_COOLDOWN_DAYS));
    }

    /** 最近一次修改时间文案 */
    public String getProfileUpdatedText() {
        return profileUpdatedAt == null ? "尚未修改过" : TimeUtil.full(profileUpdatedAt);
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
