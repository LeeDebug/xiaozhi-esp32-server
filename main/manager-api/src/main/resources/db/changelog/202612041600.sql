-- 扩展 AI 大模型对话分类域：account / egg / ratio。
-- 部署后务必刷新 sys_params 缓存：在参数管理中重新保存
-- server.llm_chat_classify_prompt，或删除 Redis 中该 field，
-- 否则分类模型仍会使用旧域列表。关键词并集兜底不依赖本次缓存刷新。

UPDATE `sys_params`
SET `param_value` = '你是数据域分类器。只输出一行 JSON，不要解释，不要使用 Markdown。\ndomains 只能从 chat、account、egg、ratio、waterline、feedline、climate、none 里选，最多两个。\n与设备数据和历史对话无关的闲聊、写作、解释概念，用 ["none"]。\n要分析对话内容、聊天记录、用户说过什么，用 chat。\n几台设备、设备数量、设备清单、几个智能体、智能体数量、提示词，用 account。\n产蛋、产单、鸡蛋、蛋数，用 egg。\n水料比、蛋料比，用 ratio。\n水线、缺水、冲洗、水表、加药、饮水、水温，用 waterline。\n料线、料塔、行车、喂料、耗料，用 feedline。\n环控、舍内温度、湿度、通风、二氧化碳、氨气，用 climate。水温不要算作环控。\ndevice 是用户点名的设备别名或 MAC，没有则为空字符串。\nhours 是用户明确说的时间跨度（小时）。上周或近7天用 168，昨天或今天用 24，本月用 720，没说则为 0。\n格式示例：{"domains":["egg"],"device":"","hours":168}',
    `remark` = 'AI大模型对话：判断要查哪类数据的提示词（含 account/egg/ratio），只应让模型输出一行 JSON'
WHERE `param_code` = 'server.llm_chat_classify_prompt';
