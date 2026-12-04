package xiaozhi.modules.llm.controller;

import java.util.List;

import org.apache.shiro.authz.annotation.RequiresPermissions;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import xiaozhi.common.utils.Result;
import xiaozhi.modules.llm.dto.LlmChatRequestDTO;
import xiaozhi.modules.llm.service.LLMService;
import xiaozhi.modules.llm.service.impl.LlmConversationService;
import xiaozhi.modules.llm.vo.LlmChatModelVO;
import xiaozhi.modules.llm.vo.LlmChatReplyVO;
import xiaozhi.modules.llm.vo.LlmConversationVO;

@RestController
@RequestMapping("/llm-chat")
@Tag(name = "AI大模型对话")
@AllArgsConstructor
public class LlmChatController {

    private final LLMService llmService;
    private final LlmConversationService llmConversationService;

    @GetMapping("/model")
    @Operation(summary = "当前默认主语言模型")
    @RequiresPermissions("sys:role:normal")
    public Result<LlmChatModelVO> model() {
        return new Result<LlmChatModelVO>().ok(llmService.currentDefaultModel());
    }

    @GetMapping("/conversations")
    @Operation(summary = "当前用户的大模型对话列表")
    @RequiresPermissions("sys:role:normal")
    public Result<List<LlmConversationVO>> conversations() {
        return new Result<List<LlmConversationVO>>().ok(llmConversationService.listMine());
    }

    @PostMapping("/conversations")
    @Operation(summary = "新建一条大模型对话")
    @RequiresPermissions("sys:role:normal")
    public Result<LlmConversationVO> createConversation() {
        return new Result<LlmConversationVO>().ok(llmConversationService.create());
    }

    @GetMapping("/conversations/{id}")
    @Operation(summary = "读取一条大模型对话")
    @RequiresPermissions("sys:role:normal")
    public Result<LlmConversationVO> conversation(@PathVariable("id") String id) {
        return new Result<LlmConversationVO>().ok(llmConversationService.detail(id));
    }

    @DeleteMapping("/conversations/{id}")
    @Operation(summary = "删除一条大模型对话")
    @RequiresPermissions("sys:role:normal")
    public Result<Void> deleteConversation(@PathVariable("id") String id) {
        llmConversationService.delete(id);
        return new Result<>();
    }

    @PostMapping("/conversations/{id}/clear")
    @Operation(summary = "清空一条大模型对话")
    @RequiresPermissions("sys:role:normal")
    public Result<LlmConversationVO> clearConversation(@PathVariable("id") String id) {
        return new Result<LlmConversationVO>().ok(llmConversationService.clear(id));
    }

    @PostMapping("/completions")
    @Operation(summary = "与默认主语言模型对话")
    @RequiresPermissions("sys:role:normal")
    public Result<LlmChatReplyVO> completions(@Valid @RequestBody LlmChatRequestDTO dto) {
        return new Result<LlmChatReplyVO>().ok(llmConversationService.complete(dto));
    }
}
