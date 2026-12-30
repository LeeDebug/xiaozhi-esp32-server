package xiaozhi.modules.llm.vo;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "一条趋势线")
public class LlmChatSeriesVO {

    @Schema(description = "设备名称")
    private String name;

    @Schema(description = "与时间桶对齐的数值，缺失点为 null")
    private List<Double> data;
}
