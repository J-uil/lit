package com.campus.order.entity;

import com.campus.order.common.AuthStatus;
import com.campus.order.common.FaceCheckStatus;
import com.campus.order.common.Gender;
import com.campus.order.common.TimeUtil;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 实名认证申请：学生提交真实姓名、身份证号、学号、学生证照片，管理员审核。
 * 一个用户只保留一条最新申请记录（重复提交会覆盖并可重新审核）。
 */
@Data
@Entity
@Table(name = "t_realname_auth")
public class RealNameAuth {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(nullable = false, length = 40)
    private String realName;

    /** 身份证号（页面上脱敏展示） */
    @Column(nullable = false, length = 32)
    private String idCard;

    @Column(nullable = false, length = 32)
    private String studentNo;

    @Column(length = 60)
    private String college;

    /** 学生证/校园卡照片的访问路径 */
    @Column(length = 200)
    private String cardImage;

    /** 本人自拍照片（用于人脸比对与性别预测） */
    @Column(length = 200)
    private String faceImage;

    /** 人脸核验状态：通过 / 需人工复核 / 未通过 / 演示结果 */
    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    private FaceCheckStatus faceStatus;

    /** 人脸相似度，0~100 */
    private Double faceSimilarity;

    /** 人脸 AI 预测的性别（仅参考，需管理员确认） */
    @Enumerated(EnumType.STRING)
    @Column(length = 8)
    private Gender faceGender;

    /** 性别预测置信度，0~1 */
    private Double faceGenderScore;

    /** 管理员最终确认的性别 */
    @Enumerated(EnumType.STRING)
    @Column(length = 8)
    private Gender confirmedGender;

    /** 识别引擎名称 */
    @Column(length = 60)
    private String faceProvider;

    /** 人脸核验说明 */
    @Column(length = 300)
    private String faceDetail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AuthStatus status = AuthStatus.PENDING;

    /** 驳回原因 */
    @Column(length = 200)
    private String rejectReason;

    @Column(nullable = false)
    private LocalDateTime submitTime;

    private LocalDateTime auditTime;

    /** 审核人账号 */
    @Column(length = 32)
    private String auditor;

    @PrePersist
    void prePersist() {
        if (submitTime == null) {
            submitTime = LocalDateTime.now();
        }
        if (status == null) {
            status = AuthStatus.PENDING;
        }
    }

    public String getSubmitText() {
        return TimeUtil.full(submitTime);
    }

    public String getAuditText() {
        return TimeUtil.full(auditTime);
    }

    /** 身份证脱敏：保留前 4 位与后 4 位 */
    public String getMaskedIdCard() {
        if (idCard == null || idCard.length() < 8) {
            return "****";
        }
        return idCard.substring(0, 4) + "**********" + idCard.substring(idCard.length() - 4);
    }

    /** 姓名脱敏：只显示姓 */
    public String getMaskedRealName() {
        if (realName == null || realName.isEmpty()) {
            return "**";
        }
        return realName.substring(0, 1) + "**";
    }

    /* ---------- 人脸核验展示 ---------- */

    public boolean hasFaceCheck() {
        return faceStatus != null;
    }

    public String getFaceStatusLabel() {
        return faceStatus == null ? "未核验" : faceStatus.getLabel();
    }

    public String getFaceStatusColor() {
        return faceStatus == null ? "chip-gray" : faceStatus.getColor();
    }

    public String getFaceSimilarityText() {
        return faceSimilarity == null ? "—" : String.format("%.1f 分", faceSimilarity);
    }

    public String getFaceGenderLabel() {
        return faceGender == null ? Gender.UNKNOWN.getLabel() : faceGender.getLabel();
    }

    public String getFaceGenderScoreText() {
        return faceGenderScore == null ? "—" : String.format("%.0f%%", faceGenderScore * 100);
    }
}
