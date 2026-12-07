package com.sya.ragnote.controller.profile;

import com.sya.ragnote.param.profile.SaveProfileParam;
import com.sya.ragnote.param.profile.ProfileSuggestionParam;
import com.sya.ragnote.vo.profile.ProfileSuggestionVo;
import com.sya.ragnote.security.LoginContext;
import com.sya.ragnote.service.profile.ProfileService;
import com.sya.ragnote.vo.common.ResultVo;
import com.sya.ragnote.vo.profile.ProfileVo;
import com.sya.ragnote.web.Responses;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 个人学习画像入口（{@code /api/profile}）：管理用户确认的学习目标和讲解偏好。
 *
 * <p>通过 {@link ProfileService} 读写画像，也可从指定会话提取待用户确认的建议。
 * 画像供后续问答组装上下文时参考。
 */
@RestController
@RequestMapping("/api/profile")
@RequiredArgsConstructor
public class ProfileController {
    private final ProfileService service;
    private final Responses responses;

    /** 读取当前用户的画像；尚未设置时返回默认关闭状态。 */
    @GetMapping
    public ResultVo<ProfileVo> get() { return responses.ok(service.get(LoginContext.userId())); }

    /** 保存当前用户主动提交的画像内容及启用状态。 */
    @PostMapping
    public ResultVo<ProfileVo> save(@Valid @RequestBody SaveProfileParam param) {
        return responses.ok(service.save(LoginContext.userId(), param));
    }

    /** 从本人指定会话提取画像建议，供用户审阅后通过保存接口确认。 */
    @PostMapping("/suggestions")
    public ResultVo<ProfileSuggestionVo> suggest(@Valid @RequestBody ProfileSuggestionParam param) {
        return responses.ok(service.suggest(LoginContext.userId(), param.conversationId()));
    }

    /** 清除当前用户已保存的画像。 */
    @DeleteMapping
    public ResultVo<Void> delete() {
        service.delete(LoginContext.userId());
        return responses.ok(null);
    }
}
