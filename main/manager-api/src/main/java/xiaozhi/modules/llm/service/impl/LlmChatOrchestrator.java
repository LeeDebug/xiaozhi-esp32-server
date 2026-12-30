package xiaozhi.modules.llm.service.impl;

import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import xiaozhi.modules.llm.dto.LlmChatMessageDTO;
import xiaozhi.modules.llm.service.LLMService;
import xiaozhi.modules.llm.service.LlmChatIntent;
import xiaozhi.modules.llm.service.LlmChatIntentParser;
import xiaozhi.modules.llm.service.LlmMetricDictionary;
import xiaozhi.modules.llm.service.LlmDataReadResult;
import xiaozhi.modules.llm.vo.LlmChatReplyVO;

/**
 * 先判断要不要查数，再把只读摘要交给默认主语言模型。普通闲聊不查库。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LlmChatOrchestrator {

    private final LLMService llmService;
    private final LlmDataReadService dataReadService;
    private final LlmChatPromptService promptService;

    public LlmChatReplyVO reply(List<LlmChatMessageDTO> messages) {
        String question = questionOf(messages);
        LlmChatIntent intent = classify(question);
        String dataContext = null;
        LlmDataReadResult read = null;
        if (!intent.domains().isEmpty()) {
            try {
                read = dataReadService.read(intent);
                if (StringUtils.isNotBlank(read.digest())) {
                    dataContext = promptService.dataInstruction() + "\n" + read.digest();
                }
            } catch (Exception e) {
                log.error("读取对话分析数据失败", e);
                dataContext = promptService.dataInstruction() + "\n数据查询失败。请告诉用户暂时无法读取系统数据，不要编造数值。";
                read = new LlmDataReadResult(dataContext, List.of(failedSource()));
            }
        }
        LlmChatReplyVO reply = llmService.chat(messages, dataContext);
        if (read != null) {
            reply.setSources(read.sources());
        }
        return reply;
    }

    private LlmChatIntent classify(String question) {
        if (StringUtils.isBlank(question)) {
            return LlmChatIntent.none();
        }
        LlmChatIntent keywords = LlmChatIntentParser.fromKeywords(question);
        try {
            String raw = llmService.complete(promptService.classifyPrompt(), question);
            LlmChatIntent parsed = LlmChatIntentParser.parse(raw);
            if (parsed != null) {
                // 模型合法 JSON（含 none）与关键词取并集，避免误判成 none/chat 时丢掉产蛋、账号等域
                return LlmChatIntentParser.merge(parsed, keywords, question);
            }
            log.info("数据域分类结果不是 JSON，改用关键词");
        } catch (Exception e) {
            log.warn("数据域分类失败，改用关键词: {}", e.getMessage());
        }
        return LlmChatIntentParser.merge(null, keywords, question);
    }

    public static String questionOf(List<LlmChatMessageDTO> messages) {
        String last = null;
        String previous = null;
        if (messages == null) {
            return "";
        }
        for (LlmChatMessageDTO message : messages) {
            if (message == null || !"user".equalsIgnoreCase(StringUtils.trimToEmpty(message.getRole()))) {
                continue;
            }
            if (StringUtils.isBlank(message.getContent())) {
                continue;
            }
            previous = last;
            last = message.getContent().trim();
        }
        if (last == null) {
            return "";
        }
        if (isFollowUp(last) && previous != null) {
            return previous + "\n" + last;
        }
        return last;
    }

    /**
     * 「再详细一点」和「那3号栋」「换成2号舍」沿用上一句。
     * 本句自己点了数据域时按新问题处理。
     */
    static boolean isFollowUp(String text) {
        if (text == null) {
            return false;
        }
        String trimmed = text.trim();
        if (trimmed.isEmpty() || trimmed.length() >= 24) {
            return false;
        }
        if (trimmed.length() < 12 && (trimmed.contains("详细") || trimmed.contains("继续") || trimmed.startsWith("再")
                || trimmed.contains("这个") || trimmed.contains("那个") || trimmed.contains("呢"))) {
            return true;
        }
        boolean handoff = trimmed.startsWith("那") || trimmed.startsWith("换成") || trimmed.startsWith("改成");
        return handoff && !LlmMetricDictionary.mentionsDomain(trimmed);
    }

    private static xiaozhi.modules.llm.vo.LlmChatSourceVO failedSource() {
        xiaozhi.modules.llm.vo.LlmChatSourceVO source = new xiaozhi.modules.llm.vo.LlmChatSourceVO();
        source.setDomain("error");
        source.setLabel("数据查询");
        source.setDetail("失败");
        source.setEvidence("数据查询失败，本轮没有拿到可用明细。");
        return source;
    }
}
