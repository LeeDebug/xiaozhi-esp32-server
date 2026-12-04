package xiaozhi.modules.llm.service;

import org.apache.commons.lang3.StringUtils;

/**
 * 把一轮问答收成会话标题。模型没返回可用标题时，用问题本身截一段，保证列表上有名字。
 */
public final class LlmConversationTitles {

    static final int MAX_LENGTH = 15;

    private static final String PLACEHOLDER = "新对话";

    private LlmConversationTitles() {
    }

    public static String forPrompt(String question, String answer) {
        StringBuilder text = new StringBuilder();
        text.append("用户：").append(StringUtils.trimToEmpty(question));
        if (StringUtils.isNotBlank(answer)) {
            String brief = answer.trim().replaceAll("\\s+", " ");
            if (brief.length() > 200) {
                brief = brief.substring(0, 200);
            }
            text.append('\n').append("助手：").append(brief);
        }
        return text.toString();
    }

    public static String fallback(String question) {
        String text = StringUtils.trimToEmpty(question);
        text = text.replaceAll("[，。！？、：；''\"\"【】（）]", "");
        text = text.replaceAll("\\s+", " ").trim();
        if (text.length() > MAX_LENGTH) {
            text = text.substring(0, MAX_LENGTH);
        }
        return StringUtils.isBlank(text) ? PLACEHOLDER : text;
    }
}
