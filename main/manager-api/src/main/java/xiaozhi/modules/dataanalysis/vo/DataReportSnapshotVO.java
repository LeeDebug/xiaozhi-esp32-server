package xiaozhi.modules.dataanalysis.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "一次设备上报的汇总")
public class DataReportSnapshotVO {

    @Schema(description = "设备ID(固件上报的Client-Id)")
    private String deviceId;

    @Schema(description = "设备MAC地址")
    private String macAddress;

    @Schema(description = "设备名称，优先别名")
    private String deviceName;

    @Schema(description = "采集时间(中国时间)")
    private String time;

    @Schema(description = "采集时间的绝对毫秒，用于打开该次上报")
    private Long reportTimeMs;

    @Schema(description = "本包字段数")
    private Long fieldCount;

    @Schema(description = "本包非零字段数")
    private Long nonZeroCount;
}
