package xiaozhi.modules.llm.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import cn.hutool.json.JSONUtil;
import xiaozhi.modules.llm.dto.LlmChatMessageDTO;
import xiaozhi.modules.llm.service.impl.LlmChatOrchestrator;
import xiaozhi.modules.llm.vo.LlmChatChartVO;
import xiaozhi.modules.llm.vo.LlmChatSeriesVO;
import xiaozhi.modules.llm.vo.LlmChatSourceVO;

class LlmChatIntentParserTest {

    @Test
    void parsesJsonAndDropsNone() {
        LlmChatIntent intent = LlmChatIntentParser.parse("""
                好的
                {"domains":["none","waterline"],"device":"1号舍","hours":48}
                """);

        assertEquals(1, intent.domains().size());
        assertEquals(LlmDataDomainCatalog.WATERLINE, intent.domains().get(0));
        assertEquals("1号舍", intent.device());
        assertEquals(48, intent.hours());
    }

    @Test
    void keepsAtMostTwoDomainsInStableOrder() {
        LlmChatIntent intent = LlmChatIntentParser.parse(
                "{\"domains\":[\"climate\",\"feedline\",\"chat\"],\"device\":\"\",\"hours\":0}");

        assertEquals(2, intent.domains().size());
        assertEquals(LlmDataDomainCatalog.CHAT, intent.domains().get(0));
        assertEquals(LlmDataDomainCatalog.FEEDLINE, intent.domains().get(1));
        assertEquals(0, intent.hours());
    }

    @Test
    void returnsNullWhenTextIsNotJson() {
        assertNull(LlmChatIntentParser.parse("我不确定该看哪一类"));
    }

    @Test
    void keywordsTreatWaterTemperatureAsWaterline() {
        LlmChatIntent water = LlmChatIntentParser.fromKeywords("看看水温高不高");
        assertEquals(LlmDataDomainCatalog.WATERLINE, water.domains().get(0));

        LlmChatIntent climate = LlmChatIntentParser.fromKeywords("分析一下环控温度和湿度");
        assertTrue(climate.domains().contains(LlmDataDomainCatalog.CLIMATE));

        LlmChatIntent gas = LlmChatIntentParser.fromKeywords("舍内甲醛和TVOC怎么样");
        assertTrue(gas.domains().contains(LlmDataDomainCatalog.CLIMATE));
    }

    @Test
    void keywordsRecognizeEggRatioAndAccount() {
        LlmChatIntent egg = LlmChatIntentParser.fromKeywords("上周产蛋量多少");
        assertTrue(egg.domains().contains(LlmDataDomainCatalog.EGG));
        assertEquals(168, egg.hours());

        LlmChatIntent waterFeed = LlmChatIntentParser.fromKeywords("水料比多少");
        assertEquals(LlmDataDomainCatalog.RATIO, waterFeed.domains().get(0));

        LlmChatIntent eggFeed = LlmChatIntentParser.fromKeywords("蛋料比怎么样");
        assertEquals(1, eggFeed.domains().size());
        assertEquals(LlmDataDomainCatalog.RATIO, eggFeed.domains().get(0));

        LlmChatIntent devices = LlmChatIntentParser.fromKeywords("目前有几台设备");
        assertTrue(devices.domains().contains(LlmDataDomainCatalog.ACCOUNT));

        LlmChatIntent prompt = LlmChatIntentParser.fromKeywords("目前智能体的提示词是什么");
        assertTrue(prompt.domains().contains(LlmDataDomainCatalog.ACCOUNT));
    }

    @Test
    void mergeRecoversDomainsWhenModelReturnsNone() {
        LlmChatIntent model = LlmChatIntentParser.parse(
                "{\"domains\":[\"none\"],\"device\":\"\",\"hours\":0}");
        LlmChatIntent keywords = LlmChatIntentParser.fromKeywords("水料比多少");

        LlmChatIntent merged = LlmChatIntentParser.merge(model, keywords, "水料比多少");
        assertEquals(1, merged.domains().size());
        assertEquals(LlmDataDomainCatalog.RATIO, merged.domains().get(0));
    }

    @Test
    void mergeKeepsAccountWhenModelMisclassifiesAsChat() {
        LlmChatIntent model = LlmChatIntentParser.parse(
                "{\"domains\":[\"chat\"],\"device\":\"\",\"hours\":0}");
        LlmChatIntent keywords = LlmChatIntentParser.fromKeywords("目前有几台设备");

        LlmChatIntent merged = LlmChatIntentParser.merge(model, keywords, "目前有几台设备");
        assertTrue(merged.domains().contains(LlmDataDomainCatalog.ACCOUNT));
        assertTrue(merged.domains().contains(LlmDataDomainCatalog.CHAT));
    }

    @Test
    void mergeFillsHoursFromQuestionWhenModelHoursIsZero() {
        LlmChatIntent model = LlmChatIntentParser.parse(
                "{\"domains\":[\"egg\"],\"device\":\"\",\"hours\":0}");
        LlmChatIntent keywords = LlmChatIntentParser.fromKeywords("上周产蛋量多少");

        LlmChatIntent merged = LlmChatIntentParser.merge(model, keywords, "上周产蛋量多少");
        assertTrue(merged.domains().contains(LlmDataDomainCatalog.EGG));
        assertEquals(168, merged.hours());
    }

    @Test
    void hoursFromTextRecognizesCommonPhrases() {
        assertEquals(168, LlmChatIntentParser.hoursFromText("看看上周的数据"));
        assertEquals(24, LlmChatIntentParser.hoursFromText("昨天产蛋怎么样"));
        assertEquals(24, LlmChatIntentParser.hoursFromText("今天水线如何"));
        assertEquals(LlmDataDomainCatalog.MAX_HOURS, LlmChatIntentParser.hoursFromText("本月耗料"));
        assertEquals(0, LlmChatIntentParser.hoursFromText("随便问问"));
    }

    @Test
    void eggDomainExposesEggCountKeys() {
        assertTrue(LlmDataDomainCatalog.metricKeys(LlmDataDomainCatalog.EGG)
                .contains("mb-mcp_eggCountTotal"));
        assertTrue(LlmDataDomainCatalog.metricKeys(LlmDataDomainCatalog.RATIO)
                .contains("mb-mcp_waterFeedRatio"));
        assertEquals("环控", LlmDataDomainCatalog.label(LlmDataDomainCatalog.CLIMATE));
        assertTrue(LlmDataDomainCatalog.metricKeys(LlmDataDomainCatalog.CLIMATE)
                .contains("mb-mcp_environmentTemperature"));
        assertTrue(LlmDataDomainCatalog.metricKeys(LlmDataDomainCatalog.CLIMATE)
                .contains("mb-mcp_environmentHcho"));
        assertEquals("账号数据", LlmDataDomainCatalog.label(LlmDataDomainCatalog.ACCOUNT));
    }

    @Test
    void shortFollowUpKeepsPreviousQuestion() {
        LlmChatMessageDTO first = new LlmChatMessageDTO();
        first.setRole("user");
        first.setContent("近24小时水线有没有缺水");
        LlmChatMessageDTO second = new LlmChatMessageDTO();
        second.setRole("user");
        second.setContent("再详细一点");

        String question = LlmChatOrchestrator.questionOf(java.util.List.of(first, second));
        assertTrue(question.contains("水线"));
        assertTrue(question.contains("再详细一点"));
    }

    @Test
    void shortNewTopicDoesNotReusePreviousDomain() {
        LlmChatMessageDTO first = new LlmChatMessageDTO();
        first.setRole("user");
        first.setContent("能否去读对话数据");
        LlmChatMessageDTO second = new LlmChatMessageDTO();
        second.setRole("user");
        second.setContent("请分析环控数据");

        String question = LlmChatOrchestrator.questionOf(java.util.List.of(first, second));
        assertEquals("请分析环控数据", question);
    }

    @Test
    void deviceHandoffKeepsPreviousDomainAndReadsNewDevice() {
        LlmChatMessageDTO first = new LlmChatMessageDTO();
        first.setRole("user");
        first.setContent("近24小时水线有没有缺水");
        LlmChatMessageDTO second = new LlmChatMessageDTO();
        second.setRole("user");
        second.setContent("换成3号栋");

        String question = LlmChatOrchestrator.questionOf(java.util.List.of(first, second));
        LlmChatIntent intent = LlmChatIntentParser.merge(null, LlmChatIntentParser.fromKeywords(question), question);
        assertTrue(question.contains("水线"));
        assertTrue(intent.domains().contains(LlmDataDomainCatalog.WATERLINE));
        assertEquals("3号栋", intent.device());
        assertFalse(intent.trend());
    }

    @Test
    void trendWordsSelectTrendAggregation() {
        LlmChatIntent intent = LlmChatIntentParser.fromKeywords("上周哪天产蛋最多");
        assertTrue(intent.domains().contains(LlmDataDomainCatalog.EGG));
        assertEquals(168, intent.hours());
        assertTrue(intent.trend());
        assertTrue(LlmMetricDictionary.trendKeys(LlmDataDomainCatalog.EGG).contains(LlmMetricDictionary.EGG_TOTAL));

        LlmChatIntent model = LlmChatIntentParser.parse(
                "{\"domains\":[\"egg\"],\"device\":\"\",\"hours\":0,\"aggregation\":\"latest\"}");
        LlmChatIntent merged = LlmChatIntentParser.merge(model, intent, "上周哪天产蛋最多");
        assertTrue(merged.trend());
        assertEquals(168, merged.hours());
    }

    @Test
    void deviceFromTextPrefersTheLastLine() {
        assertEquals("3号栋", LlmChatIntentParser.deviceFromText("近24小时水线有没有缺水\n那3号栋"));
        assertEquals("2舍", LlmChatIntentParser.deviceFromText("看看2舍"));
        assertEquals("", LlmChatIntentParser.deviceFromText("上周产蛋量多少"));
    }

    @Test
    void chartJsonKeepsCategories() {
        LlmChatSourceVO source = new LlmChatSourceVO();
        source.setDomain(LlmDataDomainCatalog.EGG);
        source.setLabel("产蛋");
        LlmChatChartVO chart = new LlmChatChartVO();
        chart.setTitle("产蛋累计");
        chart.setCategories(List.of("2026-12-01", "2026-12-02"));
        LlmChatSeriesVO series = new LlmChatSeriesVO();
        series.setName("1号栋");
        List<Double> data = new ArrayList<>();
        data.add(1.0);
        data.add(2.0);
        series.setData(data);
        chart.setSeries(List.of(series));
        source.setCharts(List.of(chart));

        List<LlmChatSourceVO> back = JSONUtil.toList(JSONUtil.toJsonStr(List.of(source)), LlmChatSourceVO.class);
        assertEquals("产蛋累计", back.get(0).getCharts().get(0).getTitle());
        assertEquals(2, back.get(0).getCharts().get(0).getCategories().size());
        assertEquals("1号栋", back.get(0).getCharts().get(0).getSeries().get(0).getName());
    }
}
