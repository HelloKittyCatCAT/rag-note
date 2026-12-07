package com.sya.ragnote.service.impl.conversation;

import java.util.UUID;
import com.sya.ragnote.service.conversation.ConversationTurnWriteService;
import com.sya.ragnote.exception.ServiceSystemException;
import com.sya.ragnote.enums.result.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 仅负责数据库写入。编排层持锁等待本 Bean 的事务代理提交或回滚后再解锁。 */
@Service
@RequiredArgsConstructor
public class ConversationTurnWriteServiceImpl implements ConversationTurnWriteService {
    private final com.sya.ragnote.dao.conversation.ConversationDao dao;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void claim(long ownerId, UUID id, UUID messageId, String question, String hash, UUID token) {
        dao.expire(ownerId, id);
        if (dao.claim(ownerId, id, messageId, question, hash, token) != 1) {
            throw new ServiceSystemException(ConversationResultEnum.TURN_EXPIRED);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void finish(long ownerId, UUID id, UUID token, String answer) {
        if (dao.finish(ownerId, id, token, answer) != 1 || dao.touch(ownerId, id) != 1) {
            throw new ServiceSystemException(ConversationResultEnum.TURN_EXPIRED);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void release(long ownerId, UUID id, UUID token) {
        // 令牌已释放或过期时影响零行属于幂等成功。
        dao.release(ownerId, id, token);
    }
}
