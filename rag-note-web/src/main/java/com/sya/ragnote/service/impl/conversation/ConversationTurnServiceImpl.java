package com.sya.ragnote.service.impl.conversation;

import com.sya.ragnote.constants.RedissonConstant;
import com.sya.ragnote.dao.conversation.ConversationDao;
import com.sya.ragnote.enums.result.ChatResultEnum;
import com.sya.ragnote.enums.result.ConversationResultEnum;
import com.sya.ragnote.exception.ServiceSystemException;
import com.sya.ragnote.lock.BusinessLocks;
import com.sya.ragnote.service.conversation.ConversationTurnService;
import com.sya.ragnote.service.conversation.ConversationTurnWriteService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 会话轮次状态实现：通过 Redis 会话锁、短写入事务和处理令牌协调同一会话中的并发提问及重试。
 *
 * <p>认领时校验消息幂等并取得 Redis 会话锁，模型执行交给事务外的 ChatService，完成后再校验令牌并保存回答。
 */
@Service
@RequiredArgsConstructor
public class ConversationTurnServiceImpl implements ConversationTurnService {
    private final ConversationDao dao;
    private final BusinessLocks locks;
    private final ConversationTurnWriteService writes;

    /**
     * 锁定本人会话，检查同消息编号的请求内容与已完成结果，并清理过期处理权。
     * 会话空闲时创建处理令牌，否则拒绝冲突或仍在执行中的提问。
     */
    @Override
    public Claim claim(long ownerId, UUID id, UUID messageId, String question, String hash) {
        try (var conversationLock = locks.acquire(RedissonConstant.CONVERSATION.formatted(ownerId, id))) {
            if (dao.find(ownerId, id) == null) {
                throw new ServiceSystemException(ConversationResultEnum.NOT_FOUND);
            }
            var existing = dao.findTurn(ownerId, id, messageId);
            if (existing != null) {
                if (!hash.equals(existing.requestHash())) {
                    throw new ServiceSystemException(ConversationResultEnum.MESSAGE_ID_CONFLICT);
                }
                if (existing.answerJson() != null) {
                    if (!existing.sourcesAvailable()) {
                        throw new ServiceSystemException(ChatResultEnum.SOURCE_CHANGED);
                    }
                    return new Claim(null, existing);
                }
            }
            // busy 仅统计未过期轮次。过期清理与新令牌写入交给同一个短事务。
            if (dao.busy(ownerId, id)) {
                throw new ServiceSystemException(ConversationResultEnum.TURN_IN_PROGRESS);
            }
            UUID token = UUID.randomUUID();
            writes.claim(ownerId, id, messageId, question, hash, token);
            return new Claim(token, null);
        }
    }

    /** 在事务外核对会话和来源，条件写入核对处理令牌，保存回答并复查来源；来源失效时回滚本次完成操作。 */
    @Override
    public void finish(long ownerId, UUID id, UUID messageId, UUID token, String answer) {
        // 固定顺序为会话锁、用户写锁，兼容外层 ask 的可重入会话锁。
        try (var conversationLock = locks.acquire(RedissonConstant.CONVERSATION.formatted(ownerId, id));
             var userLock = locks.acquire(RedissonConstant.USER_WRITES.formatted(ownerId))) {
            if (dao.find(ownerId, id) == null) {
                throw new ServiceSystemException(ConversationResultEnum.NOT_FOUND);
            }
            if (!dao.sourcesAvailable(ownerId, answer)) {
                throw new ServiceSystemException(ChatResultEnum.SOURCE_CHANGED);
            }
            // 事务内条件更新再次检查令牌、账号状态和来源，并与会话时间更新一起提交。
            writes.finish(ownerId, id, token, answer);
        }
    }

    /** 按用户、会话和令牌范围释放失败轮次的处理权，避免影响其他请求。 */
    @Override
    public void release(long ownerId, UUID id, UUID token) {
        try (var conversationLock = locks.acquire(RedissonConstant.CONVERSATION.formatted(ownerId, id))) {
            writes.release(ownerId, id, token);
        }
    }
}
