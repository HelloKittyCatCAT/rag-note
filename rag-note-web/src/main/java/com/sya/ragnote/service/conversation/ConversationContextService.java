package com.sya.ragnote.service.conversation;

import com.sya.ragnote.dto.chat.ChatMemory;
import java.util.List;
import java.util.UUID;

/**
 * 问答上下文组装服务：将近期历史、旧轮次摘要和已启用的学习偏好合并成 ChatMemory。
 *
 * <p>由会话问答与研究问答共同使用，为各自的回答生成流程提供上下文。
 */
public interface ConversationContextService {
    /**
     * 按用户与笔记范围加载可用上下文，过滤超出指定笔记范围的历史来源。
     *
     * @param ownerId 已认证的用户编号
     * @param conversationId 指定会话编号；为 null 时仅加载已启用的个人偏好
     * @param noteIds 本轮限定的笔记范围；为 null 时可使用全库对应历史及旧轮次摘要
     * @return 供本轮回答生成使用的上下文
     */
    ChatMemory load(long ownerId, UUID conversationId, List<UUID> noteIds);
}
