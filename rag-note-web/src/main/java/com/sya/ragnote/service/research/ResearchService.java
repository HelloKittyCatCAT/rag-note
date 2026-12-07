package com.sya.ragnote.service.research;

import com.sya.ragnote.param.research.ResearchQuestionParam;
import com.sya.ragnote.vo.research.ResearchAnswerVo;

/**
 * 研究问答服务：组织可调用笔记检索、授权网页链接和 MCP 工具的研究流程。
 *
 * <p>研究模式受功能开关控制，并复用 ConversationContextService 加载上下文。
 * 本服务返回本次研究结果，不写入研究轮次；普通会话提问及历史保存由 ConversationService 组织。
 */
public interface ResearchService {
    /**
     * 在研究并发与时间预算内执行问题分析、工具调用和回答生成。
     *
     * @param ownerId 已认证的提问用户编号
     * @param param 问题、笔记范围、可选会话及本轮网页与 MCP 使用授权
     * @return 研究回答及其来源
     */
    ResearchAnswerVo ask(long ownerId, ResearchQuestionParam param);
}
