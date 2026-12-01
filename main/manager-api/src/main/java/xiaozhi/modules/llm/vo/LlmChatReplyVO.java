package xiaozhi.modules.llm.vo;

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
}
