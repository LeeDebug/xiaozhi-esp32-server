package xiaozhi.modules.llm.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import xiaozhi.common.exception.RenException;
import xiaozhi.modules.llm.dto.LlmChatMessageDTO;

/**
 * 把前端传来的多轮消息收成可发给大模型的 user/assistant 序列。
 * 丢弃 system、tool 等角色，避免把客户端写成系统提示词。
 */
public final class LlmChatMessageSanitizer {

    public static final int MAX_MESSAGES = 30;
    public static final int MAX_CONTENT_CHARS = 4000;
    public static final int MAX_TOTAL_CHARS = 24000;

    private LlmChatMessageSanitizer() {
    }

    public static List<Map<String, String>> sanitize(List<LlmChatMessageDTO> raw) {
        if (raw == null || raw.isEmpty()) {
            throw new RenException("请输入对话内容");
        }

        List<Map<String, String>> cleaned = new ArrayList<>();
        for (LlmChatMessageDTO item : raw) {
            if (item == null) {
                continue;
            }
            String role = item.getRole() == null ? "" : item.getRole().trim().toLowerCase();
            if (!"user".equals(role) && !"assistant".equals(role)) {
                continue;
            }
            String content = item.getContent() == null ? "" : item.getContent().trim();
            if (content.isEmpty()) {
                continue;
            }
            if (content.length() > MAX_CONTENT_CHARS) {
                content = content.substring(0, MAX_CONTENT_CHARS);
            }
            Map<String, String> message = new LinkedHashMap<>();
            message.put("role", role);
            message.put("content", content);
            cleaned.add(message);
        }

        if (cleaned.size() > MAX_MESSAGES) {
            cleaned = new ArrayList<>(cleaned.subList(cleaned.size() - MAX_MESSAGES, cleaned.size()));
        }

        int total = 0;
        for (Map<String, String> message : cleaned) {
            total += message.get("content").length();
        }
        while (cleaned.size() > 1 && total > MAX_TOTAL_CHARS) {
            total -= cleaned.remove(0).get("content").length();
        }

        if (cleaned.isEmpty() || !"user".equals(cleaned.get(cleaned.size() - 1).get("role"))) {
            throw new RenException("请先输入你的问题");
        }
        return cleaned;
    }
}
