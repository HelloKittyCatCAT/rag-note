package com.sya.ragnote.service.conversation;

import com.sya.ragnote.entity.conversation.ConversationTurn;
import java.util.UUID;

/**
 * 会话轮次服务：管理消息幂等、同一会话的处理权及回答写入。
 *
 * <p>由 ConversationService 在调用模型前后使用，认领和完成各自通过短事务维护状态。
 * 模型执行期间使用带过期时间的处理令牌。
 */
public interface ConversationTurnService {
    /**
     * 轮次认领结果。
     *
     * @param token 本次新认领的处理令牌，复用已完成消息时为 null
     * @param completed 可复用的已完成轮次，新认领时为 null
     */
    record Claim(UUID token, ConversationTurn completed) {}

    /**
     * 校验会话归属和请求哈希，复用已完成结果或取得本轮处理权。
     * 同一消息编号内容冲突、已有轮次处理中或来源失效时拒绝请求。
     */
    Claim claim(long ownerId, UUID id, UUID messageId, String question, String hash);

    /** 核对处理令牌并保存回答，复查来源有效性后更新会话时间。 */
    void finish(long ownerId, UUID id, UUID messageId, UUID token, String answer);

    /** 提问失败后释放对应令牌的处理权，供后续重试重新认领。 */
    void release(long ownerId, UUID id, UUID token);
}
