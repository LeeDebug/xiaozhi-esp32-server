package xiaozhi.modules.llm.vo;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "问数趋势曲线，点来自查询结果")
public class LlmChatChartVO {

    @Schema(description = "图标题，一般是指标名")
    private String title;

    @Schema(description = "纵轴单位，没有则为空")
    private String unit;

    @Schema(description = "时间桶，按天或按小时")
    private List<String> categories;

    @Schema(description = "每台设备一条线")
    private List<LlmChatSeriesVO> series;
}
