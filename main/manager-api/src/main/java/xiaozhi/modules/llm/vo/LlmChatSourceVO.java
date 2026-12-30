package xiaozhi.modules.llm.vo;

import java.util.List;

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

    @Schema(description = "本轮实际交给模型的数据明细，供页面核对")
    private String evidence;

    @Schema(description = "趋势曲线。问当前值时为空，点与明细来自同一次查询")
    private List<LlmChatChartVO> charts;
}
