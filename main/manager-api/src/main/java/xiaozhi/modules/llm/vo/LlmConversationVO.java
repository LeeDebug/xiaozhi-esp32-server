package xiaozhi.modules.llm.vo;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "一条大模型对话")
public class LlmConversationVO {

    private String id;

    @Schema(description = "标题。首轮问答完成前为空，页面显示为新对话")
    private String title;

    @Schema(description = "消息条数")
    private Integer messageCount;

    @Schema(description = "最近更新时间，中国时间 yyyy-MM-dd HH:mm")
    private String updatedAtText;

    @Schema(description = "消息列表。列表接口不返回")
    private List<LlmConversationMessageVO> messages;
}
