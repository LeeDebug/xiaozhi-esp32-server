package xiaozhi.modules.llm.service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;

/**
 * 把分类模型的 JSON，或分类失败时的关键词，收成最多两个数据域。
 */
public final class LlmChatIntentParser {

    private static final Pattern DEVICE_WITH_HAO = Pattern.compile("(\\d+)\\s*号\\s*([栋舍])");
    private static final Pattern DEVICE_SHORT = Pattern.compile("(\\d+)\\s*([栋舍])");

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
        String aggregation = LlmChatIntent.TREND.equalsIgnoreCase(StringUtils.trimToEmpty(json.getStr("aggregation")))
                ? LlmChatIntent.TREND
                : LlmChatIntent.LATEST;
        return new LlmChatIntent(domains, device, hours, aggregation);
    }

    /** 分类结果不是 JSON 时，用问题里的词决定要不要查数。 */
    public static LlmChatIntent fromKeywords(String text) {
        if (StringUtils.isBlank(text)) {
            return LlmChatIntent.none();
        }
        List<String> found = new ArrayList<>();
        for (String domain : ORDER) {
            if (LlmMetricDictionary.matches(domain, text)) {
                found.add(domain);
            }
        }
        String aggregation = LlmMetricDictionary.wantsTrend(text) ? LlmChatIntent.TREND : LlmChatIntent.LATEST;
        return new LlmChatIntent(normalize(found), deviceFromText(text), hoursFromText(text), aggregation);
    }

    /** 从最后一次出现的「3号栋 / 3栋」取设备。多行时优先最后一行。 */
    public static String deviceFromText(String text) {
        if (StringUtils.isBlank(text)) {
            return "";
        }
        String[] lines = text.split("\\R");
        for (int i = lines.length - 1; i >= 0; i--) {
            String found = matchDevice(lines[i]);
            if (StringUtils.isNotBlank(found)) {
                return found;
            }
        }
        return "";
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
        String fromText = deviceFromText(question);
        String device = "";
        if (StringUtils.isNotBlank(fromText)) {
            device = fromText;
        } else if (model != null && StringUtils.isNotBlank(model.device())) {
            device = model.device();
        }
        if (device.length() > 64) {
            device = device.substring(0, 64);
        }
        int hours = 0;
        if (model != null && model.hours() > 0) {
            hours = model.hours();
        } else if (keywords != null && keywords.hours() > 0) {
            hours = keywords.hours();
        } else {
            hours = hoursFromText(question);
        }
        boolean trend = (model != null && model.trend())
                || (keywords != null && keywords.trend())
                || LlmMetricDictionary.wantsTrend(question);
        return new LlmChatIntent(normalize(domains), device, hours,
                trend ? LlmChatIntent.TREND : LlmChatIntent.LATEST);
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

    private static String matchDevice(String line) {
        if (StringUtils.isBlank(line)) {
            return "";
        }
        String withHao = lastDevice(DEVICE_WITH_HAO, line, true);
        if (StringUtils.isNotBlank(withHao)) {
            return withHao;
        }
        return lastDevice(DEVICE_SHORT, line, false);
    }

    private static String lastDevice(Pattern pattern, String line, boolean withHao) {
        Matcher matcher = pattern.matcher(line);
        String found = "";
        while (matcher.find()) {
            found = withHao
                    ? matcher.group(1) + "号" + matcher.group(2)
                    : matcher.group(1) + matcher.group(2);
        }
        return found;
    }
}
