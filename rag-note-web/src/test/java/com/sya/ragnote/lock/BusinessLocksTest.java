package com.sya.ragnote.lock;

import com.sya.ragnote.config.RedisLockProperties;
import com.sya.ragnote.exception.ServiceSystemException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BusinessLocksTest {
    @Test
    void acquisitionUsesWatchdogAndUnlocksOnlyOwnedLocks() throws Exception {
        var client = mock(RedissonClient.class);
        var lock = mock(RLock.class);
        when(client.getLock("key")).thenReturn(lock);
        when(lock.tryLock(2000, TimeUnit.MILLISECONDS)).thenReturn(true);
        when(lock.isHeldByCurrentThread()).thenReturn(true);
        try (var guard = new BusinessLocks(client, new RedisLockProperties()).acquire("key")) {
            verify(lock, never()).unlock();
        }
        verify(lock).unlock();
    }

    @Test
    void busyAndInterruptedAcquisitionNeverUnlockOrContinue() throws Exception {
        var client = mock(RedissonClient.class);
        var lock = mock(RLock.class);
        when(client.getLock("key")).thenReturn(lock);
        var locks = new BusinessLocks(client, new RedisLockProperties());
        assertThrows(ServiceSystemException.class, () -> locks.acquire("key"));
        verify(lock, never()).unlock();
        when(lock.tryLock(2000, TimeUnit.MILLISECONDS)).thenThrow(new InterruptedException());
        try {
            assertThrows(ServiceSystemException.class, () -> locks.acquire("key"));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void lostOwnershipNeverUnlocksAnotherOwner() throws Exception {
        var client = mock(RedissonClient.class);
        var lock = mock(RLock.class);
        when(client.getLock("key")).thenReturn(lock);
        when(lock.tryLock(2000, TimeUnit.MILLISECONDS)).thenReturn(true);
        try (var guard = new BusinessLocks(client, new RedisLockProperties()).acquire("key")) {
            when(lock.isHeldByCurrentThread()).thenReturn(false);
        }
        verify(lock, never()).unlock();
    }

    @Test
    void rejectsOuterTransactionsBeforeRedisAccess() {
        var client = mock(RedissonClient.class);
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            assertThrows(ServiceSystemException.class,
                    () -> new BusinessLocks(client, new RedisLockProperties()).acquire("key"));
            verifyNoInteractions(client);
        } finally {
            TransactionSynchronizationManager.clear();
        }
    }
}
