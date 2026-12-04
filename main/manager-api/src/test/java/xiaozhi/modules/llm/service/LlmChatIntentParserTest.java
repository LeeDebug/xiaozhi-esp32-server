package xiaozhi.modules.llm.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import xiaozhi.modules.llm.dto.LlmChatMessageDTO;
import xiaozhi.modules.llm.service.impl.LlmChatOrchestrator;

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
}
