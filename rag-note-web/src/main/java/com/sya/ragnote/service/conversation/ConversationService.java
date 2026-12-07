package com.sya.ragnote.service.conversation;

import com.sya.ragnote.param.conversation.ConversationAskParam;
import com.sya.ragnote.param.conversation.CreateConversationParam;
import com.sya.ragnote.param.common.PageParam;
import com.sya.ragnote.vo.common.PageVo;
import com.sya.ragnote.vo.conversation.ConversationVo;
import com.sya.ragnote.vo.conversation.ConversationTurnVo;
import java.util.UUID;

/**
 * 会话业务服务：管理会话与历史，并组织每轮提问的完整流程。
 *
 * <p>通过 {@link ConversationTurnService} 处理轮次与重复消息，通过 {@link ConversationContextService}
 * 加载历史和偏好，再调用 ChatService 生成回答并保存结果。
 */
public interface ConversationService {
    /** 为指定用户创建带标题的新会话。 */
    ConversationVo create(long ownerId, CreateConversationParam param);

    /** 分页查询本人的会话列表。 */
    PageVo<ConversationVo> list(long ownerId, PageParam page);

    /** 校验会话归属，按最近轮次优先分页返回可用的已完成问答。 */
    PageVo<ConversationTurnVo> history(long ownerId, UUID id, PageParam page);

    /**
     * 在本人会话中认领消息、加载上下文、执行笔记问答并保存本轮结果。
     * 相同客户端消息编号和相同请求内容可复用已完成结果。
     */
    ConversationTurnVo ask(long ownerId, ConversationAskParam param);

    /** 删除本人的指定会话及关联问答历史。 */
    void delete(long ownerId, UUID id);
}
