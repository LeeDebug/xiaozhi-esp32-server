package xiaozhi.modules.llm.controller;

import org.apache.shiro.authz.annotation.RequiresPermissions;
import org.springframework.web.bind.annotation.GetMapping;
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
import xiaozhi.modules.llm.service.impl.LlmChatOrchestrator;
import xiaozhi.modules.llm.vo.LlmChatModelVO;
import xiaozhi.modules.llm.vo.LlmChatReplyVO;

@RestController
@RequestMapping("/llm-chat")
@Tag(name = "AI大模型对话")
@AllArgsConstructor
public class LlmChatController {

    private final LLMService llmService;
    private final LlmChatOrchestrator llmChatOrchestrator;

    @GetMapping("/model")
    @Operation(summary = "当前默认主语言模型")
    @RequiresPermissions("sys:role:normal")
    public Result<LlmChatModelVO> model() {
        return new Result<LlmChatModelVO>().ok(llmService.currentDefaultModel());
    }

    @PostMapping("/completions")
    @Operation(summary = "与默认主语言模型对话")
    @RequiresPermissions("sys:role:normal")
    public Result<LlmChatReplyVO> completions(@Valid @RequestBody LlmChatRequestDTO dto) {
        return new Result<LlmChatReplyVO>().ok(llmChatOrchestrator.reply(dto.getMessages()));
    }
}
