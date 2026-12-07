package com.sya.ragnote.service.user;

import com.sya.ragnote.entity.user.User;
import com.sya.ragnote.entity.auth.Invitation;

/** 在编排层取得业务锁并构建数据后，通过 Spring 代理集中写入数据库。 */
public interface UserWriteService {
    void createUser(User user);
    void createInvitation(Invitation invitation);
    void updateStatus(long userId, boolean expectedEnabled, boolean enabled);
}
