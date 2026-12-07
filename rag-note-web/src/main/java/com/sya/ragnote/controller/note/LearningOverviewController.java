package com.sya.ragnote.controller.note;

import com.sya.ragnote.security.LoginContext;
import com.sya.ragnote.service.note.LearningOverviewService;
import com.sya.ragnote.vo.common.ResultVo;
import com.sya.ragnote.vo.note.LearningOverviewVo;
import com.sya.ragnote.web.Responses;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 学习概览入口（{@code /api/notes/overview}）：展示本人笔记覆盖的主题与统计范围。
 *
 * <p>主题汇总由 {@link LearningOverviewService} 完成，用于了解笔记内容分布。
 */
@RestController
@RequestMapping("/api/notes/overview")
@RequiredArgsConstructor
public class LearningOverviewController {
    private final LearningOverviewService service;
    private final Responses responses;

    /** 查询当前用户的笔记总数、已覆盖数量及由标题和章节整理出的主题。 */
    @GetMapping
    public ResultVo<LearningOverviewVo> overview() {
        return responses.ok(service.overview(LoginContext.userId()));
    }
}
