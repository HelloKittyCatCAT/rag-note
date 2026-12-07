package com.sya.ragnote.service.transaction;

import com.sya.ragnote.dao.auth.InvitationDao;
import com.sya.ragnote.dao.conversation.ConversationDao;
import com.sya.ragnote.dao.note.*;
import com.sya.ragnote.dao.user.UserDao;
import com.sya.ragnote.entity.note.Note;
import com.sya.ragnote.enums.result.CommonResultEnum;
import com.sya.ragnote.exception.ServiceSystemException;
import com.sya.ragnote.service.impl.conversation.ConversationTurnWriteServiceImpl;
import com.sya.ragnote.service.impl.note.NoteIndexWriteServiceImpl;
import com.sya.ragnote.service.impl.user.UserWriteServiceImpl;
import com.sya.ragnote.service.conversation.ConversationTurnWriteService;
import com.sya.ragnote.service.note.NoteIndexWriteService;
import com.sya.ragnote.service.user.UserWriteService;
import com.sya.ragnote.support.LockFixtures;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 真正执行 H2 写入，覆盖索引、账号与会话各组关联写入的提交及中途失败回滚。 */
class WriteTransactionTest {
    enum Operation { NOTE_SAVE, USER_STATUS, TURN_CLAIM, TURN_FINISH }

    static Stream<Arguments> cases() {
        return Arrays.stream(Operation.values()).flatMap(operation ->
                Stream.of(Arguments.of(operation, false), Arguments.of(operation, true)));
    }

    @ParameterizedTest
    @MethodSource("cases")
    void writesAreAtomicThroughSpringProxy(Operation operation, boolean failSecondWrite) {
        var ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        var jdbc = new JdbcTemplate(ds);
        jdbc.execute("CREATE TABLE changes(id INT PRIMARY KEY)");
        var users = mock(UserDao.class);
        var invitations = mock(InvitationDao.class);
        var notes = mock(NoteDao.class);
        var chunks = mock(NoteChunkDao.class);
        var turns = mock(ConversationDao.class);
        var counter = new AtomicInteger();
        var completions = new ArrayList<Integer>();
        Runnable write = () -> {
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
            int index = counter.incrementAndGet();
            jdbc.update("INSERT INTO changes VALUES(?)", index);
            if (index == 1) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int status) { completions.add(status); }
                });
            }
            if (index == 2 && failSecondWrite) {
                throw new ServiceSystemException(CommonResultEnum.INTERNAL_ERROR);
            }
        };
        doAnswer(call -> { write.run(); return null; }).when(notes).insert(any());
        doAnswer(call -> { write.run(); return null; }).when(chunks).insertAll(anyList());
        when(users.updateEnabled(anyLong(), anyBoolean(), anyBoolean())).thenAnswer(call -> { write.run(); return 1; });
        doAnswer(call -> { write.run(); return null; }).when(users).revokeSessions(anyLong());
        when(turns.expire(anyLong(), any())).thenAnswer(call -> { write.run(); return 1; });
        when(turns.claim(anyLong(), any(), any(), anyString(), anyString(), any())).thenAnswer(call -> { write.run(); return 1; });
        when(turns.finish(anyLong(), any(), any(), anyString())).thenAnswer(call -> { write.run(); return 1; });
        when(turns.touch(anyLong(), any())).thenAnswer(call -> { write.run(); return 1; });
        try (var context = new AnnotationConfigApplicationContext()) {
            context.register(RegistrationTransactionTest.Transactions.class);
            context.registerBean(DataSource.class, () -> ds);
            context.registerBean(UserDao.class, () -> users);
            context.registerBean(InvitationDao.class, () -> invitations);
            context.registerBean(NoteDao.class, () -> notes);
            context.registerBean(NoteChunkDao.class, () -> chunks);
            context.registerBean(ConversationDao.class, () -> turns);
            context.registerBean(NoteIndexWriteServiceImpl.class);
            context.registerBean(UserWriteServiceImpl.class);
            context.registerBean(ConversationTurnWriteServiceImpl.class);
            context.refresh();
            UUID id = UUID.randomUUID();
            UUID token = UUID.randomUUID();
            Runnable action = switch (operation) {
                case NOTE_SAVE -> () -> context.getBean(NoteIndexWriteService.class).save(new Note(), List.of(), Long.MAX_VALUE);
                case USER_STATUS -> () -> context.getBean(UserWriteService.class).updateStatus(1, true, false);
                case TURN_CLAIM -> () -> context.getBean(ConversationTurnWriteService.class).claim(1, id, id, "question", "hash", token);
                case TURN_FINISH -> () -> context.getBean(ConversationTurnWriteService.class).finish(1, id, token, "{}");
            };
            try (var guard = LockFixtures.acquired().acquire("transaction-test")) {
                if (failSecondWrite) assertThrows(ServiceSystemException.class, action::run);
                else action.run();
                // 代理返回时，事务已实际结束。
                assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
                assertEquals(List.of(failSecondWrite ? TransactionSynchronization.STATUS_ROLLED_BACK
                        : TransactionSynchronization.STATUS_COMMITTED), completions);
            }
            assertEquals(failSecondWrite ? 0 : 2, jdbc.queryForObject("SELECT count(*) FROM changes", Integer.class));
        } finally {
            jdbc.execute("DROP ALL OBJECTS");
        }
    }
}
