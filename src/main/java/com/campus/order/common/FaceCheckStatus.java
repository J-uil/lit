package com.campus.order.common;

/**
 * 人脸核验结果状态。
 * 说明：云端识别只给出“建议”，最终是否通过仍由管理员人工审核决定。
 */
public enum FaceCheckStatus {

    PASS("比对通过", "chip-green"),
    MANUAL("需人工复核", "chip-orange"),
    FAIL("比对未通过", "chip-red"),
    DEMO("演示结果", "chip-purple");

    private final String label;
    private final String color;

    FaceCheckStatus(String label, String color) {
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
