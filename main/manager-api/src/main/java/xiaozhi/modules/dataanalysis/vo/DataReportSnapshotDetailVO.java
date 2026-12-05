package xiaozhi.modules.dataanalysis.vo;

import java.util.ArrayList;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "一次设备上报的分组明细")
public class DataReportSnapshotDetailVO {

    @Schema(description = "设备ID(固件上报的Client-Id)")
    private String deviceId;

    @Schema(description = "设备MAC地址")
    private String macAddress;

    @Schema(description = "设备名称，优先别名")
    private String deviceName;

    @Schema(description = "采集时间(中国时间)")
    private String time;

    @Schema(description = "采集时间的绝对毫秒")
    private Long reportTimeMs;

    @Schema(description = "本包字段数")
    private Integer fieldCount;

    @Schema(description = "本包非零字段数")
    private Integer nonZeroCount;

    @Schema(description = "按字段目录分组后的指标")
    private List<Group> groups = new ArrayList<>();

    @Data
    @Schema(description = "同一分组下的上报字段")
    public static class Group {

        @Schema(description = "分组名称，目录中没有分组时为空")
        private String name;

        @Schema(description = "分组内字段，按目录序号排列")
        private List<Field> fields = new ArrayList<>();
    }

    @Data
    @Schema(description = "上报字段")
    public static class Field {

        @Schema(description = "指标key")
        private String metricKey;

        @Schema(description = "指标名称")
        private String metric;

        @Schema(description = "分组名称")
        private String group;

        @Schema(description = "取值范围说明")
        private String valueRange;

        @Schema(description = "展示值")
        private String value;

        @Schema(description = "数值为 0 且没有文本值")
        private boolean zero;
    }
}
