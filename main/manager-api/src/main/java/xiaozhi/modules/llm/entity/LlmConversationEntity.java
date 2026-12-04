package xiaozhi.modules.llm.entity;

import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Data;

/**
 * 管理后台「AI大模型对话」的一条对话。标题在首轮问答后写入。
 */
@Data
@TableName("ai_llm_conversation")
public class LlmConversationEntity {

    @TableId(type = IdType.INPUT)
    private String id;

    @TableField("user_id")
    private Long userId;

    private String title;

    @TableField("message_count")
    private Integer messageCount;

    @TableField("created_at")
    private Date createdAt;

    @TableField("updated_at")
    private Date updatedAt;
}
