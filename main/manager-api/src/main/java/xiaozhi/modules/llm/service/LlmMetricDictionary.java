package xiaozhi.modules.llm.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 问数用的说法和趋势指标。新增别名或要按时间展开的指标时改这里。
 * 趋势只展开主要计量，报警和分路状态仍走最新值。
 */
public final class LlmMetricDictionary {

    public static final String EGG_TOTAL = "mb-mcp_eggCountTotal";
    public static final String WATER_DAILY = "mb-mcp_dailyTotalWaterUsage";
    public static final String WATER_TEMP = "mb-mcp_waterTemperature";
    public static final String FEED_CONSUMPTION = "mb-mcp_chickenFeedConsumption";
    public static final String WATER_FEED = "mb-mcp_waterFeedRatio";
    public static final String EGG_FEED_COMPUTED = "computed-egg-feed-ratio";

    private static final List<String> TREND_WORDS = List.of(
            "趋势", "走势", "变化", "对比", "排名", "哪天", "每天", "曲线",
            "最高", "最低", "波动", "下降", "上升", "掉");

    private static final Map<String, List<String>> PHRASES = phrases();
    private static final Map<String, List<TrendMetric>> TRENDS = trends();
    private static final Map<String, TrendMetric> BY_KEY = index(TRENDS);

    private LlmMetricDictionary() {
    }

    public static boolean matches(String domain, String text) {
        if (text == null || text.isEmpty() || domain == null) {
            return false;
        }
        for (String phrase : PHRASES.getOrDefault(domain, List.of())) {
            if (text.contains(phrase)) {
                return true;
            }
        }
        return LlmDataDomainCatalog.CLIMATE.equals(domain)
                && text.contains("温度")
                && !text.contains("水温");
    }

    public static boolean mentionsDomain(String text) {
        if (text == null || text.isEmpty()) {
            return false;
        }
        for (String domain : PHRASES.keySet()) {
            if (matches(domain, text)) {
                return true;
            }
        }
        return false;
    }

    public static boolean wantsTrend(String text) {
        if (text == null || text.isEmpty()) {
            return false;
        }
        for (String word : TREND_WORDS) {
            if (text.contains(word)) {
                return true;
            }
        }
        return false;
    }

    public static List<String> trendKeys(String domain) {
        List<TrendMetric> metrics = TRENDS.getOrDefault(domain, List.of());
        List<String> keys = new ArrayList<>();
        for (TrendMetric metric : metrics) {
            if (!EGG_FEED_COMPUTED.equals(metric.key())) {
                keys.add(metric.key());
            }
        }
        return List.copyOf(keys);
    }

    public static String labelOf(String key) {
        TrendMetric metric = BY_KEY.get(key);
        if (metric != null) {
            return metric.label();
        }
        if (EGG_FEED_COMPUTED.equals(key)) {
            return "蛋料比（计算值）";
        }
        return key == null ? "" : key;
    }

    public static String unitOf(String key) {
        TrendMetric metric = BY_KEY.get(key);
        return metric == null ? "" : metric.unit();
    }

    public static String trendNote(String domain) {
        if (LlmDataDomainCatalog.EGG.equals(domain)) {
            return "曲线使用产蛋累计，各通道计数不按时间展开。";
        }
        if (LlmDataDomainCatalog.WATERLINE.equals(domain)) {
            return "曲线使用日总用水和水温，分路水表和报警不按时间展开。";
        }
        if (LlmDataDomainCatalog.FEEDLINE.equals(domain)) {
            return "曲线使用鸡只耗料，料塔和行车状态不按时间展开。";
        }
        if (LlmDataDomainCatalog.RATIO.equals(domain)) {
            return "水料比取上报值。蛋料比用同一时间桶的产蛋累计÷鸡只耗料，未做单位换算。";
        }
        if (LlmDataDomainCatalog.CLIMATE.equals(domain)) {
            return "曲线使用温度、湿度、空气质量、TVOC、甲醛和一氧化碳。";
        }
        return "";
    }

    private static Map<String, List<String>> phrases() {
        Map<String, List<String>> map = new LinkedHashMap<>();
        map.put(LlmDataDomainCatalog.CHAT, List.of(
                "对话记录", "聊天记录", "会话记录", "用户说", "都在聊", "对话内容"));
        map.put(LlmDataDomainCatalog.ACCOUNT, List.of(
                "几台设备", "设备数量", "设备清单", "几个智能体", "智能体数量", "提示词"));
        map.put(LlmDataDomainCatalog.EGG, List.of("产蛋", "产单", "鸡蛋", "蛋数"));
        map.put(LlmDataDomainCatalog.RATIO, List.of("水料比", "蛋料比"));
        map.put(LlmDataDomainCatalog.WATERLINE, List.of(
                "水线", "缺水", "冲洗", "水表", "加药", "饮水", "水温"));
        map.put(LlmDataDomainCatalog.FEEDLINE, List.of("料线", "料塔", "行车", "喂料", "耗料"));
        map.put(LlmDataDomainCatalog.CLIMATE, List.of(
                "环控", "湿度", "通风", "二氧化碳", "氨气", "甲醛", "空气质量", "一氧化碳",
                "TVOC", "tvoc", "IAQ", "iaq", "HCHO", "hcho"));
        return Map.copyOf(map);
    }

    private static Map<String, List<TrendMetric>> trends() {
        Map<String, List<TrendMetric>> map = new LinkedHashMap<>();
        map.put(LlmDataDomainCatalog.EGG, List.of(new TrendMetric(EGG_TOTAL, "产蛋累计", "")));
        map.put(LlmDataDomainCatalog.WATERLINE, List.of(
                new TrendMetric(WATER_DAILY, "日总用水", ""),
                new TrendMetric(WATER_TEMP, "水温", "℃")));
        map.put(LlmDataDomainCatalog.FEEDLINE, List.of(
                new TrendMetric(FEED_CONSUMPTION, "鸡只耗料", "")));
        map.put(LlmDataDomainCatalog.RATIO, List.of(
                new TrendMetric(WATER_FEED, "水料比", ""),
                new TrendMetric(EGG_TOTAL, "产蛋累计", ""),
                new TrendMetric(FEED_CONSUMPTION, "鸡只耗料", ""),
                new TrendMetric(EGG_FEED_COMPUTED, "蛋料比（计算值）", "")));
        map.put(LlmDataDomainCatalog.CLIMATE, List.of(
                new TrendMetric("mb-mcp_environmentTemperature", "温度", "℃"),
                new TrendMetric("mb-mcp_environmentHumidity", "湿度", "%"),
                new TrendMetric("mb-mcp_environmentIaq", "空气质量指数", ""),
                new TrendMetric("mb-mcp_environmentTvoc", "TVOC", "ppm"),
                new TrendMetric("mb-mcp_environmentHcho", "甲醛", "ppm"),
                new TrendMetric("mb-mcp_environmentCo", "一氧化碳", "ppm")));
        return Map.copyOf(map);
    }

    private static Map<String, TrendMetric> index(Map<String, List<TrendMetric>> trends) {
        Map<String, TrendMetric> map = new LinkedHashMap<>();
        for (List<TrendMetric> metrics : trends.values()) {
            for (TrendMetric metric : metrics) {
                map.putIfAbsent(metric.key(), metric);
            }
        }
        return Map.copyOf(map);
    }

    public record TrendMetric(String key, String label, String unit) {
    }
}
