package xiaozhi.modules.llm.service.impl;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import xiaozhi.common.page.PageData;
import xiaozhi.modules.agent.dto.AgentDTO;
import xiaozhi.modules.agent.dto.ChatRecordQueryDTO;
import xiaozhi.modules.agent.service.AgentChatHistoryService;
import xiaozhi.modules.agent.service.AgentService;
import xiaozhi.modules.agent.service.ChatWakeupWordFilter;
import xiaozhi.modules.agent.vo.ChatRecordVO;
import xiaozhi.modules.dataanalysis.dao.DataReportRecordDao;
import xiaozhi.modules.device.service.DeviceService;
import xiaozhi.modules.device.vo.UserShowDeviceListVO;
import xiaozhi.modules.llm.service.LlmChatIntent;
import xiaozhi.modules.llm.service.LlmDataDomainCatalog;
import xiaozhi.modules.llm.service.LlmDataReadResult;
import xiaozhi.modules.llm.service.LlmMetricDictionary;
import xiaozhi.modules.llm.vo.LlmChatChartVO;
import xiaozhi.modules.llm.vo.LlmChatSeriesVO;
import xiaozhi.modules.llm.vo.LlmChatSourceVO;
import xiaozhi.modules.security.user.SecurityUser;
import xiaozhi.modules.sys.service.UserDataScopeService;

/**
 * 按数据域读取当前用户可见的摘要。只读，不改设备寄存器。
 */
@Service
@RequiredArgsConstructor
public class LlmDataReadService {

    private static final DateTimeFormatter CHINA_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.of("Asia/Shanghai"));
    private static final int DIGEST_BUDGET = 5500;
    private static final int CHAT_EACH_SIDE = 40;
    private static final int PROMPT_SNIPPET = 200;
    private static final int ACCOUNT_LIST_LIMIT = 30;
    private static final int TREND_HOUR_LIMIT = 48;
    private static final int TREND_CHART_DEVICES = 5;
    private static final int TREND_DIGEST_POINTS = 12;
    private static final int CHINA_OFFSET_HOURS = 8;

    private final DataReportRecordDao dataReportRecordDao;
    private final AgentChatHistoryService agentChatHistoryService;
    private final AgentService agentService;
    private final DeviceService deviceService;
    private final ChatWakeupWordFilter chatWakeupWordFilter;
    private final UserDataScopeService userDataScopeService;

    public LlmDataReadResult read(LlmChatIntent intent) {
        StringBuilder digest = new StringBuilder();
        List<LlmChatSourceVO> sources = new ArrayList<>();
        DevicePick pick = resolveDevices(intent.device());
        for (String domain : intent.domains()) {
            int hours = intent.hours() > 0 ? intent.hours() : LlmDataDomainCatalog.defaultHours(domain);
            boolean trend = intent.trend();
            if (LlmDataDomainCatalog.CHAT.equals(domain)) {
                appendChat(digest, sources, pick, hours);
            } else if (LlmDataDomainCatalog.CLIMATE.equals(domain)) {
                appendClimate(digest, sources, pick, hours, trend);
            } else if (LlmDataDomainCatalog.ACCOUNT.equals(domain)) {
                appendAccount(digest, sources);
            } else if (LlmDataDomainCatalog.RATIO.equals(domain)) {
                appendRatio(digest, sources, pick, hours, trend);
            } else if (LlmDataDomainCatalog.EGG.equals(domain)) {
                appendEgg(digest, sources, pick, hours, trend);
            } else {
                appendMetrics(digest, sources, domain, pick, hours, trend);
            }
        }
        return new LlmDataReadResult(digest.toString().trim(), sources);
    }

    private void appendEgg(StringBuilder digest, List<LlmChatSourceVO> sources, DevicePick pick, int hours,
            boolean trend) {
        int start = digest.length();
        int sourceBefore = sources.size();
        digest.append("【产蛋】用户说的「产单量」按产蛋计数理解，系统没有单独的订单量表。\n");
        appendMetrics(digest, sources, LlmDataDomainCatalog.EGG, pick, hours, trend);
        // appendMetrics 已写入来源；把开头说明并入同一条 evidence
        if (sources.size() > sourceBefore) {
            sources.get(sources.size() - 1).setEvidence(digest.substring(start).trim());
        }
    }

    private void appendRatio(StringBuilder digest, List<LlmChatSourceVO> sources, DevicePick pick, int hours,
            boolean trend) {
        if (trend) {
            int start = digest.length();
            int sourceBefore = sources.size();
            digest.append("【比值】系统没有「蛋料比」上报字段；同一时间桶内用鸡蛋累计÷鸡只耗料，未做单位换算。\n");
            appendTrend(digest, sources, LlmDataDomainCatalog.RATIO, pick, hours);
            if (sources.size() > sourceBefore) {
                sources.get(sources.size() - 1).setEvidence(digest.substring(start).trim());
            }
            return;
        }
        int start = digest.length();
        String label = LlmDataDomainCatalog.label(LlmDataDomainCatalog.RATIO);
        if (pick.unmatched()) {
            digest.append("【").append(label).append("】没有找到名为「").append(pick.hint()).append("」的可见设备。\n");
            sources.add(source(LlmDataDomainCatalog.RATIO, "未找到设备", digest, start));
            return;
        }
        List<String> keys = LlmDataDomainCatalog.metricKeys(LlmDataDomainCatalog.RATIO);
        Date since = new Date(System.currentTimeMillis() - hours * 3600_000L);
        Long userId = userDataScopeService.currentUserId();
        boolean viewAll = userDataScopeService.canViewAllUserData();
        String keysCsv = String.join(",", keys);
        String idCsv = pick.idCsv();
        int restricted = pick.restricted() ? 1 : 0;
        List<Map<String, Object>> rows = dataReportRecordDao.selectLatestMetricSnapshots(
                since, keysCsv, restricted, idCsv, userId, viewAll);

        Map<String, List<Map<String, Object>>> byDevice = new LinkedHashMap<>();
        if (rows != null) {
            for (Map<String, Object> row : rows) {
                String deviceKey = deviceKey(row);
                byDevice.computeIfAbsent(deviceKey, key -> new ArrayList<>()).add(row);
                if (byDevice.size() > LlmDataDomainCatalog.MAX_DEVICES) {
                    byDevice.remove(deviceKey);
                    break;
                }
            }
        }
        digest.append("【").append(label).append("】近").append(hours).append("小时，每个指标只保留最新一条。");
        digest.append(pick.note());
        digest.append("系统没有「蛋料比」上报字段；可用鸡蛋累计与鸡只耗料计算近似值，未做单位换算。\n");
        if (byDevice.isEmpty()) {
            digest.append("该时间窗内没有水料比或蛋料比相关上报。不要编造数值。\n");
            sources.add(source(LlmDataDomainCatalog.RATIO, "近" + hours + "小时 · 无数据", digest, start));
            return;
        }
        for (Map.Entry<String, List<Map<String, Object>>> entry : byDevice.entrySet()) {
            digest.append("设备 ").append(displayName(entry.getValue().get(0), pick)).append("：\n");
            BigDecimal eggTotal = null;
            BigDecimal feed = null;
            boolean hasWaterFeed = false;
            for (Map<String, Object> row : entry.getValue()) {
                String key = str(row.get("metricKey"));
                String valueText = number(row.get("value"));
                if ("mb-mcp_waterFeedRatio".equals(key)) {
                    hasWaterFeed = true;
                    digest.append("- 水料比=").append(valueText)
                            .append(" | ").append(statusText(row.get("status")))
                            .append(" | ").append(formatTime(row.get("reportTime"))).append('\n');
                } else if ("mb-mcp_eggCountTotal".equals(key)) {
                    eggTotal = toDecimal(row.get("value"));
                    digest.append("- 鸡蛋累计=").append(valueText)
                            .append(" | ").append(formatTime(row.get("reportTime"))).append('\n');
                } else if ("mb-mcp_chickenFeedConsumption".equals(key)) {
                    feed = toDecimal(row.get("value"));
                    digest.append("- 鸡只耗料=").append(valueText)
                            .append(" | ").append(formatTime(row.get("reportTime"))).append('\n');
                }
            }
            if (!hasWaterFeed) {
                digest.append("- 水料比：该设备本时间窗内没有上报。\n");
            }
            if (eggTotal != null && feed != null && feed.compareTo(BigDecimal.ZERO) != 0) {
                BigDecimal computed = eggTotal.divide(feed, 4, java.math.RoundingMode.HALF_UP);
                digest.append("- 蛋料比（计算值，鸡蛋累计÷鸡只耗料，未做单位换算）=")
                        .append(computed.stripTrailingZeros().toPlainString()).append('\n');
            } else {
                digest.append("- 蛋料比：缺少鸡蛋累计或鸡只耗料，无法计算。\n");
            }
            if (digest.length() > DIGEST_BUDGET) {
                digest.append("（比值摘录已达到长度上限）\n");
                break;
            }
        }
        sources.add(source(LlmDataDomainCatalog.RATIO, "近" + hours + "小时 · " + byDevice.size() + "台设备", digest, start));
    }

    private void appendAccount(StringBuilder digest, List<LlmChatSourceVO> sources) {
        int start = digest.length();
        Long userId = userDataScopeService.currentUserId();
        List<UserShowDeviceListVO> devices = deviceService.getVisibleDeviceList(userId);
        if (devices == null) {
            devices = List.of();
        }
        List<AgentDTO> agents = agentService.getUserAgents(userId, null, null);
        if (agents == null) {
            agents = List.of();
        }

        digest.append("【账号数据】范围为当前登录用户可见的设备和智能体（与设备列表、智能体列表同一套权限）。\n");
        digest.append("可见设备共 ").append(devices.size()).append(" 台");
        if (devices.isEmpty()) {
            digest.append("。\n");
        } else {
            digest.append("，前 ").append(Math.min(ACCOUNT_LIST_LIMIT, devices.size())).append(" 台：\n");
            int shown = 0;
            for (UserShowDeviceListVO device : devices) {
                String name = StringUtils.defaultIfBlank(device.getAlias(), device.getMacAddress());
                digest.append("- ").append(StringUtils.defaultIfBlank(name, device.getId()));
                if (StringUtils.isNotBlank(device.getMacAddress())
                        && !StringUtils.equals(name, device.getMacAddress())) {
                    digest.append(" | MAC ").append(device.getMacAddress());
                }
                if (Boolean.FALSE.equals(device.getIsOwn()) && StringUtils.isNotBlank(device.getOwnerUsername())) {
                    digest.append(" | 归属 ").append(device.getOwnerUsername());
                }
                digest.append('\n');
                shown++;
                if (shown >= ACCOUNT_LIST_LIMIT || digest.length() > DIGEST_BUDGET) {
                    if (devices.size() > shown) {
                        digest.append("（其余 ").append(devices.size() - shown).append(" 台已省略）\n");
                    }
                    break;
                }
            }
        }

        digest.append("可见智能体共 ").append(agents.size()).append(" 个");
        if (agents.isEmpty()) {
            digest.append("。\n");
        } else {
            digest.append("：\n");
            for (AgentDTO agent : agents) {
                digest.append("- ").append(StringUtils.defaultIfBlank(agent.getAgentName(), agent.getId()));
                if (agent.getDeviceCount() != null) {
                    digest.append(" | 绑定设备 ").append(agent.getDeviceCount()).append(" 台");
                }
                if (Boolean.FALSE.equals(agent.getIsOwn()) && StringUtils.isNotBlank(agent.getOwnerUsername())) {
                    digest.append(" | 归属 ").append(agent.getOwnerUsername());
                }
                digest.append('\n');
                String prompt = StringUtils.trimToEmpty(agent.getSystemPrompt());
                if (StringUtils.isBlank(prompt)) {
                    digest.append("  提示词：（空）\n");
                } else if (prompt.length() > PROMPT_SNIPPET) {
                    digest.append("  提示词：").append(prompt, 0, PROMPT_SNIPPET).append("…\n");
                } else {
                    digest.append("  提示词：").append(prompt).append('\n');
                }
                if (digest.length() > DIGEST_BUDGET) {
                    digest.append("（账号摘录已达到长度上限）\n");
                    break;
                }
            }
        }
        sources.add(source(LlmDataDomainCatalog.ACCOUNT,
                devices.size() + "台设备 · " + agents.size() + "个智能体", digest, start));
    }

    private static BigDecimal toDecimal(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return BigDecimal.valueOf(number.doubleValue());
        }
        try {
            String text = String.valueOf(value).trim();
            if (text.isEmpty()) {
                return null;
            }
            return new BigDecimal(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void appendClimate(StringBuilder digest, List<LlmChatSourceVO> sources, DevicePick pick, int hours,
            boolean trend) {
        int start = digest.length();
        int sourceBefore = sources.size();
        digest.append("【环控】已接入空气质量指数、TVOC、甲醛、一氧化碳、温度、湿度。")
                .append("通风、二氧化碳、氨气仍没有上报字段，不要用灯光或水温代替。\n");
        appendMetrics(digest, sources, LlmDataDomainCatalog.CLIMATE, pick, hours, trend);
        if (sources.size() > sourceBefore) {
            sources.get(sources.size() - 1).setEvidence(digest.substring(start).trim());
        }
    }

    private void appendChat(StringBuilder digest, List<LlmChatSourceVO> sources, DevicePick pick, int hours) {
        int start = digest.length();
        if (pick.unmatched()) {
            digest.append("【对话记录】没有找到名为「").append(pick.hint()).append("」的可见设备，因此没有查询会话。\n");
            sources.add(source(LlmDataDomainCatalog.CHAT, "未找到设备", digest, start));
            return;
        }
        long since = System.currentTimeMillis() - hours * 3600_000L;
        String mac = pick.singleMac();
        List<ChatRecordVO> merged = new ArrayList<>();
        long total = 0;
        for (int chatType : new int[] { 1, 2 }) {
            ChatRecordQueryDTO query = new ChatRecordQueryDTO();
            query.setPage(1);
            query.setLimit(CHAT_EACH_SIDE);
            query.setChatType(chatType);
            query.setStartTime(since);
            query.setEndTime(System.currentTimeMillis());
            if (mac != null) {
                query.setMacAddress(mac);
            }
            PageData<ChatRecordVO> page = agentChatHistoryService.getChatRecordPage(query, SecurityUser.getUserId());
            if (page != null && page.getList() != null) {
                merged.addAll(page.getList());
                total += page.getTotal();
            }
        }
        merged.sort((a, b) -> Long.compare(
                a.getCreatedAtMs() == null ? 0L : a.getCreatedAtMs(),
                b.getCreatedAtMs() == null ? 0L : b.getCreatedAtMs()));
        List<String> wakeup = chatWakeupWordFilter.activeWords();
        digest.append("【对话记录】近").append(hours).append("小时");
        if (mac != null) {
            String named = pick.nameOf(mac);
            digest.append("，设备 ").append(isDeviceName(named, mac, "") ? named : mac);
        } else if (StringUtils.isNotBlank(pick.hint())) {
            digest.append("，匹配到多台设备，未按单台收窄");
        } else {
            digest.append("，范围为当前账号可见的会话");
        }
        digest.append("。命中约 ").append(total).append(" 条，下面按时间从早到晚摘录。\n");
        int kept = 0;
        for (ChatRecordVO row : merged) {
            if (row.getChatType() != null && row.getChatType() == 3) {
                continue;
            }
            String content = ChatWakeupWordFilter.strip(row.getContent(), wakeup);
            if (StringUtils.isBlank(content)) {
                continue;
            }
            if (content.length() > 180) {
                content = content.substring(0, 180) + "…";
            }
            String who = row.getChatType() != null && row.getChatType() == 1 ? "用户" : "助手";
            String device = StringUtils.defaultIfBlank(row.getDeviceAlias(), row.getMacAddress());
            digest.append("- ").append(StringUtils.defaultString(row.getCreatedAtText()))
                    .append(" | ").append(StringUtils.defaultIfBlank(device, "未知设备"))
                    .append(" | ").append(who).append(" | ").append(content).append('\n');
            kept++;
            if (digest.length() > DIGEST_BUDGET) {
                digest.append("（摘录已达到长度上限）\n");
                break;
            }
        }
        if (kept == 0) {
            digest.append("该时间窗内没有可读的对话正文。\n");
        }
        sources.add(source(LlmDataDomainCatalog.CHAT, "近" + hours + "小时 · " + kept + "条摘录", digest, start));
    }

    private void appendMetrics(StringBuilder digest, List<LlmChatSourceVO> sources, String domain, DevicePick pick,
            int hours, boolean trend) {
        if (trend && !LlmMetricDictionary.trendKeys(domain).isEmpty()) {
            appendTrend(digest, sources, domain, pick, hours);
            return;
        }
        int start = digest.length();
        String label = LlmDataDomainCatalog.label(domain);
        if (pick.unmatched()) {
            digest.append("【").append(label).append("】没有找到名为「").append(pick.hint()).append("」的可见设备。\n");
            sources.add(source(domain, "未找到设备", digest, start));
            return;
        }
        List<String> keys = LlmDataDomainCatalog.metricKeys(domain);
        Date since = new Date(System.currentTimeMillis() - hours * 3600_000L);
        Long userId = userDataScopeService.currentUserId();
        boolean viewAll = userDataScopeService.canViewAllUserData();
        String keysCsv = String.join(",", keys);
        String idCsv = pick.idCsv();
        int restricted = pick.restricted() ? 1 : 0;
        List<Map<String, Object>> rows = dataReportRecordDao.selectLatestMetricSnapshots(
                since, keysCsv, restricted, idCsv, userId, viewAll);
        Long abnormal = dataReportRecordDao.countAbnormalMetrics(
                since, keysCsv, restricted, idCsv, userId, viewAll);
        List<Map<String, Object>> recentAbnormal = dataReportRecordDao.selectRecentAbnormalMetrics(
                since, keysCsv, restricted, idCsv, userId, viewAll);

        Map<String, List<Map<String, Object>>> byDevice = new LinkedHashMap<>();
        if (rows != null) {
            for (Map<String, Object> row : rows) {
                String deviceKey = deviceKey(row);
                byDevice.computeIfAbsent(deviceKey, key -> new ArrayList<>()).add(row);
                if (byDevice.size() > LlmDataDomainCatalog.MAX_DEVICES) {
                    byDevice.remove(deviceKey);
                    break;
                }
            }
        }
        digest.append("【").append(label).append("】近").append(hours).append("小时，每个指标只保留最新一条。");
        digest.append(pick.note());
        if (byDevice.size() >= LlmDataDomainCatalog.MAX_DEVICES) {
            digest.append("设备超过 ").append(LlmDataDomainCatalog.MAX_DEVICES).append(" 台时只保留最近上报的 ")
                    .append(LlmDataDomainCatalog.MAX_DEVICES).append(" 台。");
        }
        digest.append('\n');
        if (byDevice.isEmpty()) {
            digest.append("该时间窗内没有").append(label).append("上报。不要编造数值。\n");
            sources.add(source(domain, "近" + hours + "小时 · 无数据", digest, start));
            return;
        }
        for (Map.Entry<String, List<Map<String, Object>>> entry : byDevice.entrySet()) {
            digest.append("设备 ").append(displayName(entry.getValue().get(0), pick)).append("：\n");
            for (Map<String, Object> row : entry.getValue()) {
                digest.append("- ").append(StringUtils.defaultIfBlank(str(row.get("metricName")), str(row.get("metricKey"))))
                        .append('=').append(number(row.get("value")))
                        .append(" | ").append(statusText(row.get("status")))
                        .append(" | ").append(formatTime(row.get("reportTime")));
                String range = str(row.get("valueRange"));
                if (StringUtils.isNotBlank(range)) {
                    digest.append(" | 含义：").append(range.length() > 60 ? range.substring(0, 60) + "…" : range);
                }
                digest.append('\n');
                if (digest.length() > DIGEST_BUDGET) {
                    digest.append("（指标摘录已达到长度上限）\n");
                    break;
                }
            }
            if (digest.length() > DIGEST_BUDGET) {
                break;
            }
        }
        long abnormalCount = abnormal == null ? 0L : abnormal;
        digest.append("时间窗内异常条数：").append(abnormalCount).append("。\n");
        if (recentAbnormal != null && !recentAbnormal.isEmpty()) {
            digest.append("最近异常：\n");
            for (Map<String, Object> row : recentAbnormal) {
                digest.append("- ").append(displayName(row, pick)).append(" | ")
                        .append(str(row.get("metricName"))).append('=').append(number(row.get("value")))
                        .append(" | ").append(formatTime(row.get("reportTime"))).append('\n');
            }
        }
        sources.add(source(domain, "近" + hours + "小时 · " + byDevice.size() + "台设备", digest, start));
    }

    private void appendTrend(StringBuilder digest, List<LlmChatSourceVO> sources, String domain, DevicePick pick,
            int hours) {
        int start = digest.length();
        String label = LlmDataDomainCatalog.label(domain);
        String grainWord = hours > TREND_HOUR_LIMIT ? "按天" : "按小时";
        if (pick.unmatched()) {
            digest.append("【").append(label).append("】没有找到名为「").append(pick.hint()).append("」的可见设备。\n");
            sources.add(source(domain, "未找到设备", digest, start));
            return;
        }
        List<String> keys = LlmMetricDictionary.trendKeys(domain);
        Date since = new Date(System.currentTimeMillis() - hours * 3600_000L);
        Long userId = userDataScopeService.currentUserId();
        boolean viewAll = userDataScopeService.canViewAllUserData();
        String grain = hours > TREND_HOUR_LIMIT ? "%Y-%m-%d" : "%Y-%m-%d %H:00";
        List<Map<String, Object>> rows = dataReportRecordDao.selectMetricTrend(
                since, String.join(",", keys), pick.restricted() ? 1 : 0, pick.idCsv(), userId, viewAll,
                CHINA_OFFSET_HOURS, grain);

        Map<String, String> deviceNames = new LinkedHashMap<>();
        Map<String, Map<String, TreeMap<String, BigDecimal>>> values = new LinkedHashMap<>();
        if (rows != null) {
            for (Map<String, Object> row : rows) {
                String deviceKey = deviceKey(row);
                if (!values.containsKey(deviceKey) && values.size() >= LlmDataDomainCatalog.MAX_DEVICES) {
                    continue;
                }
                BigDecimal value = toDecimal(row.get("value"));
                String bucket = str(row.get("bucket"));
                if (value == null || StringUtils.isBlank(bucket)) {
                    continue;
                }
                deviceNames.putIfAbsent(deviceKey, displayName(row, pick));
                values.computeIfAbsent(deviceKey, key -> new LinkedHashMap<>())
                        .computeIfAbsent(str(row.get("metricKey")), key -> new TreeMap<>())
                        .put(bucket, value);
            }
        }
        if (LlmDataDomainCatalog.RATIO.equals(domain)) {
            addComputedEggFeed(values);
        }

        digest.append("【").append(label).append("】近").append(hours).append("小时，").append(grainWord)
                .append("，每个时间桶保留最后一条。");
        digest.append(LlmMetricDictionary.trendNote(domain));
        digest.append(pick.note()).append('\n');
        if (values.isEmpty()) {
            digest.append("该时间窗内没有").append(label).append("的趋势数据。不要编造数值。\n");
            sources.add(source(domain, "近" + hours + "小时 · " + grainWord + " · 无数据", digest, start));
            return;
        }
        List<String> metricOrder = new ArrayList<>(keys);
        if (LlmDataDomainCatalog.RATIO.equals(domain)) {
            metricOrder.add(LlmMetricDictionary.EGG_FEED_COMPUTED);
        }
        for (Map.Entry<String, Map<String, TreeMap<String, BigDecimal>>> device : values.entrySet()) {
            digest.append("设备 ").append(deviceNames.getOrDefault(device.getKey(), device.getKey())).append("：\n");
            for (String key : metricOrder) {
                TreeMap<String, BigDecimal> points = device.getValue().get(key);
                if (points == null || points.isEmpty()) {
                    continue;
                }
                appendTrendSummary(digest, LlmMetricDictionary.labelOf(key), points);
                if (digest.length() > DIGEST_BUDGET) {
                    digest.append("（趋势摘录已达到长度上限）\n");
                    break;
                }
            }
            if (digest.length() > DIGEST_BUDGET) {
                break;
            }
        }
        if (values.size() > TREND_CHART_DEVICES) {
            digest.append("曲线只画前 ").append(TREND_CHART_DEVICES).append(" 台设备。\n");
        }
        Long abnormal = dataReportRecordDao.countAbnormalMetrics(
                since, String.join(",", keys), pick.restricted() ? 1 : 0, pick.idCsv(), userId, viewAll);
        digest.append("时间窗内这些指标的异常条数：").append(abnormal == null ? 0 : abnormal).append("。\n");

        LlmChatSourceVO vo = source(domain,
                "近" + hours + "小时 · " + grainWord + " · " + values.size() + "台设备", digest, start);
        List<LlmChatChartVO> charts = buildTrendCharts(metricOrder, deviceNames, values);
        if (!charts.isEmpty()) {
            vo.setCharts(charts);
        }
        sources.add(vo);
    }

    private static void addComputedEggFeed(Map<String, Map<String, TreeMap<String, BigDecimal>>> values) {
        for (Map<String, TreeMap<String, BigDecimal>> metrics : values.values()) {
            TreeMap<String, BigDecimal> eggs = metrics.get(LlmMetricDictionary.EGG_TOTAL);
            TreeMap<String, BigDecimal> feed = metrics.get(LlmMetricDictionary.FEED_CONSUMPTION);
            if (eggs == null || feed == null) {
                continue;
            }
            TreeMap<String, BigDecimal> computed = new TreeMap<>();
            for (Map.Entry<String, BigDecimal> egg : eggs.entrySet()) {
                BigDecimal used = feed.get(egg.getKey());
                if (used == null || used.compareTo(BigDecimal.ZERO) == 0 || egg.getValue() == null) {
                    continue;
                }
                computed.put(egg.getKey(), egg.getValue().divide(used, 4, java.math.RoundingMode.HALF_UP));
            }
            if (!computed.isEmpty()) {
                metrics.put(LlmMetricDictionary.EGG_FEED_COMPUTED, computed);
            }
        }
    }

    private static void appendTrendSummary(StringBuilder digest, String label, TreeMap<String, BigDecimal> points) {
        BigDecimal min = null;
        BigDecimal max = null;
        String minAt = "";
        String maxAt = "";
        for (Map.Entry<String, BigDecimal> point : points.entrySet()) {
            if (min == null || point.getValue().compareTo(min) < 0) {
                min = point.getValue();
                minAt = point.getKey();
            }
            if (max == null || point.getValue().compareTo(max) > 0) {
                max = point.getValue();
                maxAt = point.getKey();
            }
        }
        digest.append("- ").append(label)
                .append("：最低 ").append(number(min)).append("（").append(minAt).append("），最高 ")
                .append(number(max)).append("（").append(maxAt).append("），共 ")
                .append(points.size()).append(" 个点\n");
        int shown = 0;
        for (Map.Entry<String, BigDecimal> point : points.entrySet()) {
            if (shown >= TREND_DIGEST_POINTS) {
                digest.append("  …其余 ").append(points.size() - shown).append(" 个点见曲线\n");
                break;
            }
            digest.append("  ").append(point.getKey()).append('=').append(number(point.getValue())).append('\n');
            shown++;
        }
    }

    private static List<LlmChatChartVO> buildTrendCharts(List<String> metricOrder, Map<String, String> deviceNames,
            Map<String, Map<String, TreeMap<String, BigDecimal>>> values) {
        List<LlmChatChartVO> charts = new ArrayList<>();
        List<String> devices = new ArrayList<>();
        for (String deviceKey : values.keySet()) {
            if (devices.size() >= TREND_CHART_DEVICES) {
                break;
            }
            devices.add(deviceKey);
        }
        for (String key : metricOrder) {
            TreeSet<String> buckets = new TreeSet<>();
            int points = 0;
            for (String deviceKey : devices) {
                TreeMap<String, BigDecimal> series = values.get(deviceKey).get(key);
                if (series == null) {
                    continue;
                }
                buckets.addAll(series.keySet());
                points += series.size();
            }
            if (points < 2 || buckets.size() < 2) {
                continue;
            }
            LlmChatChartVO chart = new LlmChatChartVO();
            chart.setTitle(LlmMetricDictionary.labelOf(key));
            chart.setUnit(LlmMetricDictionary.unitOf(key));
            chart.setCategories(new ArrayList<>(buckets));
            List<LlmChatSeriesVO> seriesList = new ArrayList<>();
            for (String deviceKey : devices) {
                TreeMap<String, BigDecimal> series = values.get(deviceKey).get(key);
                if (series == null || series.isEmpty()) {
                    continue;
                }
                LlmChatSeriesVO line = new LlmChatSeriesVO();
                line.setName(deviceNames.getOrDefault(deviceKey, deviceKey));
                List<Double> data = new ArrayList<>();
                for (String bucket : buckets) {
                    BigDecimal value = series.get(bucket);
                    data.add(value == null ? null : value.doubleValue());
                }
                line.setData(data);
                seriesList.add(line);
            }
            if (seriesList.isEmpty()) {
                continue;
            }
            chart.setSeries(seriesList);
            charts.add(chart);
        }
        return charts;
    }

    private DevicePick resolveDevices(String hint) {
        boolean viewAll = userDataScopeService.canViewAllUserData();
        Long userId = userDataScopeService.currentUserId();
        List<Map<String, Object>> devices = dataReportRecordDao.selectVisibleDevices(userId, viewAll);
        if (devices == null) {
            devices = List.of();
        }
        if (StringUtils.isBlank(hint)) {
            return DevicePick.all(devices);
        }
        String needle = hint.trim().toLowerCase(Locale.ROOT);
        List<Map<String, Object>> matched = new ArrayList<>();
        for (Map<String, Object> device : devices) {
            String name = str(device.get("name")).toLowerCase(Locale.ROOT);
            String mac = str(device.get("macAddress")).toLowerCase(Locale.ROOT);
            String deviceId = str(device.get("deviceId")).toLowerCase(Locale.ROOT);
            if (name.contains(needle) || mac.contains(needle) || deviceId.contains(needle)
                    || needle.contains(mac) && mac.length() >= 4) {
                matched.add(device);
            }
        }
        if (matched.isEmpty()) {
            return DevicePick.unmatched(hint.trim());
        }
        return DevicePick.matched(hint.trim(), matched);
    }

    private static LlmChatSourceVO source(String domain, String detail, StringBuilder digest, int start) {
        LlmChatSourceVO vo = new LlmChatSourceVO();
        vo.setDomain(domain);
        vo.setLabel(LlmDataDomainCatalog.label(domain));
        vo.setDetail(detail);
        vo.setEvidence(digest.substring(start).trim());
        return vo;
    }

    private static String deviceKey(Map<String, Object> row) {
        String mac = str(row.get("macAddress"));
        if (StringUtils.isNotBlank(mac)) {
            return mac;
        }
        return str(row.get("deviceId"));
    }

    /** 有别名时用别名。别名缺失时才退回 MAC 或设备 ID。 */
    private static String displayName(Map<String, Object> row, DevicePick pick) {
        String mac = str(row.get("macAddress"));
        String deviceId = str(row.get("deviceId"));
        String fromRow = str(row.get("deviceName"));
        if (isDeviceName(fromRow, mac, deviceId)) {
            return fromRow;
        }
        String fromPick = pick.nameOf(StringUtils.defaultIfBlank(mac, deviceId));
        if (isDeviceName(fromPick, mac, deviceId)) {
            return fromPick;
        }
        if (StringUtils.isNotBlank(fromRow)) {
            return fromRow;
        }
        if (StringUtils.isNotBlank(fromPick)) {
            return fromPick;
        }
        return StringUtils.defaultIfBlank(mac, deviceId);
    }

    private static boolean isDeviceName(String name, String mac, String deviceId) {
        if (StringUtils.isBlank(name)) {
            return false;
        }
        return !name.equalsIgnoreCase(mac) && !name.equalsIgnoreCase(deviceId);
    }

    private static String formatTime(Object value) {
        if (value instanceof Date date) {
            return CHINA_TIME.format(Instant.ofEpochMilli(date.getTime()));
        }
        return "";
    }

    private static String statusText(Object status) {
        if (status == null) {
            return "未知";
        }
        String text = String.valueOf(status);
        return "0".equals(text) ? "异常" : "正常";
    }

    private static String number(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof BigDecimal decimal) {
            return decimal.stripTrailingZeros().toPlainString();
        }
        return String.valueOf(value);
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private static final class DevicePick {
        private final boolean unmatched;
        private final boolean restricted;
        private final String hint;
        private final String idCsv;
        private final String singleMac;
        private final String note;
        private final Map<String, String> names;

        private DevicePick(boolean unmatched, boolean restricted, String hint, String idCsv, String singleMac,
                String note, Map<String, String> names) {
            this.unmatched = unmatched;
            this.restricted = restricted;
            this.hint = hint;
            this.idCsv = idCsv;
            this.singleMac = singleMac;
            this.note = note;
            this.names = names;
        }

        static DevicePick all(List<Map<String, Object>> devices) {
            int visible = devices == null ? 0 : devices.size();
            String note = visible == 0 ? "当前账号下没有可见设备。" : "未指定设备，汇总可见设备。";
            return new DevicePick(false, false, "", "", null, note, nameIndex(devices));
        }

        static DevicePick unmatched(String hint) {
            return new DevicePick(true, true, hint, "", null, "", Map.of());
        }

        static DevicePick matched(String hint, List<Map<String, Object>> devices) {
            List<String> ids = new ArrayList<>();
            String onlyMac = null;
            for (Map<String, Object> device : devices) {
                String mac = str(device.get("macAddress"));
                String deviceId = str(device.get("deviceId"));
                if (StringUtils.isNotBlank(mac)) {
                    ids.add(mac.toLowerCase(Locale.ROOT));
                    onlyMac = mac;
                }
                if (StringUtils.isNotBlank(deviceId)) {
                    ids.add(deviceId.toLowerCase(Locale.ROOT));
                }
            }
            Map<String, String> names = nameIndex(devices);
            String note = devices.size() == 1
                    ? "已按设备「" + hint + "」收窄。"
                    : "「" + hint + "」匹配到 " + devices.size() + " 台设备。";
            return new DevicePick(false, true, hint, String.join(",", ids),
                    devices.size() == 1 ? onlyMac : null, note, names);
        }

        boolean unmatched() {
            return unmatched;
        }

        boolean restricted() {
            return restricted;
        }

        String hint() {
            return hint;
        }

        String idCsv() {
            return idCsv;
        }

        String singleMac() {
            return singleMac;
        }

        String note() {
            return note;
        }

        static Map<String, String> nameIndex(List<Map<String, Object>> devices) {
            Map<String, String> names = new LinkedHashMap<>();
            if (devices == null) {
                return names;
            }
            for (Map<String, Object> device : devices) {
                String mac = str(device.get("macAddress"));
                String deviceId = str(device.get("deviceId"));
                String name = str(device.get("name"));
                if (StringUtils.isNotBlank(mac)) {
                    names.put(mac, StringUtils.defaultIfBlank(name, mac));
                    names.put(mac.toLowerCase(Locale.ROOT), StringUtils.defaultIfBlank(name, mac));
                }
                if (StringUtils.isNotBlank(deviceId)) {
                    names.put(deviceId, StringUtils.defaultIfBlank(name, deviceId));
                    names.put(deviceId.toLowerCase(Locale.ROOT), StringUtils.defaultIfBlank(name, deviceId));
                }
            }
            return names;
        }

        String nameOf(String key) {
            if (key == null) {
                return "";
            }
            String name = names.get(key);
            if (name != null) {
                return name;
            }
            return names.getOrDefault(key.toLowerCase(Locale.ROOT), "");
        }
    }
}
