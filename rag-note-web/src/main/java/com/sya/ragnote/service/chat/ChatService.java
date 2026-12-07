package com.sya.ragnote.service.chat;

import com.sya.ragnote.dto.chat.ChatMemory;

import com.sya.ragnote.param.chat.AskQuestionParam;
import com.sya.ragnote.vo.chat.AskQuestionVo;

/**
 * 笔记问答执行服务：在一次调用中检索本人笔记、生成回答并校验引用。
 *
 * <p>由 ConversationService 传入历史上下文并调用；会话创建、轮次保存及重复消息处理由会话服务负责。
 * 本服务聚焦本轮回答的生成、并发限制和超时控制。
 */
public interface ChatService {
    /**
     * 使用指定笔记范围和会话上下文执行本轮 RAG 问答。
     *
     * @param ownerId 已认证的提问用户编号
     * @param param 问题及笔记范围，范围为 null 时检索本人全库
     * @param memory 已组装的历史、摘要和偏好，无上下文时传入 {@link ChatMemory#EMPTY}
     * @return 包含回答状态及可追溯笔记来源的结果
     */
    AskQuestionVo ask(long ownerId, AskQuestionParam param, ChatMemory memory);
}
