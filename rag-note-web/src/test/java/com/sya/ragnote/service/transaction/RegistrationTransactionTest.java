package com.sya.ragnote.service.transaction;

import com.sya.ragnote.config.RedisLockProperties;
import com.sya.ragnote.dao.auth.InvitationDao;
import com.sya.ragnote.dao.user.UserDao;
import com.sya.ragnote.entity.auth.Invitation;
import com.sya.ragnote.entity.user.User;
import com.sya.ragnote.exception.ServiceSystemException;
import com.sya.ragnote.lock.BusinessLocks;
import com.sya.ragnote.service.auth.RegistrationService;
import com.sya.ragnote.service.impl.auth.RegistrationServiceImpl;
import com.sya.ragnote.service.impl.auth.RegistrationWriteServiceImpl;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import javax.sql.DataSource;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 实际 Spring 事务代理与隔离 H2；仅模拟 Redis 网络和 DAO 的 SQL 映射。 */
class RegistrationTransactionTest {
    @Configuration
    @EnableTransactionManagement
    static class Transactions {
        @Bean
        DataSourceTransactionManager transactionManager(DataSource dataSource) {
            return new DataSourceTransactionManager(dataSource);
        }
    }

    @Test
    void commitsBeforeUnlockAndRejectsConsumedInvitationWithoutWriting() throws Exception {
        run(false);
    }

    @Test
    void laterWriteFailureRollsBackAllWritesBeforeUnlock() throws Exception {
        run(true);
    }

    void run(boolean failConsume) throws Exception {
        var dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        var jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("CREATE TABLE users(id BIGINT PRIMARY KEY, username VARCHAR(32))");
        jdbc.execute("CREATE TABLE invites(id INT PRIMARY KEY, consumed BOOLEAN)");
        jdbc.update("INSERT INTO invites VALUES(1,false)");
        var localLock = new ReentrantLock();
        var acquired = new ArrayList<String>();
        var lock = mock(RLock.class);
        when(lock.tryLock(anyLong(), eq(TimeUnit.MILLISECONDS))).thenAnswer(call -> {
            localLock.lock();
            return true;
        });
        when(lock.isHeldByCurrentThread()).thenAnswer(call -> localLock.isHeldByCurrentThread());
        doAnswer(call -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            localLock.unlock();
            return null;
        }).when(lock).unlock();
        var client = mock(RedissonClient.class);
        when(client.getLock(anyString())).thenAnswer(call -> {
            acquired.add(call.getArgument(0));
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            return lock;
        });
        var users = mock(UserDao.class);
        var invitations = mock(InvitationDao.class);
        var invitation = new Invitation();
        invitation.setId(UUID.randomUUID());
        invitation.setExpiresAt(Instant.now().plusSeconds(60));
        when(invitations.findByHash("hash")).thenAnswer(call -> {
            assertTrue(localLock.isHeldByCurrentThread());
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            if (Boolean.TRUE.equals(jdbc.queryForObject("SELECT consumed FROM invites", Boolean.class))) {
                invitation.setUsedBy(1L);
            }
            return invitation;
        });
        var completion = new ArrayList<Integer>();
        doAnswer(call -> {
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
            assertTrue(localLock.isHeldByCurrentThread());
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    assertTrue(localLock.isHeldByCurrentThread());
                    completion.add(status);
                }
            });
            var user = call.getArgument(0, User.class);
            user.setId(1L);
            jdbc.update("INSERT INTO users VALUES(1,?)", user.getUsername());
            return null;
        }).when(users).insert(any());
        when(invitations.markUsed(invitation.getId(), 1L)).thenAnswer(call -> {
            int count = jdbc.update("UPDATE invites SET consumed=true WHERE id=1 AND consumed=false");
            return failConsume ? 0 : count;
        });
        try (var context = new AnnotationConfigApplicationContext()) {
            context.register(Transactions.class);
            context.registerBean(DataSource.class, () -> dataSource);
            context.registerBean(UserDao.class, () -> users);
            context.registerBean(InvitationDao.class, () -> invitations);
            context.registerBean(BusinessLocks.class, () -> new BusinessLocks(client, new RedisLockProperties()));
            context.registerBean(RegistrationWriteServiceImpl.class);
            context.registerBean(RegistrationServiceImpl.class);
            context.refresh();
            var service = context.getBean(RegistrationService.class);
            if (failConsume) {
                assertThrows(ServiceSystemException.class, () -> service.createUser("alice", "encoded", "hash"));
                assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM users", Integer.class));
                assertFalse(jdbc.queryForObject("SELECT consumed FROM invites", Boolean.class));
                assertEquals(List.of(TransactionSynchronization.STATUS_ROLLED_BACK), completion);
            } else {
                service.createUser("alice", "encoded", "hash");
                assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM users", Integer.class));
                assertTrue(jdbc.queryForObject("SELECT consumed FROM invites", Boolean.class));
                assertEquals(List.of(TransactionSynchronization.STATUS_COMMITTED), completion);
                assertThrows(ServiceSystemException.class, () -> service.createUser("bob", "encoded", "hash"));
                assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM users", Integer.class));
            }
            assertFalse(localLock.isLocked());
            assertTrue(acquired.stream().allMatch(key -> key.startsWith("rag-note:lock:")));
        } finally {
            jdbc.execute("DROP ALL OBJECTS");
        }
    }
}
