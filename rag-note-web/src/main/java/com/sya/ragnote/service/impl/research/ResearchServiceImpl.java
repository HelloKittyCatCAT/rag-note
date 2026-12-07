package com.sya.ragnote.service.impl.research;

import com.sya.ragnote.enums.result.ChatResultEnum;
import com.sya.ragnote.enums.result.ResearchResultEnum;
import com.sya.ragnote.exception.ServiceSystemException;
import com.sya.ragnote.graph.research.ResearchGraph;
import com.sya.ragnote.param.research.ResearchQuestionParam;
import com.sya.ragnote.service.research.ResearchService;
import com.sya.ragnote.service.conversation.ConversationContextService;
import com.sya.ragnote.vo.research.ResearchAnswerVo;
import jakarta.annotation.PreDestroy;
import java.util.List;
import java.util.concurrent.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 研究问答执行实现：检查功能开关，控制研究任务并发及总时间预算，调用 ResearchGraph。
 *
 * <p>与普通笔记问答共用 ConversationContextService；研究图可使用本轮授权的网页链接和 MCP 工具。
 * 本类直接返回研究结果，供调用方展示。
 */
@Service
public class ResearchServiceImpl implements ResearchService {
    private static final int TIMEOUT_SECONDS = 120;
    private final ResearchGraph graph;
    private final boolean enabled;
    private final ConversationContextService context;
    private final ExecutorService workers = new ThreadPoolExecutor(2, 2, 0, TimeUnit.SECONDS,
            new SynchronousQueue<>(), r -> {
                Thread worker = new Thread(r, "research-ask");
                worker.setDaemon(true);
                return worker;
            });

    /** 注入研究图、共享上下文服务及研究功能开关。 */
    public ResearchServiceImpl(ResearchGraph graph, ConversationContextService context,
            @Value("${rag.research.enabled:false}") boolean enabled) {
        this.graph = graph;
        this.context = context;
        this.enabled = enabled;
    }

    /**
     * 在 120 秒总预算内加载上下文并执行研究图；仅启用网页访问时传递本轮授权链接。
     * 并发已满时拒绝任务，超时或中断时取消任务，并保留研究流程抛出的业务异常。
     */
    @Override
    public ResearchAnswerVo ask(long ownerId, ResearchQuestionParam param) {
        if (!enabled) throw new ServiceSystemException(ResearchResultEnum.DISABLED);
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
        var ids = param.getNoteIds() == null ? null : List.copyOf(param.getNoteIds());
        String question = param.getQuestion();
        boolean allowWeb = param.isAllowWeb();
        var webUrls = !allowWeb || param.getWebUrls() == null
                ? List.<String>of() : List.copyOf(param.getWebUrls());
        var conversationId = param.getConversationId();
        var providerIds = param.getMcpProviderIds() == null ? List.<String>of()
                : List.copyOf(param.getMcpProviderIds());
        Future<ResearchAnswerVo> task;
        try {
            task = workers.submit(() -> graph.run(ownerId, question, ids, webUrls, deadline,
                    context.load(ownerId, conversationId, ids), providerIds));
        } catch (RejectedExecutionException rejected) {
            throw new ServiceSystemException(ChatResultEnum.REQUEST_LIMIT_EXCEEDED, rejected);
        }
        try {
            return task.get(Math.max(1, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
        } catch (TimeoutException timeout) {
            task.cancel(true);
            throw new ServiceSystemException(ChatResultEnum.MODEL_TIMEOUT, timeout);
        } catch (InterruptedException interrupted) {
            task.cancel(true);
            Thread.currentThread().interrupt();
            throw new ServiceSystemException(ChatResultEnum.MODEL_TIMEOUT, interrupted);
        } catch (ExecutionException failed) {
            if (failed.getCause() instanceof RuntimeException error) throw error;
            throw new IllegalStateException(failed);
        }
    }

    /** 服务销毁时中断研究任务并释放工作线程。 */
    @PreDestroy
    void close() {
        workers.shutdownNow();
    }
}
