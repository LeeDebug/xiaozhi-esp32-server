package xiaozhi.modules.llm.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "当前默认主语言模型")
public class LlmChatModelVO {

    @Schema(description = "模型配置ID")
    private String modelId;

    @Schema(description = "智控台中的模型名称")
    private String modelName;

    @Schema(description = "模型编码")
    private String modelCode;

    @Schema(description = "供应商侧的模型名")
    private String apiModel;

    @Schema(description = "是否可调用")
    private boolean available;
}
