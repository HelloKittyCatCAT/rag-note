package com.sya.ragnote.service.chat;

import com.sya.ragnote.dto.chat.ValidatedAnswer;
import com.sya.ragnote.dto.note.NoteEvidence;

import java.util.List;

/**
 * 笔记回答校验服务：检查模型输出结构及正文引用与本轮证据编号的对应关系。
 *
 * <p>与 ChatService 配合，在返回前复查来源；格式或引用不合格时降级为证据展示。
 */
public interface AnswerValidationService {
    /**
     * 解析模型原始输出，返回已回答、证据不足或仅展示证据的结果。
     *
     * @param ownerId 本轮提问用户编号，用于复查证据归属和账号状态
     * @param evidence 按本轮来源编号顺序排列的检索片段
     * @param raw 待校验的模型原始输出
     * @return 校验或降级后的回答，保留本轮有效证据
     */
    ValidatedAnswer validate(long ownerId, List<NoteEvidence> evidence, String raw);
}
