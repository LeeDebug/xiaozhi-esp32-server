package xiaozhi.modules.llm.vo;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "大模型对话回复")
public class LlmChatReplyVO {

    @Schema(description = "助手回复")
    private String content;

    @Schema(description = "实际调用的模型配置ID")
    private String modelId;

    @Schema(description = "智控台中的模型名称")
    private String modelName;

    @Schema(description = "供应商侧的模型名")
    private String apiModel;

    @Schema(description = "回答前自动读取的数据来源，普通闲聊为空")
    private List<LlmChatSourceVO> sources;

    @Schema(description = "本条回复所属对话")
    private String conversationId;

    @Schema(description = "对话标题。仅首轮问答后会新生成，之后沿用已保存的标题")
    private String title;
}
