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
import xiaozhi.modules.llm.service.LlmDataReadResult;
import xiaozhi.modules.llm.vo.LlmChatReplyVO;

/**
 * 先判断要不要查数，再把只读摘要交给默认主语言模型。普通闲聊不查库。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LlmChatOrchestrator {

    private static final String CLASSIFY_PROMPT = """
            你是数据域分类器。只输出一行 JSON，不要解释，不要使用 Markdown。
            domains 只能从 chat、waterline、feedline、climate、none 里选，最多两个。
            与设备数据和历史对话无关的闲聊、写作、解释概念，用 ["none"]。
            要分析对话内容、聊天记录、用户说过什么，用 chat。
            水线、缺水、冲洗、水表、加药、饮水、水温，用 waterline。
            料线、料塔、行车、喂料、耗料，用 feedline。
            环控、舍内温度、湿度、通风、二氧化碳、氨气，用 climate。水温不要算作环控。
            device 是用户点名的设备别名或 MAC，没有则为空字符串。
            hours 是用户明确说的时间跨度（小时）。没说则为 0。
            格式示例：{"domains":["waterline"],"device":"","hours":0}
            """;

    private static final String DATA_INSTRUCTION = """
            下面是系统按用户当前问题查询到的只读数据摘要。
            只能依据摘要中的事实回答。摘要没有的数字、设备和结论，要明确说数据中没有，不要编造。
            不要建议修改寄存器，也不要给出下发控制、改阀、改行车的操作步骤。
            """;

    private final LLMService llmService;
    private final LlmDataReadService dataReadService;

    public LlmChatReplyVO reply(List<LlmChatMessageDTO> messages) {
        String question = questionOf(messages);
        LlmChatIntent intent = classify(question);
        String dataContext = null;
        LlmDataReadResult read = null;
        if (!intent.domains().isEmpty()) {
            try {
                read = dataReadService.read(intent);
                if (StringUtils.isNotBlank(read.digest())) {
                    dataContext = DATA_INSTRUCTION + "\n" + read.digest();
                }
            } catch (Exception e) {
                log.error("读取对话分析数据失败", e);
                dataContext = DATA_INSTRUCTION + "\n数据查询失败。请告诉用户暂时无法读取系统数据，不要编造数值。";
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
        try {
            String raw = llmService.complete(CLASSIFY_PROMPT, question);
            LlmChatIntent parsed = LlmChatIntentParser.parse(raw);
            if (parsed != null) {
                return parsed;
            }
            log.info("数据域分类结果不是 JSON，改用关键词");
        } catch (Exception e) {
            log.warn("数据域分类失败，改用关键词: {}", e.getMessage());
        }
        return LlmChatIntentParser.fromKeywords(question);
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
        if (last.length() < 12 && previous != null) {
            return previous + "\n" + last;
        }
        return last;
    }
}
