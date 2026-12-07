package com.sya.ragnote.controller.user;

import com.sya.ragnote.param.user.*;
import com.sya.ragnote.security.LoginContext;
import com.sya.ragnote.service.user.UserService;
import com.sya.ragnote.vo.auth.InvitationVo;
import com.sya.ragnote.vo.common.*;
import com.sya.ragnote.vo.user.UserVo;
import com.sya.ragnote.web.Responses;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.*;

/**
 * 管理员接口入口（{@code /api/admin}）：创建邀请码、分页查询用户及启停账号。
 *
 * <p>从登录上下文取得操作人编号，由 {@link UserService} 校验管理员身份并执行管理规则。
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Tag(name = "用户管理")
public class UserController {
    private final UserService users;
    private final Responses responses;

    /** 为当前管理员创建邀请码，返回原始令牌及有效期。 */
    @PostMapping("/invitations")
    @Operation(summary = "创建邀请码")
    public ResultVo<InvitationVo> invitation() {
        return responses.ok(users.createInvitation(LoginContext.userId()));
    }

    /** 接收分页参数，查询管理员可查看的用户列表。 */
    @GetMapping("/users")
    @Operation(summary = "用户列表")
    public ResultVo<PageVo<UserVo>> list(@Valid QueryUserParam param) {
        return responses.ok(users.listUsers(LoginContext.userId(), param));
    }

    /** 提交目标用户的启用状态，由业务层处理管理员保护与禁用后的会话撤销。 */
    @PostMapping("/users/status")
    @Operation(summary = "修改用户状态")
    public ResultVo<Void> status(@Valid @RequestBody UpdateUserStatusParam param) {
        users.updateStatus(LoginContext.userId(), param);
        return responses.ok(null);
    }
}
