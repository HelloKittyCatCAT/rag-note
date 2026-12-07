package com.sya.ragnote.service.auth;

import com.sya.ragnote.entity.user.User;
import java.util.UUID;

/** 在编排层取得业务锁并构建数据后，通过 Spring 代理集中写入数据库。 */
public interface RegistrationWriteService {
    User save(User user, UUID invitationId);
}
