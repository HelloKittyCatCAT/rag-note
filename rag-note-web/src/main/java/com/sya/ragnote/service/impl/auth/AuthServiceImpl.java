package com.sya.ragnote.service.impl.auth;

import com.sya.ragnote.dao.user.UserDao;
import com.sya.ragnote.entity.user.User;
import com.sya.ragnote.enums.result.*;
import com.sya.ragnote.exception.ServiceSystemException;
import com.sya.ragnote.param.auth.*;
import com.sya.ragnote.security.*;
import com.sya.ragnote.service.auth.*;
import com.sya.ragnote.vo.user.UserVo;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Locale;

/**
 * 认证业务实现：校验密码策略、编码注册密码、验证凭据并转换用户资料。
 *
 * <p>注册数据交给 RegistrationService 的独立事务保存；登录身份返回给 Controller 建立 HTTP 会话。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuthServiceImpl implements AuthService {
    private final UserDao users;
    private final RegistrationService registration;
    private final PasswordEncoder passwords;
    private static final String DUMMY_HASH =
            "$2a$12$R9h/cIPz0gi.URNNX3kh2OPST9/PgBkqquzi.Ss7KIUgO2t0jWMUW";

    /** 校验并编码密码、规范化用户名，再调用注册事务服务消费邀请码并创建用户。 */
    public UserVo register(RegisterParam param) {
        if (!PasswordPolicy.valid(param.getPassword())) {
            throw new ServiceSystemException(CommonResultEnum.INVALID_PARAMETER);
        }
        String hash = passwords.encode(param.getPassword());
        try {
            User user =
                    registration.createUser(
                            param.getUsername().toLowerCase(Locale.ROOT),
                            hash,
                            AuthTokens.hash(param.getInviteToken()));
            log.info(
                    "Account created userId={} requestId={}",
                    user.getId(),
                    org.slf4j.MDC.get("requestId"));
            return toVo(user);
        } catch (DataIntegrityViolationException e) {
            throw new ServiceSystemException(AuthResultEnum.REGISTRATION_FAILED, e);
        }
    }

    /** 比对密码并检查账号状态，用户名不存在时仍执行哈希比对，以减少校验耗时差异。 */
    public LoginUser authenticate(LoginParam param) {
        if (!PasswordPolicy.valid(param.getPassword())) {
            throw new ServiceSystemException(AuthResultEnum.INVALID_CREDENTIALS);
        }
        User user = users.findByUsername(param.getUsername().toLowerCase(Locale.ROOT));
        boolean matched =
                passwords.matches(
                        param.getPassword(), user == null ? DUMMY_HASH : user.getPasswordHash());
        if (user == null || !matched) {
            log.info("Login rejected requestId={}", org.slf4j.MDC.get("requestId"));
            throw new ServiceSystemException(AuthResultEnum.INVALID_CREDENTIALS);
        }
        if (!user.isEnabled()) {
            throw new ServiceSystemException(AuthResultEnum.ACCOUNT_DISABLED);
        }
        log.info(
                "Login accepted userId={} requestId={}",
                user.getId(),
                org.slf4j.MDC.get("requestId"));
        return new LoginUser(user.getId(), user.getUsername(), user.getRole());
    }

    /** 重新检查账号是否存在且启用，再返回当前用户资料。 */
    public UserVo me(long userId) {
        User user = users.findById(userId);
        if (user == null) {
            throw new ServiceSystemException(AuthResultEnum.NOT_AUTHENTICATED);
        }
        if (!user.isEnabled()) {
            throw new ServiceSystemException(AuthResultEnum.ACCOUNT_DISABLED);
        }
        return toVo(user);
    }

    /** 提取可对外展示的用户字段，将编号转为字符串并排除密码哈希。 */
    public static UserVo toVo(User user) {
        UserVo vo = new UserVo();
        vo.setId(Long.toString(user.getId()));
        vo.setUsername(user.getUsername());
        vo.setRole(user.getRole());
        vo.setEnabled(user.isEnabled());
        return vo;
    }
}
