package xiaozhi.modules.llm.service;

import java.util.ArrayList;
import java.util.List;

/**
 * 对话取数用的数据域。水线和料线按字段目录分组挑选；
 * 报警通讯是混合分组，只挂明确属于该类的指标。环控当前没有上报字段。
 */
public final class LlmDataDomainCatalog {

    public static final String CHAT = "chat";
    public static final String WATERLINE = "waterline";
    public static final String FEEDLINE = "feedline";
    public static final String CLIMATE = "climate";

    public static final int METRIC_DEFAULT_HOURS = 24;
    public static final int CHAT_DEFAULT_HOURS = 24 * 7;
    public static final int MAX_HOURS = 24 * 30;
    public static final int MAX_DEVICES = 20;

    private static final List<String> WATER_KEYS = buildWaterKeys();
    private static final List<String> FEED_KEYS = buildFeedKeys();

    private LlmDataDomainCatalog() {
    }

    public static List<String> metricKeys(String domain) {
        if (WATERLINE.equals(domain)) {
            return WATER_KEYS;
        }
        if (FEEDLINE.equals(domain)) {
            return FEED_KEYS;
        }
        return List.of();
    }

    public static String label(String domain) {
        return switch (domain) {
            case CHAT -> "对话记录";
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
}
