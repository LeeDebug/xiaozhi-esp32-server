package xiaozhi.modules.llm.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "大模型对话消息")
public class LlmChatMessageDTO {

    @NotBlank(message = "消息角色不能为空")
    @Size(max = 20, message = "消息角色过长")
    @Schema(description = "角色：user 或 assistant")
    private String role;

    @NotBlank(message = "消息内容不能为空")
    @Size(max = 4000, message = "单条消息不能超过4000字")
    @Schema(description = "消息内容")
    private String content;
}
