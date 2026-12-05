package xiaozhi.modules.llm.service;

import java.util.ArrayList;
import java.util.List;

/**
 * 对话取数用的数据域。水线、料线、产蛋按字段目录挑选；
 * 比值域只取水料比与蛋料比计算所需字段。
 * 环控只取采集器实时浓度，不含类型、量程、单位、序列号和固件版本。
 */
public final class LlmDataDomainCatalog {

    public static final String CHAT = "chat";
    public static final String ACCOUNT = "account";
    public static final String EGG = "egg";
    public static final String RATIO = "ratio";
    public static final String WATERLINE = "waterline";
    public static final String FEEDLINE = "feedline";
    public static final String CLIMATE = "climate";

    public static final int METRIC_DEFAULT_HOURS = 24;
    public static final int CHAT_DEFAULT_HOURS = 24 * 7;
    public static final int MAX_HOURS = 24 * 30;
    public static final int MAX_DEVICES = 20;

    private static final List<String> WATER_KEYS = buildWaterKeys();
    private static final List<String> FEED_KEYS = buildFeedKeys();
    private static final List<String> EGG_KEYS = buildEggKeys();
    private static final List<String> RATIO_KEYS = buildRatioKeys();
    private static final List<String> CLIMATE_KEYS = List.of(
            "mb-mcp_environmentIaq",
            "mb-mcp_environmentTvoc",
            "mb-mcp_environmentHcho",
            "mb-mcp_environmentCo",
            "mb-mcp_environmentTemperature",
            "mb-mcp_environmentHumidity");

    private LlmDataDomainCatalog() {
    }

    public static List<String> metricKeys(String domain) {
        if (WATERLINE.equals(domain)) {
            return WATER_KEYS;
        }
        if (FEEDLINE.equals(domain)) {
            return FEED_KEYS;
        }
        if (EGG.equals(domain)) {
            return EGG_KEYS;
        }
        if (RATIO.equals(domain)) {
            return RATIO_KEYS;
        }
        if (CLIMATE.equals(domain)) {
            return CLIMATE_KEYS;
        }
        return List.of();
    }

    public static String label(String domain) {
        return switch (domain) {
            case CHAT -> "对话记录";
            case ACCOUNT -> "账号数据";
            case EGG -> "产蛋";
            case RATIO -> "比值";
            case WATERLINE -> "水线";
            case FEEDLINE -> "料线";
            case CLIMATE -> "环控";
            default -> domain;
        };
    }

    public static int defaultHours(String domain) {
        return CHAT.equals(domain) ? CHAT_DEFAULT_HOURS : METRIC_DEFAULT_HOURS;
    }

    private static List<String> buildWaterKeys() {
        List<String> keys = new ArrayList<>();
        keys.add("mb-mcp_dailyTotalWaterUsage");
        for (int i = 1; i <= 8; i++) {
            keys.add("mb-mcp_waterMeter" + i);
        }
        keys.add("mb-mcp_dosing");
        keys.add("mb-mcp_flushing");
        keys.add("mb-mcp_autoFlushNextRunWeek");
        keys.add("mb-mcp_autoFlushNextRunHour");
        keys.add("mb-mcp_autoFlushNextRunMinute");
        keys.add("mb-mcp_singleGroupFlushDuration");
        keys.add("mb-mcp_concurrentFlushLines");
        keys.add("mb-mcp_flushPositionColumn");
        for (int i = 1; i <= 6; i++) {
            keys.add("mb-mcp_flushPositionLayer" + i);
        }
        keys.add("mb-mcp_mainWaterValve");
        keys.add("mb-mcp_waterTemperature");
        keys.add("mb-mcp_chickenWaterConsumption");
        keys.add("mb-mcp_waterLineMonitorOfflineAlarm");
        keys.add("mb-mcp_waterLineFlushOfflineAlarm");
        keys.add("mb-mcp_drinkingControlOfflineAlarm");
        for (int i = 1; i <= 8; i++) {
            keys.add("mb-mcp_column" + i + "WaterShortageAlarm");
        }
        return List.copyOf(keys);
    }

    private static List<String> buildFeedKeys() {
        List<String> keys = new ArrayList<>();
        String[] suffixes = {
                "CurrentWeight", "RealTimeFeedAmount", "RealTimeDischargeAmount",
                "DailyFeedTotal", "DailyDischargeTotal", "TotalFeedAccumulated", "TotalDischargeAccumulated"
        };
        for (int i = 1; i <= 4; i++) {
            for (String suffix : suffixes) {
                keys.add("mb-mcp_silo" + i + suffix);
            }
        }
        keys.add("mb-mcp_crane3F");
        keys.add("mb-mcp_crane3FStartTime");
        keys.add("mb-mcp_crane2F");
        keys.add("mb-mcp_crane2FStartTime");
        keys.add("mb-mcp_crane1F");
        keys.add("mb-mcp_crane1FStartTime");
        keys.add("mb-mcp_craneMode");
        keys.add("mb-mcp_feedProtectionTime");
        for (int i = 1; i <= 4; i++) {
            keys.add("mb-mcp_silo" + i + "FeedLineMode");
        }
        keys.add("mb-mcp_feedLineStatusSilo");
        keys.add("mb-mcp_feedLineStatusHouse");
        keys.add("mb-mcp_houseFeedLineAlarm");
        keys.add("mb-mcp_crane3FDerailment");
        keys.add("mb-mcp_crane2FDerailment");
        keys.add("mb-mcp_crane1FDerailment");
        keys.add("mb-mcp_chickenFeedConsumption");
        keys.add("mb-mcp_waterFeedRatio");
        for (int i = 1; i <= 4; i++) {
            keys.add("mb-mcp_silo" + i + "LoadCellFaultAlarm");
        }
        keys.add("mb-mcp_feedLineCraneControlOfflineAlarm");
        keys.add("mb-mcp_derailmentDetectionOfflineAlarm");
        return List.copyOf(keys);
    }

    private static List<String> buildEggKeys() {
        List<String> keys = new ArrayList<>();
        keys.add("mb-mcp_eggCountTotal");
        for (int i = 1; i <= 14; i++) {
            keys.add("mb-mcp_eggCount" + i);
        }
        return List.copyOf(keys);
    }

    private static List<String> buildRatioKeys() {
        return List.of(
                "mb-mcp_waterFeedRatio",
                "mb-mcp_eggCountTotal",
                "mb-mcp_chickenFeedConsumption");
    }
}
