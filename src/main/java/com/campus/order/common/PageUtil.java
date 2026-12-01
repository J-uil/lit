package com.campus.order.common;

import org.springframework.data.domain.Page;

import java.util.ArrayList;
import java.util.List;

/**
 * 分页工具：模板里需要页码列表，这里统一算好。
 */
public final class PageUtil {

    private PageUtil() {
    }

    /** 生成页码列表（最多显示当前页前后各 2 页） */
    public static <T> List<Integer> numbers(Page<T> page) {
        List<Integer> result = new ArrayList<>();
        if (page == null || page.getTotalPages() == 0) {
            return result;
        }
        int current = page.getNumber();
        int total = page.getTotalPages();
        int start = Math.max(0, current - 2);
        int end = Math.min(total - 1, current + 2);
        for (int i = start; i <= end; i++) {
            result.add(i);
        }
        return result;
    }
}
