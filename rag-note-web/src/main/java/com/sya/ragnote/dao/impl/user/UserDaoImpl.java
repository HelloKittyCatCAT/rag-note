package com.sya.ragnote.dao.impl.user;

import com.sya.ragnote.dao.user.UserDao;
import com.sya.ragnote.entity.user.User;
import com.sya.ragnote.mapper.user.UserMapper;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
@RequiredArgsConstructor
public class UserDaoImpl implements UserDao {
    private final UserMapper mapper;

    public User findById(long id) {
        return mapper.findById(id);
    }

    public User findByUsername(String username) {
        return mapper.findByUsername(username);
    }

    public void insert(User user) {
        if (mapper.insert(user) != 1) {
            throw new com.sya.ragnote.exception.ServiceSystemException(
                    com.sya.ragnote.enums.result.AuthResultEnum.REGISTRATION_FAILED);
        }
    }

    public long countAdmins() {
        return mapper.countAdmins();
    }

    public long countEnabledAdmins() {
        return mapper.countEnabledAdmins();
    }

    public int updateEnabled(long id, boolean expectedEnabled, boolean enabled) {
        return mapper.updateEnabled(id, expectedEnabled, enabled);
    }

    public long countUsers() {
        return mapper.countUsers();
    }

    public List<User> listUsers(long offset, int size) {
        return mapper.listUsers(offset, size);
    }

    public void revokeSessions(long userId) {
        mapper.revokeSessions(Long.toString(userId));
    }
}
