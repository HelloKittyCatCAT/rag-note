package com.sya.ragnote.service.impl.auth;

import com.sya.ragnote.entity.user.User;
import java.util.UUID;
import com.sya.ragnote.service.auth.RegistrationWriteService;
import com.sya.ragnote.exception.ServiceSystemException;
import com.sya.ragnote.enums.result.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 仅负责数据库写入。编排层持锁等待本 Bean 的事务代理提交或回滚后再解锁。 */
@Service
@RequiredArgsConstructor
public class RegistrationWriteServiceImpl implements RegistrationWriteService {
    private final com.sya.ragnote.dao.user.UserDao users;
    private final com.sya.ragnote.dao.auth.InvitationDao invitations;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public User save(User user, UUID invitationId) {
        users.insert(user);
        if (invitations.markUsed(invitationId, user.getId()) != 1) {
            throw new ServiceSystemException(AuthResultEnum.REGISTRATION_FAILED);
        }
        return user;
    }
}
