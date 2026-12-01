package xiaozhi.modules.llm.service;

import java.util.List;

import xiaozhi.modules.llm.vo.LlmChatSourceVO;

public record LlmDataReadResult(String digest, List<LlmChatSourceVO> sources) {

    public LlmDataReadResult {
        sources = sources == null ? List.of() : List.copyOf(sources);
    }
}
