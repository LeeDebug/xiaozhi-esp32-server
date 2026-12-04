package xiaozhi.modules.llm.service.impl;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.TimeZone;
import java.util.UUID;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;

import cn.hutool.json.JSONUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import xiaozhi.common.exception.RenException;
import xiaozhi.modules.llm.dao.LlmConversationDao;
import xiaozhi.modules.llm.dao.LlmConversationMessageDao;
import xiaozhi.modules.llm.dto.LlmChatRequestDTO;
import xiaozhi.modules.llm.entity.LlmConversationEntity;
import xiaozhi.modules.llm.entity.LlmConversationMessageEntity;
import xiaozhi.modules.llm.service.LLMService;
import xiaozhi.modules.llm.service.LlmChatMessageSanitizer;
import xiaozhi.modules.llm.service.LlmConversationTitles;
import xiaozhi.modules.llm.vo.LlmChatReplyVO;
import xiaozhi.modules.llm.vo.LlmChatSourceVO;
import xiaozhi.modules.llm.vo.LlmConversationMessageVO;
import xiaozhi.modules.llm.vo.LlmConversationVO;
import xiaozhi.modules.security.user.SecurityUser;

/**
 * 按当前登录用户保存多条大模型对话。
 * 一条对话里还没有消息时，本轮问答成功后才总结标题并写入 title。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LlmConversationService {

    private final LlmConversationDao conversationDao;
    private final LlmConversationMessageDao messageDao;
    private final LlmChatOrchestrator orchestrator;
    private final LLMService llmService;

    public List<LlmConversationVO> listMine() {
        List<LlmConversationEntity> rows = conversationDao.selectList(new QueryWrapper<LlmConversationEntity>()
                .eq("user_id", currentUserId())
                .orderByDesc("updated_at")
                .orderByDesc("created_at"));
        List<LlmConversationVO> list = new ArrayList<>();
        for (LlmConversationEntity row : rows) {
            list.add(toSummary(row));
        }
        return list;
    }

    public LlmConversationVO create() {
        return toSummary(insertEmpty(currentUserId()));
    }

    public LlmConversationVO detail(String id) {
        LlmConversationEntity conversation = owned(id);
        LlmConversationVO vo = toSummary(conversation);
        vo.setMessages(loadMessages(conversation.getId()));
        return vo;
    }

    public void delete(String id) {
        LlmConversationEntity conversation = owned(id);
        messageDao.delete(new QueryWrapper<LlmConversationMessageEntity>()
                .eq("conversation_id", conversation.getId()));
        conversationDao.deleteById(conversation.getId());
    }

    public LlmConversationVO clear(String id) {
        LlmConversationEntity conversation = owned(id);
        messageDao.delete(new QueryWrapper<LlmConversationMessageEntity>()
                .eq("conversation_id", conversation.getId()));
        conversation.setTitle(null);
        conversation.setMessageCount(0);
        conversation.setUpdatedAt(new Date());
        conversationDao.update(null, new UpdateWrapper<LlmConversationEntity>()
                .eq("id", conversation.getId())
                .setSql("title = null")
                .set("message_count", 0)
                .set("updated_at", conversation.getUpdatedAt()));
        conversation.setTitle(null);
        return toSummary(conversation);
    }

    public LlmChatReplyVO complete(LlmChatRequestDTO dto) {
        Long userId = currentUserId();
        LlmConversationEntity conversation = StringUtils.isBlank(dto.getConversationId())
                ? insertEmpty(userId)
                : owned(dto.getConversationId());
        int existing = countMessages(conversation.getId());
        List<java.util.Map<String, String>> cleaned = LlmChatMessageSanitizer.sanitize(dto.getMessages());
        String question = cleaned.get(cleaned.size() - 1).get("content");

        LlmChatReplyVO reply = orchestrator.reply(dto.getMessages());
        String title = existing == 0 ? summarizeTitle(question, reply.getContent()) : null;
        saveTurn(conversation, question, reply, existing, title);

        reply.setConversationId(conversation.getId());
        reply.setTitle(StringUtils.defaultIfBlank(title, conversation.getTitle()));
        return reply;
    }

    private String summarizeTitle(String question, String answer) {
        try {
            String generated = llmService.generateTitle(LlmConversationTitles.forPrompt(question, answer), null);
            if (StringUtils.isNotBlank(generated)) {
                String title = StringUtils.left(generated.trim(), 64);
                log.info("已生成对话标题: {}", title);
                return title;
            }
        } catch (Exception e) {
            log.warn("生成对话标题失败，改用问题摘要: {}", e.getMessage());
        }
        String fallback = LlmConversationTitles.fallback(question);
        log.info("模型未返回标题，使用问题摘要: {}", fallback);
        return fallback;
    }

    private void saveTurn(LlmConversationEntity conversation, String question, LlmChatReplyVO reply,
            int existing, String title) {
        Date now = new Date();
        messageDao.insert(message(conversation.getId(), "user", question, null, existing, now));
        messageDao.insert(message(conversation.getId(), "assistant", reply.getContent(),
                sourcesJson(reply.getSources()), existing + 1, now));
        conversation.setMessageCount(existing + 2);
        conversation.setUpdatedAt(now);
        if (StringUtils.isNotBlank(title)) {
            conversation.setTitle(title);
        }
        conversationDao.updateById(conversation);
    }

    private LlmConversationEntity insertEmpty(Long userId) {
        Date now = new Date();
        LlmConversationEntity entity = new LlmConversationEntity();
        entity.setId(newId());
        entity.setUserId(userId);
        entity.setMessageCount(0);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        conversationDao.insert(entity);
        return entity;
    }

    private LlmConversationEntity owned(String id) {
        if (StringUtils.isBlank(id)) {
            throw new RenException("对话不存在");
        }
        LlmConversationEntity entity = conversationDao.selectById(id.trim());
        if (entity == null || !currentUserId().equals(entity.getUserId())) {
            throw new RenException("对话不存在");
        }
        return entity;
    }

    private int countMessages(String conversationId) {
        Long count = messageDao.selectCount(new QueryWrapper<LlmConversationMessageEntity>()
                .eq("conversation_id", conversationId));
        return count == null ? 0 : count.intValue();
    }

    private List<LlmConversationMessageVO> loadMessages(String conversationId) {
        List<LlmConversationMessageEntity> rows = messageDao.selectList(new QueryWrapper<LlmConversationMessageEntity>()
                .eq("conversation_id", conversationId)
                .orderByAsc("sort_order")
                .orderByAsc("created_at"));
        List<LlmConversationMessageVO> messages = new ArrayList<>();
        for (LlmConversationMessageEntity row : rows) {
            LlmConversationMessageVO vo = new LlmConversationMessageVO();
            vo.setId(row.getId());
            vo.setRole(row.getRole());
            vo.setContent(row.getContent());
            vo.setSources(parseSources(row.getSources()));
            messages.add(vo);
        }
        return messages;
    }

    private LlmConversationMessageEntity message(String conversationId, String role, String content,
            String sources, int sortOrder, Date now) {
        LlmConversationMessageEntity entity = new LlmConversationMessageEntity();
        entity.setId(newId());
        entity.setConversationId(conversationId);
        entity.setRole(role);
        entity.setContent(content);
        entity.setSources(sources);
        entity.setSortOrder(sortOrder);
        entity.setCreatedAt(now);
        return entity;
    }

    private static String sourcesJson(List<LlmChatSourceVO> sources) {
        if (sources == null || sources.isEmpty()) {
            return null;
        }
        return JSONUtil.toJsonStr(sources);
    }

    private List<LlmChatSourceVO> parseSources(String json) {
        if (StringUtils.isBlank(json)) {
            return List.of();
        }
        try {
            List<LlmChatSourceVO> sources = JSONUtil.toList(json, LlmChatSourceVO.class);
            return sources == null ? List.of() : sources;
        } catch (Exception e) {
            log.warn("解析对话来源失败: {}", e.getMessage());
            return List.of();
        }
    }

    private LlmConversationVO toSummary(LlmConversationEntity entity) {
        LlmConversationVO vo = new LlmConversationVO();
        vo.setId(entity.getId());
        vo.setTitle(entity.getTitle());
        vo.setMessageCount(entity.getMessageCount() == null ? 0 : entity.getMessageCount());
        vo.setUpdatedAtText(formatChina(entity.getUpdatedAt()));
        return vo;
    }

    private static Long currentUserId() {
        Long userId = SecurityUser.getUserId();
        if (userId == null) {
            throw new RenException("请先登录");
        }
        return userId;
    }

    private static String newId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private static String formatChina(Date date) {
        if (date == null) {
            return "";
        }
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd HH:mm");
        format.setTimeZone(TimeZone.getTimeZone("GMT+8"));
        return format.format(date);
    }
}
