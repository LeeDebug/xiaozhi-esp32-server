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
        if (containsAny(text, "水线", "缺水", "冲洗", "水表", "加药", "饮水", "水温")) {
            found.add(LlmDataDomainCatalog.WATERLINE);
        }
        if (containsAny(text, "料线", "料塔", "行车", "喂料", "耗料")) {
            found.add(LlmDataDomainCatalog.FEEDLINE);
        }
        boolean climate = containsAny(text, "环控", "湿度", "通风", "二氧化碳", "氨气")
                || (text.contains("温度") && !text.contains("水温"));
        if (climate) {
            found.add(LlmDataDomainCatalog.CLIMATE);
        }
        return new LlmChatIntent(normalize(found), "", 0);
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
