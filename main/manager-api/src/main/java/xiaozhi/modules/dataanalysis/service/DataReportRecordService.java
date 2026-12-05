package xiaozhi.modules.dataanalysis.service;

import java.util.List;
import java.util.Map;

import xiaozhi.common.page.PageData;
import xiaozhi.modules.dataanalysis.dto.DataPredictionDTO;
import xiaozhi.modules.dataanalysis.dto.DataReportUploadDTO;
import xiaozhi.modules.dataanalysis.vo.DataAnalysisStatisticsVO;
import xiaozhi.modules.dataanalysis.vo.DataPreviewDashboardVO;
import xiaozhi.modules.dataanalysis.vo.DataPredictionPointVO;
import xiaozhi.modules.dataanalysis.vo.DataReportRecordVO;
import xiaozhi.modules.dataanalysis.vo.DataReportSnapshotDetailVO;
import xiaozhi.modules.dataanalysis.vo.DataReportSnapshotVO;
import xiaozhi.modules.dataanalysis.vo.MetricMetaVO;

public interface DataReportRecordService {

    /**
     * 设备数据上报落库
     */
    void upload(DataReportUploadDTO dto);

    /**
     * 数据预览分页。支持设备、指标、关键字、分组、中国时间范围，以及隐藏数值为 0 的记录。
     */
    PageData<DataReportRecordVO> preview(Map<String, Object> params);

    /**
     * 按一次上报分页。一行对应同一设备、同一采集时间的一整包字段。
     */
    PageData<DataReportSnapshotVO> previewSnapshots(Map<String, Object> params);

    /**
     * 打开一次上报，按字段目录分组返回该包的全部字段。
     */
    DataReportSnapshotDetailVO previewSnapshot(Map<String, Object> params);

    /**
     * 数据分析统计
     */
    DataAnalysisStatisticsVO statistics();

    /**
     * 数据预览看板聚合统计
     */
    DataPreviewDashboardVO dashboard();

    /**
     * 指标列表
     */
    List<MetricMetaVO> metrics();

    /**
     * 上报设备列表（供数据预览设备下拉筛选）
     */
    List<Map<String, Object>> devices();

    /**
     * 数据预测（默认统计，可切换大模型）
     */
    List<DataPredictionPointVO> predict(DataPredictionDTO dto);

    /**
     * 一键生成演示数据
     *
     * @return 生成条数；若已存在数据返回 -1
     */
    int seedDemoData();
}
