package xiaozhi.modules.llm.vo;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "大模型对话中的一条消息")
public class LlmConversationMessageVO {

    private String id;

    @Schema(description = "user 或 assistant")
    private String role;

    private String content;

    private List<LlmChatSourceVO> sources;
}
