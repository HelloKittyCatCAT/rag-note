package com.sya.ragnote.service.auth;

import com.sya.ragnote.param.auth.*;
import com.sya.ragnote.security.LoginUser;
import com.sya.ragnote.vo.user.UserVo;

/**
 * 认证业务服务：处理注册资料、验证登录凭据并查询有效用户。
 *
 * <p>注册写入交给 {@link RegistrationService} 保证事务一致性；HTTP 登录会话由 AuthController 建立。
 */
public interface AuthService {
    /** 校验注册密码并使用邀请码创建普通用户，返回可对外展示的用户资料。 */
    UserVo register(RegisterParam param);

    /** 校验用户名、密码和账号状态，返回供安全上下文使用的登录身份。 */
    LoginUser authenticate(LoginParam param);

    /** 按已认证用户编号查询资料，并拒绝已不存在或已禁用的账号。 */
    UserVo me(long userId);
}
