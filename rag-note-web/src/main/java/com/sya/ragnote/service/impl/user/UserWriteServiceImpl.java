package com.sya.ragnote.service.impl.user;

import com.sya.ragnote.entity.user.User;
import com.sya.ragnote.entity.auth.Invitation;
import com.sya.ragnote.service.user.UserWriteService;
import com.sya.ragnote.exception.ServiceSystemException;
import com.sya.ragnote.enums.result.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 仅负责数据库写入。编排层持锁等待本 Bean 的事务代理提交或回滚后再解锁。 */
@Service
@RequiredArgsConstructor
public class UserWriteServiceImpl implements UserWriteService {
    private final com.sya.ragnote.dao.user.UserDao users;
    private final com.sya.ragnote.dao.auth.InvitationDao invitations;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createUser(User user) {
        users.insert(user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createInvitation(Invitation invitation) {
        invitations.insert(invitation);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(long userId, boolean expectedEnabled, boolean enabled) {
        if (users.updateEnabled(userId, expectedEnabled, enabled) != 1) {
            throw new ServiceSystemException(UserResultEnum.USER_STATE_CHANGED);
        }
        if (!enabled) users.revokeSessions(userId);
    }
}
