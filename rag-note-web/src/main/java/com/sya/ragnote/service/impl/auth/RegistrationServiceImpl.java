package com.sya.ragnote.service.impl.auth;

import com.sya.ragnote.constants.RedissonConstant;
import com.sya.ragnote.dao.auth.InvitationDao;
import com.sya.ragnote.dao.user.UserDao;
import com.sya.ragnote.entity.user.User;
import com.sya.ragnote.enums.result.AuthResultEnum;
import com.sya.ragnote.enums.user.UserRole;
import com.sya.ragnote.exception.ServiceSystemException;
import com.sya.ragnote.lock.BusinessLocks;
import com.sya.ragnote.service.auth.RegistrationService;
import com.sya.ragnote.service.auth.RegistrationWriteService;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 注册事务实现：通过 Redis 保护邀请码和用户名，将已校验数据交给独立写入事务。
 *
 * <p>由 AuthServiceImpl 调用，独立的 Spring 服务确保注册事务经过代理生效。
 */
@Service
@RequiredArgsConstructor
public class RegistrationServiceImpl implements RegistrationService {
    private final InvitationDao invitations;
    private final UserDao users;
    private final BusinessLocks locks;
    private final RegistrationWriteService writes;

    /** 校验邀请码有效期、使用状态与用户名唯一性，校验在事务外完成，写入失败由独立代理回滚。 */
    public User createUser(String username, String passwordHash, String inviteHash) {
        // 固定顺序为邀请码、用户名，跨实例注册和管理员初始化共用用户名锁。
        try (var inviteLock = locks.acquire(RedissonConstant.INVITATION.formatted(inviteHash));
             var usernameLock = locks.acquire(RedissonConstant.USERNAME.formatted(username))) {
            var invitation = invitations.findByHash(inviteHash);
            if (invitation == null
                    || invitation.getUsedBy() != null
                    || !invitation.getExpiresAt().isAfter(Instant.now())) {
                throw new ServiceSystemException(AuthResultEnum.REGISTRATION_FAILED);
            }
            if (users.findByUsername(username) != null) {
                throw new ServiceSystemException(AuthResultEnum.REGISTRATION_FAILED);
            }
            User user = new User();
            user.setUsername(username);
            user.setPasswordHash(passwordHash);
            user.setRole(UserRole.USER);
            user.setEnabled(true);
            return writes.save(user, invitation.getId());
        }
    }
}
