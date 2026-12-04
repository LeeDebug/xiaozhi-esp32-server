package xiaozhi.modules.llm.dao;

import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import xiaozhi.modules.llm.entity.LlmConversationMessageEntity;

@Mapper
public interface LlmConversationMessageDao extends BaseMapper<LlmConversationMessageEntity> {
}
