-- 环控采集器（微雪 Environment X6）字段。
-- 1) 目录追加 21 个 mb-mcp_environment* key，供 /data-report-config/current 勾选下发，
--    以及 /data-analysis/upload 落库时回填中文名和取值范围。
-- 2) 数值列加宽到 4 位小数，避免 TVOC/甲醛/CO 的 0.001 ppm 被收成 2 位。
-- 3) 序列号、固件版本是字符串，单独存 value_text，避免 12 位序列号撑爆 decimal 或整包回滚。
-- 4) 当前生效配置的 report_content 追加这些 key，设备下次拉 /current 即可开始采集。

INSERT INTO data_report_metric
  (seq, metric_key, metric_name, group_name, rw, default_value, hex_address, value_range)
VALUES
  (168, 'mb-mcp_environmentIaq', '环控·空气质量指数 IAQ', '环控采集器', 'R', '', '', '实时浓度，空气质量指数 IAQ；量程上限见 IAQ 通道量程字段'),
  (169, 'mb-mcp_environmentTvoc', '环控·总挥发性有机物 TVOC', '环控采集器', 'R', '', '', '实时浓度，总挥发性有机物 TVOC，单位 ppm，保留 3 位小数'),
  (170, 'mb-mcp_environmentHcho', '环控·甲醛 HCHO', '环控采集器', 'R', '', '', '实时浓度，甲醛 HCHO，单位 ppm，保留 3 位小数'),
  (171, 'mb-mcp_environmentCo', '环控·一氧化碳 CO', '环控采集器', 'R', '', '', '实时浓度，一氧化碳 CO，单位 ppm，保留 3 位小数'),
  (172, 'mb-mcp_environmentTemperature', '环控·温度', '环控采集器', 'R', '', '', '实时温度，单位 ℃'),
  (173, 'mb-mcp_environmentHumidity', '环控·湿度', '环控采集器', 'R', '', '', '实时湿度，单位 %RH'),
  (174, 'mb-mcp_environmentIaqType', '环控·IAQ 传感器类型', '环控采集器', 'R', '', '', 'IAQ 通道传感器类型编码，示例 51（0x33）'),
  (175, 'mb-mcp_environmentIaqRange', '环控·IAQ 量程上限', '环控采集器', 'R', '', '', 'IAQ 通道检测量程上限'),
  (176, 'mb-mcp_environmentIaqUnit', '环控·IAQ 单位编码', '环控采集器', 'R', '', '', 'IAQ 通道单位编码，0x00=IAQ，0x02=ppm'),
  (177, 'mb-mcp_environmentTvocType', '环控·TVOC 传感器类型', '环控采集器', 'R', '', '', 'TVOC 通道传感器类型编码，示例 24（0x18）'),
  (178, 'mb-mcp_environmentTvocRange', '环控·TVOC 量程上限', '环控采集器', 'R', '', '', 'TVOC 通道检测量程上限，单位 ppm'),
  (179, 'mb-mcp_environmentTvocUnit', '环控·TVOC 单位编码', '环控采集器', 'R', '', '', 'TVOC 通道单位编码，0x02=ppm'),
  (180, 'mb-mcp_environmentHchoType', '环控·HCHO 传感器类型', '环控采集器', 'R', '', '', 'HCHO 通道传感器类型编码，示例 23（0x17）'),
  (181, 'mb-mcp_environmentHchoRange', '环控·HCHO 量程上限', '环控采集器', 'R', '', '', 'HCHO 通道检测量程上限，单位 ppm'),
  (182, 'mb-mcp_environmentHchoUnit', '环控·HCHO 单位编码', '环控采集器', 'R', '', '', 'HCHO 通道单位编码，0x02=ppm'),
  (183, 'mb-mcp_environmentCoType', '环控·CO 传感器类型', '环控采集器', 'R', '', '', 'CO 通道传感器类型编码，示例 25（0x19）'),
  (184, 'mb-mcp_environmentCoRange', '环控·CO 量程上限', '环控采集器', 'R', '', '', 'CO 通道检测量程上限，单位 ppm'),
  (185, 'mb-mcp_environmentCoUnit', '环控·CO 单位编码', '环控采集器', 'R', '', '', 'CO 通道单位编码，0x02=ppm'),
  (186, 'mb-mcp_environmentLed', '环控·运行灯', '环控采集器', 'R', '', '', '运行灯状态，0=关闭，非 0=闪烁'),
  (187, 'mb-mcp_environmentSerial', '环控·序列号', '环控采集器', 'R', '', '', '传感器 6 字节序列号，按字符串上送'),
  (188, 'mb-mcp_environmentVersion', '环控·固件版本', '环控采集器', 'R', '', '', '传感器固件版本号，按字符串上送')
ON DUPLICATE KEY UPDATE
  seq = VALUES(seq), metric_name = VALUES(metric_name), group_name = VALUES(group_name),
  rw = VALUES(rw), default_value = VALUES(default_value), hex_address = VALUES(hex_address),
  value_range = VALUES(value_range);

-- 改列会重写整张上报表。连接读超时后，服务端 DDL 可能已经提交，但变更集还没记入 DATABASECHANGELOG。
-- 按当前列精度和 value_text 是否存在决定是否执行，避免再次启动报重复列。
SET @scale = (
  SELECT NUMERIC_SCALE FROM INFORMATION_SCHEMA.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'data_report_record' AND COLUMN_NAME = 'value'
);
SET @sql = IF(@scale IS NULL OR @scale < 4,
  'ALTER TABLE data_report_record MODIFY COLUMN value decimal(18,4) DEFAULT NULL COMMENT ''数值；气体浓度保留到 0.0001''',
  'SELECT ''value scale already >= 4'' AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (
  SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'data_report_record' AND COLUMN_NAME = 'value_text'
);
SET @sql = IF(@col_exists = 0,
  'ALTER TABLE data_report_record ADD COLUMN value_text varchar(64) DEFAULT NULL COMMENT ''非数值原文，如环控序列号、固件版本'' AFTER value',
  'SELECT ''value_text already exists'' AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

UPDATE data_report_config
SET report_content = JSON_MERGE_PRESERVE(
      CAST(report_content AS JSON),
      CAST('[
        "mb-mcp_environmentIaq",
        "mb-mcp_environmentTvoc",
        "mb-mcp_environmentHcho",
        "mb-mcp_environmentCo",
        "mb-mcp_environmentTemperature",
        "mb-mcp_environmentHumidity",
        "mb-mcp_environmentIaqType",
        "mb-mcp_environmentIaqRange",
        "mb-mcp_environmentIaqUnit",
        "mb-mcp_environmentTvocType",
        "mb-mcp_environmentTvocRange",
        "mb-mcp_environmentTvocUnit",
        "mb-mcp_environmentHchoType",
        "mb-mcp_environmentHchoRange",
        "mb-mcp_environmentHchoUnit",
        "mb-mcp_environmentCoType",
        "mb-mcp_environmentCoRange",
        "mb-mcp_environmentCoUnit",
        "mb-mcp_environmentLed",
        "mb-mcp_environmentSerial",
        "mb-mcp_environmentVersion"
      ]' AS JSON)
    )
WHERE is_default = 1
  AND JSON_VALID(report_content)
  AND JSON_SEARCH(report_content, 'one', 'mb-mcp_environmentIaq') IS NULL;

-- 分类模型要能把甲醛、TVOC、空气质量问到环控域。
-- 部署后若 Redis 仍缓存旧提示词，需在参数管理中重新保存，或删除该 field。
UPDATE `sys_params`
SET `param_value` = '你是数据域分类器。只输出一行 JSON，不要解释，不要使用 Markdown。\ndomains 只能从 chat、account、egg、ratio、waterline、feedline、climate、none 里选，最多两个。\n与设备数据和历史对话无关的闲聊、写作、解释概念，用 ["none"]。\n要分析对话内容、聊天记录、用户说过什么，用 chat。\n几台设备、设备数量、设备清单、几个智能体、智能体数量、提示词，用 account。\n产蛋、产单、鸡蛋、蛋数，用 egg。\n水料比、蛋料比，用 ratio。\n水线、缺水、冲洗、水表、加药、饮水、水温，用 waterline。\n料线、料塔、行车、喂料、耗料，用 feedline。\n环控、舍内温度、湿度、通风、二氧化碳、氨气、甲醛、空气质量、TVOC、一氧化碳，用 climate。水温不要算作环控。\ndevice 是用户点名的设备别名或 MAC，没有则为空字符串。\nhours 是用户明确说的时间跨度（小时）。上周或近7天用 168，昨天或今天用 24，本月用 720，没说则为 0。\n格式示例：{"domains":["egg"],"device":"","hours":168}'
WHERE `param_code` = 'server.llm_chat_classify_prompt';
