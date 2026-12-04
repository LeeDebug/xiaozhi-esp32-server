package xiaozhi.modules.llm.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LlmConversationTitlesTest {

    @Test
    void fallbackUsesTheQuestionWhenTheModelDoesNotReturnATitle() {
        assertEquals("近24小时水线有没有缺水或冲洗", LlmConversationTitles.fallback("近24小时水线有没有缺水或冲洗异常？"));
    }

    @Test
    void blankQuestionKeepsAVisiblePlaceholder() {
        assertEquals("新对话", LlmConversationTitles.fallback("  ？？ "));
    }

    @Test
    void promptKeepsTheFirstQuestionAndAShortAnswer() {
        String prompt = LlmConversationTitles.forPrompt("目前有几台设备", "目前可见设备共 3 台。");
        assertTrue(prompt.contains("目前有几台设备"));
        assertTrue(prompt.contains("目前可见设备共 3 台。"));
    }
}
