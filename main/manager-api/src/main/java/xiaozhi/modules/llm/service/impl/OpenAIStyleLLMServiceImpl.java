package xiaozhi.modules.llm.service.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;
import xiaozhi.common.exception.RenException;
import xiaozhi.modules.llm.dto.LlmChatMessageDTO;
import xiaozhi.modules.llm.service.LLMService;
import xiaozhi.modules.llm.service.LlmChatMessageSanitizer;
import xiaozhi.modules.llm.vo.LlmChatModelVO;
import xiaozhi.modules.llm.vo.LlmChatReplyVO;
import xiaozhi.modules.model.entity.ModelConfigEntity;
import xiaozhi.modules.model.service.ModelConfigService;

/**
 * OpenAI风格API的LLM服务实现
 * 支持阿里云、DeepSeek、ChatGLM等兼容OpenAI API的模型
 */
@Slf4j
@Service
public class OpenAIStyleLLMServiceImpl implements LLMService {

    // 需要禁用思考模式的平台域名及其对应参数
    private static final Map<String, Map<String, Object>> THINKING_DISABLED_DOMAINS = new LinkedHashMap<>();
    static {
        THINKING_DISABLED_DOMAINS.put("aliyuncs.com", Map.of("enable_thinking", false));
        Map<String, Object> thinkingDisabled = Map.of("thinking", Map.of("type", "disabled"));
        THINKING_DISABLED_DOMAINS.put("deepseek.com", thinkingDisabled);
        THINKING_DISABLED_DOMAINS.put("bigmodel.cn", thinkingDisabled);
        THINKING_DISABLED_DOMAINS.put("moonshot.cn", thinkingDisabled);
        THINKING_DISABLED_DOMAINS.put("volces.com", thinkingDisabled);
    }

    private static final String CHAT_SYSTEM_PROMPT = "你是小智管理后台的对话助手。请使用用户的语言，清晰、准确地回答问题。不要编造你无法确认的系统内部数据，也不要输出密钥、令牌或接口地址。";

    @Autowired
    private ModelConfigService modelConfigService;

    private final RestTemplate restTemplate = new RestTemplate();

    /** 对话读超时放宽到 110 秒，避免长回复被默认超时掐断。 */
    private final RestTemplate chatRestTemplate = buildChatRestTemplate();

    private static RestTemplate buildChatRestTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10000);
        factory.setReadTimeout(110000);
        return new RestTemplate(factory);
    }

    /**
     * 根据域名自动禁用思考模式
     */
    private void applyThinkingDisabled(String baseUrl, Map<String, Object> requestBody) {
        for (Map.Entry<String, Map<String, Object>> entry : THINKING_DISABLED_DOMAINS.entrySet()) {
            if (baseUrl.contains(entry.getKey())) {
                requestBody.putAll(entry.getValue());
                log.info("为域名 {} 禁用思考模式，参数: {}", baseUrl, entry.getValue());
                break;
            }
        }
    }

    private static final String DEFAULT_SUMMARY_PROMPT = "你是一个经验丰富的记忆总结者，擅长将对话内容进行总结摘要，遵循以下规则：\n1、总结用户的重要信息，以便在未来的对话中提供更个性化的服务\n2、不要重复总结，不要遗忘之前记忆，除非原来的记忆超过了1800字，否则不要遗忘、不要压缩用户的历史记忆\n3、用户操控的设备音量、播放音乐、天气、退出、不想对话等和用户本身无关的内容，这些信息不需要加入到总结中\n4、聊天内容中的今天的日期时间、今天的天气情况与用户事件无关的数据，这些信息如果当成记忆存储会影响后续对话，这些信息不需要加入到总结中\n5、不要把设备操控的成果结果和失败结果加入到总结中，也不要把用户的一些废话加入到总结中\n6、不要为了总结而总结，如果用户的聊天没有意义，请返回原来的历史记录也是可以的\n7、只需要返回总结摘要，严格控制在1800字内\n8、不要包含代码、xml，不需要解释、注释和说明，保存记忆时仅从对话提取信息，不要混入示例内容\n9、如果提供了历史记忆，请将新对话内容与历史记忆进行智能合并，保留有价值的历史信息，同时添加新的重要信息\n\n历史记忆：\n{history_memory}\n\n新对话内容：\n{conversation}";

    private static final String DEFAULT_TITLE_PROMPT = "请根据以下对话内容，生成一个简洁的会话标题（约15字以内），只返回标题，不要包含任何解释或标点符号：\n{conversation}";

    /**
     * Ollama的OpenAI兼容端点位于{base_url}/v1下，与xiaozhi-server侧ollama provider逻辑保持一致：
     * 先去尾斜杠、再剥离用户误填的完整端点后缀，仅对不含路径的纯主机地址补/v1。
     * 空串返回null，交由上层"配置不完整"必填校验拦截
     */
    private static String normalizeOllamaBaseUrl(String baseUrl) {
        if (baseUrl == null) {
            return null;
        }
        String url = baseUrl.trim();
        if (url.isEmpty()) {
            return null;
        }
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        if (url.endsWith("/chat/completions")) {
            url = url.substring(0, url.length() - "/chat/completions".length());
            while (url.endsWith("/")) {
                url = url.substring(0, url.length() - 1);
            }
        }
        if (url.isEmpty()) {
            return null;
        }
        if (url.replaceFirst("^https?://[^/]+", "").isEmpty()) {
            url = url + "/v1";
        }
        return url;
    }

    @Override
    public String generateSummary(String conversation) {
        return generateSummary(conversation, null, null);
    }

    @Override
    public String generateSummaryWithModel(String conversation, String modelId) {
        return generateSummary(conversation, null, modelId);
    }

    @Override
    public String generateSummary(String conversation, String promptTemplate, String modelId) {
        if (!isAvailable()) {
            log.warn("LLM服务不可用，无法生成总结");
            return "LLM服务不可用，无法生成总结";
        }

        try {
            // 从智控台获取LLM模型配置
            ModelConfigEntity llmConfig;
            if (modelId != null && !modelId.trim().isEmpty()) {
                // 通过具体模型ID获取配置
                llmConfig = modelConfigService.getModelByIdFromCache(modelId);
            } else {
                // 保持向后兼容，使用默认配置
                llmConfig = getDefaultLLMConfig();
            }

            if (llmConfig == null || llmConfig.getConfigJson() == null) {
                log.error("未找到可用的LLM模型配置，modelId: {}", modelId);
                return "未找到可用的LLM模型配置";
            }

            JSONObject configJson = llmConfig.getConfigJson();
            String baseUrl = configJson.getStr("base_url");
            String model = configJson.getStr("model_name");
            String apiKey = configJson.getStr("api_key");
            if ("ollama".equalsIgnoreCase(configJson.getStr("type"))) {
                baseUrl = normalizeOllamaBaseUrl(baseUrl);
                // Ollama免鉴权：未填api_key时兜底为"ollama"，与xiaozhi-server侧ollama.py一致
                if (StringUtils.isBlank(apiKey)) {
                    apiKey = "ollama";
                }
            }
            Double temperature = configJson.getDouble("temperature");
            Integer maxTokens = configJson.getInt("max_tokens");

            if (StringUtils.isBlank(baseUrl) || StringUtils.isBlank(apiKey)) {
                log.error("LLM配置不完整，baseUrl或apiKey为空");
                return "LLM配置不完整，无法生成总结";
            }

            // 构建提示词
            String prompt = (promptTemplate != null ? promptTemplate : DEFAULT_SUMMARY_PROMPT).replace("{conversation}",
                    conversation);

            // 构建请求体
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", model != null ? model : "gpt-3.5-turbo");

            Map<String, Object> message = new HashMap<>();
            message.put("role", "user");
            message.put("content", prompt);

            requestBody.put("messages", List.of(message));
            requestBody.put("temperature", temperature != null ? temperature : 0.7);
            requestBody.put("max_tokens", maxTokens != null ? maxTokens : 2000);

            // 禁用思考模式
            applyThinkingDisabled(baseUrl, requestBody);

            // 发送HTTP请求
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Bearer " + apiKey);

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);

            // 构建完整的API URL
            String apiUrl = baseUrl;
            if (!apiUrl.endsWith("/chat/completions")) {
                if (!apiUrl.endsWith("/")) {
                    apiUrl += "/";
                }
                apiUrl += "chat/completions";
            }

            ResponseEntity<String> response = restTemplate.exchange(
                    apiUrl, HttpMethod.POST, entity, String.class);

            if (response.getStatusCode().is2xxSuccessful()) {
                JSONObject responseJson = JSONUtil.parseObj(response.getBody());
                JSONArray choices = responseJson.getJSONArray("choices");
                if (choices != null && choices.size() > 0) {
                    JSONObject choice = choices.getJSONObject(0);
                    JSONObject messageObj = choice.getJSONObject("message");
                    return messageObj.getStr("content");
                }
            } else {
                log.error("LLM API调用失败，状态码：{}，响应：{}", response.getStatusCode(), response.getBody());
            }
        } catch (Exception e) {
            log.error("调用LLM服务生成总结时发生异常，modelId: {}", modelId, e);
        }

        return "生成总结失败，请稍后重试";
    }

    @Override
    public String generateSummary(String conversation, String promptTemplate) {
        return generateSummary(conversation, promptTemplate, null);
    }

    @Override
    public String generateSummaryWithHistory(String conversation, String historyMemory, String promptTemplate,
            String modelId) {
        if (!isAvailable()) {
            log.warn("LLM服务不可用，无法生成总结");
            return "LLM服务不可用，无法生成总结";
        }

        try {
            // 从智控台获取LLM模型配置
            ModelConfigEntity llmConfig;
            if (modelId != null && !modelId.trim().isEmpty()) {
                llmConfig = modelConfigService.getModelByIdFromCache(modelId);
            } else {
                llmConfig = getDefaultLLMConfig();
            }

            if (llmConfig == null || llmConfig.getConfigJson() == null) {
                log.error("未找到可用的LLM模型配置，modelId: {}", modelId);
                return "未找到可用的LLM模型配置";
            }

            JSONObject configJson = llmConfig.getConfigJson();
            String baseUrl = configJson.getStr("base_url");
            String model = configJson.getStr("model_name");
            String apiKey = configJson.getStr("api_key");
            if ("ollama".equalsIgnoreCase(configJson.getStr("type"))) {
                baseUrl = normalizeOllamaBaseUrl(baseUrl);
                // Ollama免鉴权：未填api_key时兜底为"ollama"，与xiaozhi-server侧ollama.py一致
                if (StringUtils.isBlank(apiKey)) {
                    apiKey = "ollama";
                }
            }

            if (StringUtils.isBlank(baseUrl) || StringUtils.isBlank(apiKey)) {
                log.error("LLM配置不完整，baseUrl或apiKey为空");
                return "LLM配置不完整，无法生成总结";
            }

            // 构建提示词，包含历史记忆
            String prompt = (promptTemplate != null ? promptTemplate : DEFAULT_SUMMARY_PROMPT)
                    .replace("{history_memory}", historyMemory != null ? historyMemory : "无历史记忆")
                    .replace("{conversation}", conversation);

            // 构建请求体
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", model != null ? model : "gpt-3.5-turbo");

            Map<String, Object> message = new HashMap<>();
            message.put("role", "user");
            message.put("content", prompt);

            requestBody.put("messages", List.of(message));
            requestBody.put("temperature", 0.2);
            requestBody.put("max_tokens", 2000);

            // 禁用思考模式
            applyThinkingDisabled(baseUrl, requestBody);

            // 发送HTTP请求
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Bearer " + apiKey);

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);

            // 构建完整的API URL
            String apiUrl = baseUrl;
            if (!apiUrl.endsWith("/chat/completions")) {
                if (!apiUrl.endsWith("/")) {
                    apiUrl += "/";
                }
                apiUrl += "chat/completions";
            }

            ResponseEntity<String> response = restTemplate.exchange(
                    apiUrl, HttpMethod.POST, entity, String.class);

            if (response.getStatusCode().is2xxSuccessful()) {
                JSONObject responseJson = JSONUtil.parseObj(response.getBody());
                JSONArray choices = responseJson.getJSONArray("choices");
                if (choices != null && choices.size() > 0) {
                    JSONObject choice = choices.getJSONObject(0);
                    JSONObject messageObj = choice.getJSONObject("message");
                    return messageObj.getStr("content");
                }
            } else {
                log.error("LLM API调用失败，状态码：{}，响应：{}", response.getStatusCode(), response.getBody());
            }
        } catch (Exception e) {
            log.error("调用LLM服务生成总结时发生异常，modelId: {}", modelId, e);
        }

        return "生成总结失败，请稍后重试";
    }

    @Override
    public boolean isAvailable() {
        try {
            ModelConfigEntity defaultLLMConfig = getDefaultLLMConfig();
            if (defaultLLMConfig == null || defaultLLMConfig.getConfigJson() == null) {
                return false;
            }

            JSONObject configJson = defaultLLMConfig.getConfigJson();
            String baseUrl = configJson.getStr("base_url");
            String apiKey = configJson.getStr("api_key");

            // Ollama免鉴权：不要求api_key
            boolean ollama = "ollama".equalsIgnoreCase(configJson.getStr("type"));
            return baseUrl != null && !baseUrl.trim().isEmpty() &&
                    (ollama || (apiKey != null && !apiKey.trim().isEmpty()));
        } catch (Exception e) {
            log.error("检查LLM服务可用性时发生异常：", e);
            return false;
        }
    }

    @Override
    public boolean isAvailable(String modelId) {
        try {
            if (modelId == null || modelId.trim().isEmpty()) {
                return isAvailable();
            }

            // 通过具体模型ID获取配置
            ModelConfigEntity modelConfig = modelConfigService.getModelByIdFromCache(modelId);
            if (modelConfig == null || modelConfig.getConfigJson() == null) {
                log.warn("未找到指定的LLM模型配置，modelId: {}", modelId);
                return false;
            }

            JSONObject configJson = modelConfig.getConfigJson();
            String baseUrl = configJson.getStr("base_url");
            String apiKey = configJson.getStr("api_key");

            // Ollama免鉴权：不要求api_key
            boolean ollama = "ollama".equalsIgnoreCase(configJson.getStr("type"));
            return baseUrl != null && !baseUrl.trim().isEmpty() &&
                    (ollama || (apiKey != null && !apiKey.trim().isEmpty()));
        } catch (Exception e) {
            log.error("检查LLM服务可用性时发生异常，modelId: {}", modelId, e);
            return false;
        }
    }

    /**
     * 从智控台获取默认的LLM模型配置
     */
    private ModelConfigEntity getDefaultLLMConfig() {
        try {
            // 获取所有启用的LLM模型配置
            List<ModelConfigEntity> llmConfigs = modelConfigService.getEnabledModelsByType("LLM");
            if (llmConfigs == null || llmConfigs.isEmpty()) {
                return null;
            }

            // 优先返回默认配置，如果没有默认配置则返回第一个启用的配置
            for (ModelConfigEntity config : llmConfigs) {
                if (config.getIsDefault() != null && config.getIsDefault() == 1) {
                    return config;
                }
            }

            return llmConfigs.get(0);
        } catch (Exception e) {
            log.error("获取LLM模型配置时发生异常：", e);
            return null;
        }
    }

    @Override
    public String generateTitle(String conversation, String modelId) {
        if (!isAvailable()) {
            log.warn("LLM服务不可用，无法生成标题");
            return null;
        }

        try {
            ModelConfigEntity llmConfig;
            if (modelId != null && !modelId.trim().isEmpty()) {
                llmConfig = modelConfigService.getModelByIdFromCache(modelId);
            } else {
                llmConfig = getDefaultLLMConfig();
            }

            if (llmConfig == null || llmConfig.getConfigJson() == null) {
                log.error("未找到可用的LLM模型配置，modelId: {}", modelId);
                return null;
            }

            JSONObject configJson = llmConfig.getConfigJson();
            String baseUrl = configJson.getStr("base_url");
            String model = configJson.getStr("model_name");
            String apiKey = configJson.getStr("api_key");
            if ("ollama".equalsIgnoreCase(configJson.getStr("type"))) {
                baseUrl = normalizeOllamaBaseUrl(baseUrl);
                // Ollama免鉴权：未填api_key时兜底为"ollama"，与xiaozhi-server侧ollama.py一致
                if (StringUtils.isBlank(apiKey)) {
                    apiKey = "ollama";
                }
            }

            if (StringUtils.isBlank(baseUrl) || StringUtils.isBlank(apiKey)) {
                log.error("LLM配置不完整，baseUrl或apiKey为空");
                return null;
            }

            String prompt = DEFAULT_TITLE_PROMPT.replace("{conversation}", conversation);

            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", model != null ? model : "gpt-3.5-turbo");

            Map<String, Object> message = new HashMap<>();
            message.put("role", "user");
            message.put("content", prompt);

            requestBody.put("messages", List.of(message));
            requestBody.put("temperature", 0.3);
            requestBody.put("max_tokens", 50);

            // 禁用思考模式
            applyThinkingDisabled(baseUrl, requestBody);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Bearer " + apiKey);

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);

            String apiUrl = baseUrl;
            if (!apiUrl.endsWith("/chat/completions")) {
                if (!apiUrl.endsWith("/")) {
                    apiUrl += "/";
                }
                apiUrl += "chat/completions";
            }

            ResponseEntity<String> response = restTemplate.exchange(
                    apiUrl, HttpMethod.POST, entity, String.class);

            if (response.getStatusCode().is2xxSuccessful()) {
                JSONObject responseJson = JSONUtil.parseObj(response.getBody());
                JSONArray choices = responseJson.getJSONArray("choices");
                if (choices != null && choices.size() > 0) {
                    JSONObject choice = choices.getJSONObject(0);
                    JSONObject messageObj = choice.getJSONObject("message");
                    String title = messageObj.getStr("content");
                    if (StringUtils.isNotBlank(title)) {
                        title = title.trim().replaceAll("[，。！？、：；''\"\"【】（）]", "");
                        if (title.length() > 15) {
                            title = title.substring(0, 15);
                        }
                        return title;
                    }
                }
            } else {
                log.error("LLM API调用失败，状态码：{}，响应：{}", response.getStatusCode(), response.getBody());
            }
        } catch (Exception e) {
            log.error("调用LLM服务生成标题时发生异常，modelId: {}", modelId, e);
        }

        return null;
    }

    @Override
    public LlmChatModelVO currentDefaultModel() {
        LlmChatModelVO vo = new LlmChatModelVO();
        ModelConfigEntity config = getDefaultLLMConfig();
        if (config == null) {
            vo.setAvailable(false);
            return vo;
        }
        fillModelIdentity(vo, config);
        vo.setAvailable(isAvailable(config.getId()));
        return vo;
    }

    @Override
    public LlmChatReplyVO chat(List<LlmChatMessageDTO> messages) {
        return chat(messages, null);
    }

    @Override
    public LlmChatReplyVO chat(List<LlmChatMessageDTO> messages, String dataContext) {
        List<Map<String, String>> history = LlmChatMessageSanitizer.sanitize(messages);
        List<Map<String, Object>> payloadMessages = new ArrayList<>();
        for (Map<String, String> item : history) {
            Map<String, Object> message = new HashMap<>();
            message.put("role", item.get("role"));
            message.put("content", item.get("content"));
            payloadMessages.add(message);
        }
        String systemPrompt = CHAT_SYSTEM_PROMPT;
        Integer maxTokens = null;
        if (StringUtils.isNotBlank(dataContext)) {
            // 数据放在最后一条用户消息里。只放系统提示时，模型会把它当成不能复述的内部信息。
            systemPrompt = "你是小智管理后台的对话助手。用户最后一条消息末尾附有本轮查询结果。"
                    + "必须直接依据这些数据回答，并写出关键记录或数值。"
                    + "禁止声称无法读取、无法访问或没有权限。如果之前的回复说过无法读取，以本轮查询结果为准。"
                    + "数据中没有的内容要明确说明没有。不要输出密钥。";
            appendEvidence(payloadMessages, dataContext);
            maxTokens = 2500;
        }
        ModelCall call = callDefaultModel(systemPrompt, payloadMessages, null, maxTokens);
        LlmChatReplyVO reply = new LlmChatReplyVO();
        reply.setContent(call.content());
        reply.setModelId(call.modelId());
        reply.setModelName(call.modelName());
        reply.setApiModel(call.apiModel());
        return reply;
    }

    @Override
    public String complete(String systemPrompt, String userContent) {
        Map<String, Object> message = new HashMap<>();
        message.put("role", "user");
        message.put("content", userContent == null ? "" : userContent);
        return callDefaultModel(systemPrompt, List.of(message), 0.0, 300).content();
    }

    private static void appendEvidence(List<Map<String, Object>> payloadMessages, String dataContext) {
        for (int i = payloadMessages.size() - 1; i >= 0; i--) {
            Map<String, Object> message = payloadMessages.get(i);
            if (!"user".equals(message.get("role"))) {
                continue;
            }
            message.put("content", message.get("content")
                    + "\n\n【本轮已查询到的数据，请据此回答】\n" + dataContext);
            return;
        }
    }

    /**
     * temperature 或 maxTokens 为空时，沿用模型配置里的值。
     */
    private ModelCall callDefaultModel(String systemPrompt, List<Map<String, Object>> messages, Double temperature,
            Integer maxTokens) {
        ModelConfigEntity llmConfig = getDefaultLLMConfig();
        if (llmConfig == null || llmConfig.getConfigJson() == null) {
            throw new RenException("未找到可用的默认主语言模型，请先在模型配置中启用并设为默认");
        }
        if (!isAvailable(llmConfig.getId())) {
            throw new RenException("默认主语言模型配置不完整，无法对话");
        }

        JSONObject configJson = llmConfig.getConfigJson();
        String baseUrl = configJson.getStr("base_url");
        String model = configJson.getStr("model_name");
        String apiKey = configJson.getStr("api_key");
        if ("ollama".equalsIgnoreCase(configJson.getStr("type"))) {
            baseUrl = normalizeOllamaBaseUrl(baseUrl);
            if (StringUtils.isBlank(apiKey)) {
                apiKey = "ollama";
            }
        }
        if (StringUtils.isBlank(baseUrl) || StringUtils.isBlank(apiKey)) {
            throw new RenException("默认主语言模型配置不完整，无法对话");
        }

        List<Map<String, Object>> payloadMessages = new ArrayList<>();
        Map<String, Object> system = new HashMap<>();
        system.put("role", "system");
        system.put("content", systemPrompt);
        payloadMessages.add(system);
        payloadMessages.addAll(messages);

        Double configuredTemperature = configJson.getDouble("temperature");
        Integer configuredMaxTokens = configJson.getInt("max_tokens");
        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", StringUtils.isNotBlank(model) ? model : "gpt-3.5-turbo");
        requestBody.put("messages", payloadMessages);
        requestBody.put("temperature", temperature != null ? temperature
                : (configuredTemperature != null ? configuredTemperature : 0.7));
        requestBody.put("max_tokens", maxTokens != null ? maxTokens
                : (configuredMaxTokens != null ? configuredMaxTokens : 2000));
        applyThinkingDisabled(baseUrl, requestBody);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + apiKey);
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);

        String apiUrl = baseUrl;
        if (!apiUrl.endsWith("/chat/completions")) {
            if (!apiUrl.endsWith("/")) {
                apiUrl += "/";
            }
            apiUrl += "chat/completions";
        }

        try {
            ResponseEntity<String> response = chatRestTemplate.exchange(
                    apiUrl, HttpMethod.POST, entity, String.class);
            String content = extractAssistantContent(response.getBody());
            if (StringUtils.isBlank(content)) {
                throw new RenException("模型未返回有效回复");
            }
            return new ModelCall(content, llmConfig.getId(), llmConfig.getModelName(), model);
        } catch (RenException e) {
            throw e;
        } catch (ResourceAccessException e) {
            log.error("调用默认主语言模型超时或网络不可达, modelId={}", llmConfig.getId(), e);
            throw new RenException("大模型响应超时，请稍后重试");
        } catch (HttpStatusCodeException e) {
            log.error("调用默认主语言模型失败, modelId={}, status={}, body={}",
                    llmConfig.getId(), e.getStatusCode().value(), e.getResponseBodyAsString());
            throw new RenException("大模型调用失败，请检查默认主语言模型配置");
        } catch (Exception e) {
            log.error("调用默认主语言模型时发生异常, modelId={}", llmConfig.getId(), e);
            throw new RenException("大模型调用失败，请稍后重试");
        }
    }

    private record ModelCall(String content, String modelId, String modelName, String apiModel) {
    }

    private static void fillModelIdentity(LlmChatModelVO vo, ModelConfigEntity config) {
        vo.setModelId(config.getId());
        vo.setModelName(config.getModelName());
        vo.setModelCode(config.getModelCode());
        JSONObject configJson = config.getConfigJson();
        if (configJson != null) {
            vo.setApiModel(configJson.getStr("model_name"));
        }
    }

    private static String extractAssistantContent(String body) {
        if (StringUtils.isBlank(body)) {
            return null;
        }
        JSONObject responseJson = JSONUtil.parseObj(body);
        JSONArray choices = responseJson.getJSONArray("choices");
        if (choices == null || choices.isEmpty()) {
            return null;
        }
        JSONObject messageObj = choices.getJSONObject(0).getJSONObject("message");
        if (messageObj == null) {
            return null;
        }
        String content = messageObj.getStr("content");
        if (content == null) {
            return null;
        }
        return content.replaceAll("(?s)<think>.*?</think>", "").trim();
    }
}
