package xiaozhi.modules.llm.service;

import java.util.List;

import xiaozhi.modules.llm.dto.LlmChatMessageDTO;
import xiaozhi.modules.llm.vo.LlmChatModelVO;
import xiaozhi.modules.llm.vo.LlmChatReplyVO;

/**
 * LLM服务接口
 * 支持多种大模型调用
 */
public interface LLMService {

    /**
     * 生成会话记录总结
     * 
     * @param conversation   对话内容
     * @param promptTemplate 提示词模板
     * @return 总结结果
     */
    String generateSummary(String conversation, String promptTemplate);

    /**
     * 生成会话记录总结（使用默认提示词）
     * 
     * @param conversation 对话内容
     * @return 总结结果
     */
    String generateSummary(String conversation);

    /**
     * 生成会话记录总结（指定模型ID）
     * 
     * @param conversation 对话内容
     * @param modelId      模型ID
     * @return 总结结果
     */
    String generateSummaryWithModel(String conversation, String modelId);

    /**
     * 生成会话记录总结（指定模型ID和提示词模板）
     * 
     * @param conversation   对话内容
     * @param promptTemplate 提示词模板
     * @param modelId        模型ID
     * @return 总结结果
     */
    String generateSummary(String conversation, String promptTemplate, String modelId);

    /**
     * 生成会话记录总结（包含历史记忆合并）
     * 
     * @param conversation   对话内容
     * @param historyMemory  历史记忆
     * @param promptTemplate 提示词模板
     * @param modelId        模型ID
     * @return 总结结果
     */
    String generateSummaryWithHistory(String conversation, String historyMemory, String promptTemplate, String modelId);

    /**
     * 检查服务是否可用
     * 
     * @return 是否可用
     */
    boolean isAvailable();

    /**
     * 检查指定模型的服务是否可用
     * 
     * @param modelId 模型ID
     * @return 是否可用
     */
    boolean isAvailable(String modelId);

    /**
     * 生成会话标题
     * 
     * @param conversation 对话内容
     * @param modelId      模型ID
     * @return 标题（约15字）
     */
    String generateTitle(String conversation, String modelId);

    /**
     * 当前默认的主语言模型（isDefault=1 的启用 LLM，否则取第一个启用项）。
     * 不返回密钥和接口地址。
     */
    LlmChatModelVO currentDefaultModel();

    /**
     * 使用当前默认主语言模型进行多轮对话。
     */
    LlmChatReplyVO chat(List<LlmChatMessageDTO> messages);

    /**
     * 多轮对话，并在系统提示后附加一段只读数据摘要。
     */
    LlmChatReplyVO chat(List<LlmChatMessageDTO> messages, String dataContext);

    /**
     * 单轮补全，供数据域分类等短调用使用。
     */
    String complete(String systemPrompt, String userContent);
}