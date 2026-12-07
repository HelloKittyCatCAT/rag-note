package com.sya.ragnote.controller.conversation;

import com.sya.ragnote.param.common.PageParam;
import com.sya.ragnote.param.conversation.ConversationAskParam;
import com.sya.ragnote.param.conversation.CreateConversationParam;
import com.sya.ragnote.security.LoginContext;
import com.sya.ragnote.service.conversation.ConversationService;
import com.sya.ragnote.vo.common.PageVo;
import com.sya.ragnote.vo.common.ResultVo;
import com.sya.ragnote.vo.conversation.ConversationTurnVo;
import com.sya.ragnote.vo.conversation.ConversationVo;
import com.sya.ragnote.web.Responses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 笔记会话入口（{@code /api/conversations}）：管理会话、查询历史并接收会话中的提问。
 *
 * <p>本层将登录用户和参数传给 {@link ConversationService}。
 * 会话服务组织历史上下文并保存轮次，再调用 ChatService 完成本轮笔记问答。
 */
@RestController
@RequestMapping("/api/conversations")
@Tag(name = "笔记会话")
@RequiredArgsConstructor
public class ConversationController {
    private final ConversationService service;
    private final Responses responses;

    /** 为当前用户创建一个指定标题的会话。 */
    @PostMapping
    @Operation(summary = "创建会话")
    public ResultVo<ConversationVo> create(@Valid @RequestBody CreateConversationParam param) {
        return responses.ok(service.create(LoginContext.userId(), param));
    }

    /** 分页查询当前用户的会话列表。 */
    @GetMapping
    @Operation(summary = "分页查询本人会话")
    public ResultVo<PageVo<ConversationVo>> list(@Valid PageParam page) {
        return responses.ok(service.list(LoginContext.userId(), page));
    }

    /** 按最近轮次优先分页读取指定会话中可用的问答历史。 */
    @GetMapping("/messages")
    @Operation(summary = "按最近轮次优先查询会话历史")
    public ResultVo<PageVo<ConversationTurnVo>> history(
            @RequestParam("conversationId") UUID id, @Valid PageParam page) {
        return responses.ok(service.history(LoginContext.userId(), id, page));
    }

    /** 接收会话编号、客户端消息编号和问题，返回保存后的本轮问答结果。 */
    @PostMapping("/ask")
    @Operation(summary = "在本人会话中提问")
    public ResultVo<ConversationTurnVo> ask(@Valid @RequestBody ConversationAskParam param) {
        return responses.ok(service.ask(LoginContext.userId(), param));
    }

    /** 删除当前用户的指定会话及关联历史。 */
    @DeleteMapping
    @Operation(summary = "删除本人会话及历史")
    public ResultVo<Void> delete(@RequestParam("conversationId") UUID id) {
        service.delete(LoginContext.userId(), id);
        return responses.ok(null);
    }
}
