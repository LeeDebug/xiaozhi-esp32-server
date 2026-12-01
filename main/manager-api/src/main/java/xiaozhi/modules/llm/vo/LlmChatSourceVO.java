package xiaozhi.modules.llm.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "本次回答读取过的数据来源")
public class LlmChatSourceVO {

    @Schema(description = "数据域：chat / waterline / feedline / climate")
    private String domain;

    @Schema(description = "展示名称")
    private String label;

    @Schema(description = "范围说明，例如近24小时 · 3台设备")
    private String detail;
}
