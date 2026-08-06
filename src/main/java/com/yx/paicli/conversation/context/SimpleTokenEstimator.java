package com.yx.paicli.conversation.context;

import com.yx.paicli.llm.model.ChatMessage;

/**
 * 基于字符范围比例的简易 Token 估算器。
 * <p>
 * 使用启发式规则估算 token 数量，无需外部 tokenizer 依赖：
 * <ul>
 *   <li>中文字符/标点 (CJK + 全角标点): ~1.5 chars/token</li>
 *   <li>英文/数字/其他: ~4 chars/token</li>
 *   <li>每条消息额外 +4 token 的角色/格式开销</li>
 *   <li>最终结果乘以 1.1 安全系数</li>
 * </ul>
 * 估算精度约 ±20%，通过安全系数提供缓冲。
 * </p>
 */
public class SimpleTokenEstimator implements TokenEstimator {

    private static final double CHINESE_CHARS_PER_TOKEN = 1.5;
    private static final double ENGLISH_CHARS_PER_TOKEN = 4.0;
    private static final int MESSAGE_OVERHEAD = 4;
    private static final double SAFETY_FACTOR = 1.1;

    @Override
    public int estimateTokens(ChatMessage message) {
        if (message == null || message.content() == null) {
            return 0;
        }

        String content = message.content();
        int chineseChars = 0;
        int otherChars = 0;

        for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            if (isChineseChar(c)) {
                chineseChars++;
            } else {
                otherChars++;
            }
        }

        double chineseTokens = chineseChars / CHINESE_CHARS_PER_TOKEN;
        double otherTokens = otherChars / ENGLISH_CHARS_PER_TOKEN;
        double totalTokens = (chineseTokens + otherTokens + MESSAGE_OVERHEAD) * SAFETY_FACTOR;

        return Math.max(1, (int) Math.ceil(totalTokens));
    }

    /**
     * 估算消息列表的总 token 数。
     */
    public int estimateTotalTokens(java.util.List<ChatMessage> messages) {
        return messages.stream()
                .mapToInt(this::estimateTokens)
                .sum();
    }

    /**
     * 判断字符是否为中文字符或中文/全角标点。
     */
    private boolean isChineseChar(char c) {
        return (c >= 0x4E00 && c <= 0x9FFF)   // CJK 统一汉字
                || (c >= 0x3400 && c <= 0x4DBF)   // CJK 扩展 A
                || (c >= 0x20000 && c <= 0x2A6DF) // CJK 扩展 B
                || (c >= 0xF900 && c <= 0xFAFF)   // CJK 兼容汉字
                || (c >= 0x3000 && c <= 0x303F)   // CJK 标点
                || (c >= 0xFF00 && c <= 0xFFEF)   // 全角 ASCII/标点
                || (c >= 0x2E80 && c <= 0x2EFF);  // CJK 部首补充
    }
}
