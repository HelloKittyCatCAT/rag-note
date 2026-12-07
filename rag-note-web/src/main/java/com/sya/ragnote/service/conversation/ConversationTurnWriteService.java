package com.sya.ragnote.service.conversation;

import java.util.UUID;

/** 在编排层取得业务锁并构建数据后，通过 Spring 代理集中写入数据库。 */
public interface ConversationTurnWriteService {
    void claim(long ownerId, UUID id, UUID messageId, String question, String hash, UUID token);
    void finish(long ownerId, UUID id, UUID token, String answer);
    void release(long ownerId, UUID id, UUID token);
}
