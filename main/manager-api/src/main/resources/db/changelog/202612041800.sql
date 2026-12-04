-- AI 大模型对话：每个用户可以有多条对话。
-- title 在该对话第一轮问题发送完成并得到回复后，由默认主语言模型总结写入。

CREATE TABLE IF NOT EXISTS `ai_llm_conversation` (
    `id` VARCHAR(32) NOT NULL COMMENT '主键',
    `user_id` BIGINT NOT NULL COMMENT '所属用户',
    `title` VARCHAR(64) DEFAULT NULL COMMENT '对话标题，首轮问答后由模型生成',
    `message_count` INT NOT NULL DEFAULT 0 COMMENT '消息条数',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '最近一条消息时间',
    PRIMARY KEY (`id`),
    KEY `idx_ai_llm_conversation_user` (`user_id`, `updated_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI大模型对话';

CREATE TABLE IF NOT EXISTS `ai_llm_conversation_message` (
    `id` VARCHAR(32) NOT NULL COMMENT '主键',
    `conversation_id` VARCHAR(32) NOT NULL COMMENT '对话ID',
    `role` VARCHAR(16) NOT NULL COMMENT 'user 或 assistant',
    `content` MEDIUMTEXT NOT NULL COMMENT '消息正文',
    `sources` MEDIUMTEXT DEFAULT NULL COMMENT '本轮读取来源 JSON',
    `sort_order` INT NOT NULL DEFAULT 0 COMMENT '对话内顺序',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_ai_llm_conversation_message` (`conversation_id`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI大模型对话消息';
