-- 分类提示词增加 aggregation，便于问趋势时按时间桶取数。
-- 部署后若 Redis 仍缓存旧提示词，需在参数管理中重新保存，或删除该 field。
UPDATE `sys_params`
SET `param_value` = '你是数据域分类器。只输出一行 JSON，不要解释，不要使用 Markdown。\ndomains 只能从 chat、account、egg、ratio、waterline、feedline、climate、none 里选，最多两个。\n与设备数据和历史对话无关的闲聊、写作、解释概念，用 ["none"]。\n要分析对话内容、聊天记录、用户说过什么，用 chat。\n几台设备、设备数量、设备清单、几个智能体、智能体数量、提示词，用 account。\n产蛋、产单、鸡蛋、蛋数，用 egg。\n水料比、蛋料比，用 ratio。\n水线、缺水、冲洗、水表、加药、饮水、水温，用 waterline。\n料线、料塔、行车、喂料、耗料，用 feedline。\n环控、舍内温度、湿度、通风、二氧化碳、氨气、甲醛、空气质量、TVOC、一氧化碳，用 climate。水温不要算作环控。\ndevice 是用户点名的设备别名或 MAC，没有则为空字符串。\nhours 是用户明确说的时间跨度（小时）。上周或近7天用 168，昨天或今天用 24，本月用 720，没说则为 0。\naggregation 为 latest 或 trend。问当前数值、有没有、多少，用 latest。问趋势、变化、对比、排名、哪天更高或更低，用 trend。\n格式示例：{"domains":["egg"],"device":"","hours":168,"aggregation":"latest"}'
WHERE `param_code` = 'server.llm_chat_classify_prompt';
