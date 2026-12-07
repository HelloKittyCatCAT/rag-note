package com.sya.ragnote.controller.research;

import com.sya.ragnote.param.research.ResearchQuestionParam;
import com.sya.ragnote.security.LoginContext;
import com.sya.ragnote.service.research.ResearchService;
import com.sya.ragnote.vo.common.ResultVo;
import com.sya.ragnote.vo.research.ResearchAnswerVo;
import com.sya.ragnote.web.Responses;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 研究问答入口（{@code /api/research}）：提交可结合笔记、授权网页链接和 MCP 工具的问题。
 *
 * <p>由 {@link ResearchService} 组织工具调用与回答；可引用已有会话上下文，结果直接返回本次请求。
 * 会话的创建、历史保存和普通笔记提问由 ConversationController 提供。
 */
@RestController
@RequestMapping("/api/research")
@RequiredArgsConstructor
public class ResearchController {
    private final ResearchService service;
    private final Responses responses;

    /** 接收问题、笔记范围及本轮外部工具授权，返回研究回答和来源。 */
    @PostMapping("/ask")
    public ResultVo<ResearchAnswerVo> ask(@Valid @RequestBody ResearchQuestionParam param) {
        return responses.ok(service.ask(LoginContext.userId(), param));
    }
}
