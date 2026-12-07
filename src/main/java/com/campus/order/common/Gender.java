package com.campus.order.common;

/**
 * 性别：只用于页面上的身份标签展示（买家 / 卖家卡片、聊天消息旁），
 * 不参与任何业务判断，也不做强制校验，未填写时按“未设置”处理。
 */
public enum Gender {

    MALE("男", "♂", "chip-blue"),
    FEMALE("女", "♀", "chip-pink"),
    UNKNOWN("未设置", "·", "chip-gray");

    private final String label;
    private final String symbol;
    private final String color;

    Gender(String label, String symbol, String color) {
        this.label = label;
        this.symbol = symbol;
        this.color = color;
    }

    public String getLabel() {
        return label;
    }

    public String getSymbol() {
        return symbol;
    }

    /** 对应的标签颜色（app.css 里的 chip-xxx） */
    public String getColor() {
        return color;
    }

    /** 下拉框 / 单选框文案：♂ 男 */
    public String getText() {
        return symbol + " " + label;
    }

    /** 容错解析：前端没传或传错时返回 null，由调用方决定兜底值 */
    public static Gender parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Gender.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
