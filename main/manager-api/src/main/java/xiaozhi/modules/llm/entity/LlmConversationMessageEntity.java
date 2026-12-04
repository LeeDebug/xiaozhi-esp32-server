package xiaozhi.modules.llm.entity;

import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Data;

@Data
@TableName("ai_llm_conversation_message")
public class LlmConversationMessageEntity {

    @TableId(type = IdType.INPUT)
    private String id;

    @TableField("conversation_id")
    private String conversationId;

    private String role;

    private String content;

    /** 助手消息附带的数据来源 JSON，用户消息为空 */
    private String sources;

    @TableField("sort_order")
    private Integer sortOrder;

    @TableField("created_at")
    private Date createdAt;
}
