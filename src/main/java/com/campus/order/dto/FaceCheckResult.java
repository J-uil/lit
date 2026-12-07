package com.campus.order.dto;

import com.campus.order.common.FaceCheckStatus;
import com.campus.order.common.Gender;
import lombok.Data;

/**
 * 人脸核验结果：相似度 + 性别预测，仅作为管理员审核的参考依据。
 */
@Data
public class FaceCheckResult {

    private FaceCheckStatus status = FaceCheckStatus.MANUAL;
    /** 人脸比对得分，0~100 */
    private Double similarity;
    /** 人脸 AI 预测的性别 */
    private Gender gender = Gender.UNKNOWN;
    /** 性别预测的置信度，0~1 */
    private Double genderScore;
    /** 实际使用的识别引擎 */
    private String provider;
    /** 说明 / 异常原因 */
    private String detail;

    public static FaceCheckResult demo(Gender gender, Double similarity, String detail) {
        FaceCheckResult r = new FaceCheckResult();
        r.setStatus(FaceCheckStatus.DEMO);
        r.setGender(gender == null ? Gender.UNKNOWN : gender);
        r.setGenderScore(0.9);
        r.setSimilarity(similarity);
        r.setProvider("演示模式（未配置百度密钥）");
        r.setDetail(detail);
        return r;
    }

    public static FaceCheckResult manual(String provider, String detail) {
        FaceCheckResult r = new FaceCheckResult();
        r.setStatus(FaceCheckStatus.MANUAL);
        r.setProvider(provider);
        r.setDetail(detail);
        return r;
    }

    /** 相似度文案：后台/学生端统一展示 */
    public String getSimilarityText() {
        if (similarity == null) {
            return "—";
        }
        return String.format("%.1f 分", similarity);
    }

    /** 性别置信度文案 */
    public String getGenderScoreText() {
        if (genderScore == null) {
            return "—";
        }
        return String.format("%.0f%%", genderScore * 100);
    }
}
