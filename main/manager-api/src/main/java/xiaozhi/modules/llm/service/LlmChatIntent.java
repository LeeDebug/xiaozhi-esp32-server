package xiaozhi.modules.llm.service;

import java.util.List;

/**
 * 一次提问要读取的数据域。hours 为 0 时由各数据域使用自己的默认时间窗。
 * aggregation 为 latest 时取最新值，为 trend 时按时间桶展开主要指标。
 */
public record LlmChatIntent(List<String> domains, String device, int hours, String aggregation) {

    public static final String LATEST = "latest";
    public static final String TREND = "trend";

    public LlmChatIntent(List<String> domains, String device, int hours) {
        this(domains, device, hours, LATEST);
    }

    public LlmChatIntent {
        domains = domains == null ? List.of() : List.copyOf(domains);
        device = device == null ? "" : device;
        aggregation = TREND.equals(aggregation) ? TREND : LATEST;
    }

    public static LlmChatIntent none() {
        return new LlmChatIntent(List.of(), "", 0, LATEST);
    }

    public boolean trend() {
        return TREND.equals(aggregation);
    }
}
