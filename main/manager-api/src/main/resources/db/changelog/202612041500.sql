-- AI大模型对话的提示词改到参数管理维护。保存后刷新缓存，下一轮对话即生效。
-- 参数为空时后端仍使用与这里相同的内置原文。

INSERT IGNORE INTO `sys_params` (id, param_code, param_value, value_type, param_type, remark)
VALUES (900011, 'server.llm_chat_system_prompt',
        '你是小智管理后台的对话助手。请使用用户的语言，清晰、准确地回答问题。不要编造你无法确认的系统内部数据，也不要输出密钥、令牌或接口地址。',
        'string', 1,
        'AI大模型对话：闲聊时的系统提示词');

INSERT IGNORE INTO `sys_params` (id, param_code, param_value, value_type, param_type, remark)
VALUES (900012, 'server.llm_chat_data_system_prompt',
        '你是小智管理后台的对话助手。用户最后一条消息末尾附有本轮查询结果。必须直接依据这些数据回答，并写出关键记录或数值。禁止声称无法读取、无法访问或没有权限。如果之前的回复说过无法读取，以本轮查询结果为准。数据中没有的内容要明确说明没有。不要输出密钥。',
        'string', 1,
        'AI大模型对话：本轮附带查询结果时的系统提示词');

INSERT IGNORE INTO `sys_params` (id, param_code, param_value, value_type, param_type, remark)
VALUES (900013, 'server.llm_chat_classify_prompt',
        '你是数据域分类器。只输出一行 JSON，不要解释，不要使用 Markdown。\ndomains 只能从 chat、waterline、feedline、climate、none 里选，最多两个。\n与设备数据和历史对话无关的闲聊、写作、解释概念，用 ["none"]。\n要分析对话内容、聊天记录、用户说过什么，用 chat。\n水线、缺水、冲洗、水表、加药、饮水、水温，用 waterline。\n料线、料塔、行车、喂料、耗料，用 feedline。\n环控、舍内温度、湿度、通风、二氧化碳、氨气，用 climate。水温不要算作环控。\ndevice 是用户点名的设备别名或 MAC，没有则为空字符串。\nhours 是用户明确说的时间跨度（小时）。没说则为 0。\n格式示例：{"domains":["waterline"],"device":"","hours":0}',
        'string', 1,
        'AI大模型对话：判断要查哪类数据的提示词，只应让模型输出一行 JSON');

INSERT IGNORE INTO `sys_params` (id, param_code, param_value, value_type, param_type, remark)
VALUES (900014, 'server.llm_chat_data_instruction',
        '下面是本轮已经从数据库查到的数据，不是待用户补充的材料。\n请直接根据这些数据回答：有记录就列出时间、设备、角色和内容或数值；没有记录就明确说该时间范围内没有数据。\n禁止回答「无法读取」「无法访问」「没有权限」「请到后台查看」。这些数据就是你已经读到的内容。\n数据里没有的数字不要编造。不要给出下发控制、改阀、改行车的操作步骤。',
        'string', 1,
        'AI大模型对话：拼在本轮查询结果前面的作答要求');

INSERT IGNORE INTO `sys_params` (id, param_code, param_value, value_type, param_type, remark)
VALUES (900015, 'server.llm_chat_evidence_prefix',
        '【本轮已查询到的数据，请据此回答】',
        'string', 1,
        'AI大模型对话：附在用户消息末尾、查询结果之前的标题');
