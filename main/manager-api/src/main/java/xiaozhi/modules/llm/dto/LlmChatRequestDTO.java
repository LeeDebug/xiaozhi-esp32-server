package xiaozhi.modules.llm.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "大模型对话请求")
public class LlmChatRequestDTO {

    @Valid
    @NotEmpty(message = "请输入对话内容")
    @Size(max = 40, message = "对话轮次过多，请清空后重试")
    @Schema(description = "多轮消息，最后一条必须是用户消息")
    private List<LlmChatMessageDTO> messages;

    @Size(max = 32, message = "对话不存在")
    @Schema(description = "要继续的对话。为空时新建一条")
    private String conversationId;
}
