package com.sya.ragnote.controller.auth;

import com.sya.ragnote.param.auth.*;
import com.sya.ragnote.security.*;
import com.sya.ragnote.service.auth.AuthService;
import com.sya.ragnote.vo.auth.CsrfVo;
import com.sya.ragnote.vo.common.ResultVo;
import com.sya.ragnote.vo.user.UserVo;
import com.sya.ragnote.web.Responses;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.servlet.http.*;
import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 认证接口入口（{@code /api/auth}）：提供 CSRF 令牌、注册、登录和当前用户查询。
 *
 * <p>账号与密码校验交给 {@link AuthService}；本层负责绑定请求，并在登录成功后建立 HTTP 会话。
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "认证")
public class AuthController {
    private final AuthService auth;
    private final Responses responses;
    private final SessionAuthenticationStrategy sessions;
    private final SecurityContextRepository contexts;

    /** 返回 CSRF 令牌及其请求头名称，供客户端在后续写请求中携带。 */
    @GetMapping("/csrf")
    @Operation(summary = "获取CSRF令牌")
    public ResultVo<CsrfVo> csrf(CsrfToken token) {
        CsrfVo vo = new CsrfVo();
        vo.setToken(token.getToken());
        vo.setHeaderName(token.getHeaderName());
        return responses.ok(vo);
    }

    /** 接收邀请码注册请求，返回新用户资料；注册成功后仍需单独登录。 */
    @PostMapping("/register")
    @Operation(summary = "邀请码注册")
    public ResultVo<UserVo> register(@Valid @RequestBody RegisterParam param) {
        return responses.ok(auth.register(param));
    }

    /** 校验登录凭据，执行会话认证策略并保存安全上下文，返回当前用户资料。 */
    @PostMapping("/login")
    @Operation(summary = "登录")
    public ResultVo<UserVo> login(
            @Valid @RequestBody LoginParam param,
            HttpServletRequest request,
            HttpServletResponse response) {
        LoginUser user = auth.authenticate(param);
        var authentication =
                UsernamePasswordAuthenticationToken.authenticated(
                        user,
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + user.role().name())));
        sessions.onAuthentication(authentication, request, response);
        request.getSession(true).setMaxInactiveInterval(1800);
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
        return responses.ok(auth.me(user.id()));
    }

    /** 从已认证上下文取得用户编号，查询当前有效用户资料。 */
    @GetMapping("/me")
    @Operation(summary = "当前用户")
    public ResultVo<UserVo> me() {
        return responses.ok(auth.me(LoginContext.userId()));
    }
}
