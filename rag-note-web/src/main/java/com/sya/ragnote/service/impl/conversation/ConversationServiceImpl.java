package com.sya.ragnote.service.impl.conversation;

import com.sya.ragnote.constants.RedissonConstant;
import com.sya.ragnote.dao.conversation.ConversationDao;
import com.sya.ragnote.entity.conversation.Conversation;
import com.sya.ragnote.entity.conversation.ConversationTurn;
import com.sya.ragnote.enums.result.ConversationResultEnum;
import com.sya.ragnote.exception.ServiceSystemException;
import com.sya.ragnote.lock.BusinessLocks;
import com.sya.ragnote.param.chat.AskQuestionParam;
import com.sya.ragnote.param.common.PageParam;
import com.sya.ragnote.param.conversation.ConversationAskParam;
import com.sya.ragnote.param.conversation.CreateConversationParam;
import com.sya.ragnote.service.chat.ChatService;
import com.sya.ragnote.service.conversation.ConversationContextService;
import com.sya.ragnote.service.conversation.ConversationService;
import com.sya.ragnote.service.conversation.ConversationTurnService;
import com.sya.ragnote.service.conversation.ConversationWriteService;
import com.sya.ragnote.vo.chat.AskQuestionVo;
import com.sya.ragnote.vo.common.PageVo;
import com.sya.ragnote.vo.conversation.ConversationTurnVo;
import com.sya.ragnote.vo.conversation.ConversationVo;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/**
 * 会话业务实现：管理会话列表与历史，并协调一轮提问从认领到结果保存的流程。
 *
 * <p>ConversationTurnService 管理消息幂等及处理权，ConversationContextService 加载上下文，
 * ChatService 检索笔记并生成回答；本类将这些能力组织成会话中的完整提问操作。
 */
@Service
@RequiredArgsConstructor
public class ConversationServiceImpl implements ConversationService {
    private final ConversationDao dao;
    private final ConversationTurnService turns;
    private final ChatService chat;
    private final ConversationContextService context;
    private final BusinessLocks locks;
    private final ConversationWriteService writes;
    private final JsonMapper json = JsonMapper.builder().build();

    /** 生成会话编号，保存归属与去除首尾空白的标题后读取会话资料。 */
    @Override
    public ConversationVo create(long ownerId, CreateConversationParam param) {
        UUID id = UUID.randomUUID();
        writes.create(ownerId, id, param.title().strip());
        return toVo(dao.find(ownerId, id));
    }

    /** 通过 DAO 分页读取本人会话，并返回总数及分页信息。 */
    @Override
    public PageVo<ConversationVo> list(long ownerId, PageParam page) {
        return new PageVo<>(dao.list(ownerId, offset(page), page.getSize()).stream()
                .map(ConversationServiceImpl::toVo).toList(),
                dao.count(ownerId), page.getPage(), page.getSize());
    }

    /** 先验证会话归属，再分页读取可用轮次并还原已保存的回答。 */
    @Override
    public PageVo<ConversationTurnVo> history(long ownerId, UUID id, PageParam page) {
        if (dao.find(ownerId, id) == null) {
            throw new ServiceSystemException(ConversationResultEnum.NOT_FOUND);
        }
        return new PageVo<>(dao.history(ownerId, id, offset(page), page.getSize()).stream()
                .map(this::toVo).toList(), dao.countHistory(ownerId, id), page.getPage(), page.getSize());
    }

    /**
     * 按消息编号与请求哈希认领轮次，加载上下文后调用 ChatService，并保存序列化回答。
     * 已完成的相同消息直接复用；执行失败时释放本次处理令牌，再传播原异常。
     */
    @Override
    public ConversationTurnVo ask(long ownerId, ConversationAskParam param) {
        UUID id = param.conversationId();
        // 锁覆盖模型调用及回答事务，watchdog 续期；删除入口使用同一把会话锁。
        try (var conversationLock = locks.acquire(RedissonConstant.CONVERSATION.formatted(ownerId, id))) {
            var message = param.message();
            var claim = turns.claim(ownerId, id, param.clientMessageId(), message.getQuestion(), hash(message));
            if (claim.completed() != null) {
                return toVo(claim.completed());
            }
            try {
                // 历史、摘要和画像在调用模型前统一组装，研究模式复用同一个入口。
                var memory = context.load(ownerId, id, message.getNoteIds());
                var answer = chat.ask(ownerId, message, memory);
                turns.finish(ownerId, id, param.clientMessageId(), claim.token(), json.writeValueAsString(answer));
                return new ConversationTurnVo(param.clientMessageId(), message.getQuestion(), answer);
            } catch (RuntimeException failure) {
                try {
                    turns.release(ownerId, id, claim.token());
                } catch (RuntimeException releaseFailure) {
                    failure.addSuppressed(releaseFailure);
                }
                throw failure;
            }
        }
    }

    /** 按所有者范围删除会话，未匹配时抛出会话不存在异常。 */
    @Override
    public void delete(long ownerId, UUID id) {
        try (var conversationLock = locks.acquire(RedissonConstant.CONVERSATION.formatted(ownerId, id))) {
            if (dao.find(ownerId, id) == null) {
                throw new ServiceSystemException(ConversationResultEnum.NOT_FOUND);
            }
            writes.delete(ownerId, id);
        }
    }

    /** 将持久化的回答 JSON 还原为前端使用的会话轮次结果。 */
    private ConversationTurnVo toVo(ConversationTurn turn) {
        return new ConversationTurnVo(turn.clientMessageId(), turn.question(),
                json.readValue(turn.answerJson(), AskQuestionVo.class));
    }

    /** 提取会话编号、标题和更新时间用于列表及创建结果。 */
    private static ConversationVo toVo(Conversation conversation) {
        return new ConversationVo(conversation.id(), conversation.title(), conversation.updatedAt());
    }

    /** 将从 1 开始的页码换算成 DAO 使用的记录偏移量。 */
    private static long offset(PageParam page) {
        return (page.getPage() - 1L) * page.getSize();
    }

    /** 对问题及笔记范围的序列化内容计算哈希，用于识别同一消息编号的内容冲突。 */
    private String hash(AskQuestionParam message) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(json.writeValueAsBytes(message)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
