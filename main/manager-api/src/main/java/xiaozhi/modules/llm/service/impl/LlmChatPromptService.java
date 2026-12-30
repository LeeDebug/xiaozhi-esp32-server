package xiaozhi.modules.llm.service.impl;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import xiaozhi.common.constant.Constant;
import xiaozhi.modules.sys.service.SysParamsService;

/**
 * 大模型对话用到的提示词都从参数管理读取。参数为空或尚未入库时，沿用内置原文。
 * 参数管理保存时会刷新缓存，改完下一轮对话即生效。
 */
@Service
@RequiredArgsConstructor
public class LlmChatPromptService {

    static final String FALLBACK_SYSTEM = "你是小智管理后台的对话助手。请使用用户的语言，清晰、准确地回答问题。不要编造你无法确认的系统内部数据，也不要输出密钥、令牌或接口地址。";

    static final String FALLBACK_DATA_SYSTEM = "你是小智管理后台的对话助手。用户最后一条消息末尾附有本轮查询结果。"
            + "必须直接依据这些数据回答，并写出关键记录或数值。"
            + "禁止声称无法读取、无法访问或没有权限。如果之前的回复说过无法读取，以本轮查询结果为准。"
            + "数据中没有的内容要明确说明没有。不要输出密钥。";

    static final String FALLBACK_CLASSIFY = """
            你是数据域分类器。只输出一行 JSON，不要解释，不要使用 Markdown。
            domains 只能从 chat、account、egg、ratio、waterline、feedline、climate、none 里选，最多两个。
            与设备数据和历史对话无关的闲聊、写作、解释概念，用 ["none"]。
            要分析对话内容、聊天记录、用户说过什么，用 chat。
            几台设备、设备数量、设备清单、几个智能体、智能体数量、提示词，用 account。
            产蛋、产单、鸡蛋、蛋数，用 egg。
            水料比、蛋料比，用 ratio。
            水线、缺水、冲洗、水表、加药、饮水、水温，用 waterline。
            料线、料塔、行车、喂料、耗料，用 feedline。
            环控、舍内温度、湿度、通风、二氧化碳、氨气、甲醛、空气质量、TVOC、一氧化碳，用 climate。水温不要算作环控。
            device 是用户点名的设备别名或 MAC，没有则为空字符串。
            hours 是用户明确说的时间跨度（小时）。上周或近7天用 168，昨天或今天用 24，本月用 720，没说则为 0。
            aggregation 为 latest 或 trend。问当前数值、有没有、多少，用 latest。问趋势、变化、对比、排名、哪天更高或更低，用 trend。
            格式示例：{"domains":["egg"],"device":"","hours":168,"aggregation":"latest"}
            """;

    static final String FALLBACK_DATA_INSTRUCTION = """
            下面是本轮已经从数据库查到的数据，不是待用户补充的材料。
            请直接根据这些数据回答：有记录就列出时间、设备、角色和内容或数值；没有记录就明确说该时间范围内没有数据。
            禁止回答「无法读取」「无法访问」「没有权限」「请到后台查看」。这些数据就是你已经读到的内容。
            数据里没有的数字不要编造。不要给出下发控制、改阀、改行车的操作步骤。
            """;

    static final String FALLBACK_EVIDENCE_PREFIX = "【本轮已查询到的数据，请据此回答】";

    private final SysParamsService sysParamsService;

    public String systemPrompt() {
        return text(Constant.LLM_CHAT_SYSTEM_PROMPT, FALLBACK_SYSTEM);
    }

    public String dataSystemPrompt() {
        return text(Constant.LLM_CHAT_DATA_SYSTEM_PROMPT, FALLBACK_DATA_SYSTEM);
    }

    public String classifyPrompt() {
        return text(Constant.LLM_CHAT_CLASSIFY_PROMPT, FALLBACK_CLASSIFY);
    }

    public String dataInstruction() {
        return text(Constant.LLM_CHAT_DATA_INSTRUCTION, FALLBACK_DATA_INSTRUCTION);
    }

    public String evidencePrefix() {
        return text(Constant.LLM_CHAT_EVIDENCE_PREFIX, FALLBACK_EVIDENCE_PREFIX);
    }

    private String text(String code, String fallback) {
        return StringUtils.defaultIfBlank(sysParamsService.getValue(code, true), fallback);
    }
}
