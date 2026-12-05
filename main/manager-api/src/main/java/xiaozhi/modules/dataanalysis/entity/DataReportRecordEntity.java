package xiaozhi.modules.dataanalysis.entity;

import java.math.BigDecimal;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@TableName("data_report_record")
@Schema(description = "设备上报数据记录")
public class DataReportRecordEntity {

    @TableId(type = IdType.ASSIGN_UUID)
    @Schema(description = "记录ID")
    private String id;

    @Schema(description = "设备唯一ID(固件上报的Client-Id)")
    private String deviceId;

    @Schema(description = "设备MAC地址(ai_device.mac_address)")
    private String macAddress;

    @Schema(description = "指标英文key")
    private String metricKey;

    @Schema(description = "指标展示名称")
    private String metricName;

    @Schema(description = "取值范围说明（来自字段目录）")
    private String valueRange;

    @Schema(description = "数值")
    private BigDecimal value;

    @Schema(description = "非数值原文，如环控序列号、固件版本")
    private String valueText;

    @Schema(description = "状态 1正常 0异常")
    private Integer status;

    @Schema(description = "设备采集时间")
    private Date reportTime;

    @Schema(description = "入库时间")
    private Date createTime;
}
