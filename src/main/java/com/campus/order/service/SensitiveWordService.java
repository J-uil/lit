package com.campus.order.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 聊天敏感词检测：默认只标记预警，不拦截发送；可在配置里改成 BLOCK 直接拦截。
 */
@Service
public class SensitiveWordService {

    @Value("${campus.chat.sensitive-words:}")
    private String sensitiveWords;

    @Value("${campus.chat.sensitive-action:MARK}")
    private String action;

    /** 返回命中的敏感词列表 */
    public List<String> hits(String content) {
        List<String> result = new ArrayList<>();
        if (content == null || content.isBlank() || sensitiveWords == null || sensitiveWords.isBlank()) {
            return result;
        }
        String lower = content.toLowerCase(Locale.ROOT);
        for (String word : sensitiveWords.split(",")) {
            String w = word.trim().toLowerCase(Locale.ROOT);
            if (!w.isEmpty() && lower.contains(w)) {
                result.add(word.trim());
            }
        }
        return result;
    }

    /** 命中文案，写入 ChatMessage.hitWords */
    public String joinHits(List<String> hits) {
        return hits == null || hits.isEmpty() ? null : String.join(",", hits);
    }

    /** 是否配置为直接拦截 */
    public boolean isBlockMode() {
        return "BLOCK".equalsIgnoreCase(action == null ? "" : action.trim());
    }
}
