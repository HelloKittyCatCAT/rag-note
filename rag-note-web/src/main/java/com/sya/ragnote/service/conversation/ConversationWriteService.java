package com.sya.ragnote.service.conversation;

import java.util.UUID;

/** 会话元数据写入，删除由持有会话 Redis 锁的编排方法调用。 */
public interface ConversationWriteService {
    void create(long ownerId, UUID id, String title);
    void delete(long ownerId, UUID id);
}
