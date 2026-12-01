package xiaozhi.modules.llm.service;

import java.util.List;

/**
 * 一次提问要读取的数据域。hours 为 0 时由各数据域使用自己的默认时间窗。
 */
public record LlmChatIntent(List<String> domains, String device, int hours) {

    public LlmChatIntent {
        domains = domains == null ? List.of() : List.copyOf(domains);
        device = device == null ? "" : device;
    }

    public static LlmChatIntent none() {
        return new LlmChatIntent(List.of(), "", 0);
    }
}
