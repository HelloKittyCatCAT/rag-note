package com.sya.ragnote.service.auth;

import com.sya.ragnote.entity.user.User;

/**
 * 注册编排服务：将锁定邀请码和用户名，在事务外校验，再通过独立服务原子写入用户和邀请码。
 *
 * <p>由 AuthService 在完成密码校验和哈希后调用；返回实体供 Web 模块内部继续处理。
 */
public interface RegistrationService {
    /**
     * 校验邀请码和用户名占用情况，创建用户并标记邀请码已使用。
     *
     * @param username 已规范化的用户名
     * @param passwordHash 已编码的密码哈希
     * @param inviteHash 邀请令牌的哈希
     * @return 新建的用户实体
     */
    User createUser(String username, String passwordHash, String inviteHash);
}
