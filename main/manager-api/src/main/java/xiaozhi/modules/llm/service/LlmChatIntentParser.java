package xiaozhi.modules.llm.service;

import java.util.ArrayList;
import java.util.List;

import org.apache.commons.lang3.StringUtils;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;

/**
 * 把分类模型的 JSON，或分类失败时的关键词，收成最多两个数据域。
 */
public final class LlmChatIntentParser {

    private static final List<String> ORDER = List.of(
            LlmDataDomainCatalog.CHAT,
            LlmDataDomainCatalog.ACCOUNT,
            LlmDataDomainCatalog.EGG,
            LlmDataDomainCatalog.RATIO,
            LlmDataDomainCatalog.WATERLINE,
            LlmDataDomainCatalog.FEEDLINE,
            LlmDataDomainCatalog.CLIMATE);

    private LlmChatIntentParser() {
    }

    /**
     * @return 能解析时返回意图；文本里没有合法 JSON 时返回 null，交给关键词兜底
     */
    public static LlmChatIntent parse(String raw) {
        if (StringUtils.isBlank(raw)) {
            return null;
        }
        int start = raw.indexOf('{');
        int end = raw.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return null;
        }
        JSONObject json;
        try {
            json = JSONUtil.parseObj(raw.substring(start, end + 1));
        } catch (Exception e) {
            return null;
        }
        List<String> domains = normalize(readDomains(json.get("domains")));
        int hours = clampHours(json.getInt("hours", 0));
        String device = StringUtils.trimToEmpty(json.getStr("device"));
        if (device.length() > 64) {
            device = device.substring(0, 64);
        }
        return new LlmChatIntent(domains, device, hours);
    }

    /** 分类结果不是 JSON 时，用问题里的词决定要不要查数。 */
    public static LlmChatIntent fromKeywords(String text) {
        if (StringUtils.isBlank(text)) {
            return LlmChatIntent.none();
        }
        List<String> found = new ArrayList<>();
        if (containsAny(text, "对话记录", "聊天记录", "会话记录", "用户说", "都在聊", "对话内容")) {
            found.add(LlmDataDomainCatalog.CHAT);
        }
        if (containsAny(text, "几台设备", "设备数量", "设备清单", "几个智能体", "智能体数量", "提示词")) {
            found.add(LlmDataDomainCatalog.ACCOUNT);
        }
        if (containsAny(text, "产蛋", "产单", "鸡蛋", "蛋数")) {
            found.add(LlmDataDomainCatalog.EGG);
        }
        if (containsAny(text, "水料比", "蛋料比")) {
            found.add(LlmDataDomainCatalog.RATIO);
        }
        if (containsAny(text, "水线", "缺水", "冲洗", "水表", "加药", "饮水", "水温")) {
            found.add(LlmDataDomainCatalog.WATERLINE);
        }
        if (containsAny(text, "料线", "料塔", "行车", "喂料", "耗料")) {
            found.add(LlmDataDomainCatalog.FEEDLINE);
        }
        boolean climate = containsAny(text, "环控", "湿度", "通风", "二氧化碳", "氨气",
                "甲醛", "空气质量", "一氧化碳", "TVOC", "tvoc", "IAQ", "iaq", "HCHO", "hcho")
                || (text.contains("温度") && !text.contains("水温"));
        if (climate) {
            found.add(LlmDataDomainCatalog.CLIMATE);
        }
        return new LlmChatIntent(normalize(found), "", hoursFromText(text));
    }

    /**
     * 模型分类与关键词取并集。模型返回 none 或误判成 chat 时，仍能靠关键词补上产蛋、账号等域。
     */
    public static LlmChatIntent merge(LlmChatIntent model, LlmChatIntent keywords, String question) {
        List<String> domains = new ArrayList<>();
        if (model != null && model.domains() != null) {
            domains.addAll(model.domains());
        }
        if (keywords != null && keywords.domains() != null) {
            domains.addAll(keywords.domains());
        }
        String device = "";
        if (model != null && StringUtils.isNotBlank(model.device())) {
            device = model.device();
        }
        int hours = 0;
        if (model != null && model.hours() > 0) {
            hours = model.hours();
        } else if (keywords != null && keywords.hours() > 0) {
            hours = keywords.hours();
        } else {
            hours = hoursFromText(question);
        }
        return new LlmChatIntent(normalize(domains), device, hours);
    }

    /** 从口语时间词推断小时数；没有则返回 0，交给各域默认时间窗。 */
    public static int hoursFromText(String text) {
        if (StringUtils.isBlank(text)) {
            return 0;
        }
        if (text.contains("上周") || text.contains("近7天") || text.contains("近七天")) {
            return 24 * 7;
        }
        if (text.contains("昨天") || text.contains("今日") || text.contains("今天")) {
            return 24;
        }
        if (text.contains("本月")) {
            return LlmDataDomainCatalog.MAX_HOURS;
        }
        return 0;
    }

    private static List<String> readDomains(Object raw) {
        List<String> values = new ArrayList<>();
        if (raw instanceof JSONArray array) {
            for (Object item : array) {
                if (item != null) {
                    values.add(String.valueOf(item));
                }
            }
        } else if (raw instanceof Iterable<?> iterable) {
            for (Object item : iterable) {
                if (item != null) {
                    values.add(String.valueOf(item));
                }
            }
        } else if (raw != null && StringUtils.isNotBlank(String.valueOf(raw))) {
            for (String part : String.valueOf(raw).split("[,，]")) {
                values.add(part);
            }
        }
        return values;
    }

    static List<String> normalize(List<String> raw) {
        List<String> ordered = new ArrayList<>();
        for (String domain : ORDER) {
            if (containsDomain(raw, domain)) {
                ordered.add(domain);
            }
        }
        if (ordered.size() > 2) {
            return List.copyOf(ordered.subList(0, 2));
        }
        return List.copyOf(ordered);
    }

    private static boolean containsDomain(List<String> raw, String domain) {
        if (raw == null) {
            return false;
        }
        for (String item : raw) {
            if (item != null && domain.equalsIgnoreCase(item.trim())) {
                return true;
            }
        }
        return false;
    }

    static int clampHours(Integer hours) {
        if (hours == null || hours <= 0) {
            return 0;
        }
        return Math.min(hours, LlmDataDomainCatalog.MAX_HOURS);
    }

    private static boolean containsAny(String text, String... words) {
        for (String word : words) {
            if (text.contains(word)) {
                return true;
            }
        }
        return false;
    }
}
