package com.campus.order.common;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 时间格式化工具：页面统一显示格式，避免在 Thymeleaf 里依赖额外方言。
 */
public final class TimeUtil {

    private static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("MM-dd HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter MD = DateTimeFormatter.ofPattern("MM-dd");

    private TimeUtil() {
    }

    public static String full(LocalDateTime t) {
        return t == null ? "" : t.format(FULL);
    }

    public static String shortTime(LocalDateTime t) {
        return t == null ? "" : t.format(SHORT);
    }

    public static String date(LocalDateTime t) {
        return t == null ? "" : t.format(DATE);
    }

    public static String monthDay(LocalDateTime t) {
        return t == null ? "" : t.format(MD);
    }
}
