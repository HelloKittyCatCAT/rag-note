package com.sya.ragnote.support;

import com.sya.ragnote.config.RedisLockProperties;
import com.sya.ragnote.lock.BusinessLocks;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

/** 单元测试只模拟 Redis 网络层；事务和跨客户端测试另外验证。 */
public final class LockFixtures {
    private LockFixtures() {}
    public static BusinessLocks acquired() {
        var client = mock(RedissonClient.class);
        var lock = mock(RLock.class);
        when(client.getLock(anyString())).thenReturn(lock);
        try {
            when(lock.tryLock(anyLong(), any())).thenReturn(true);
        } catch (InterruptedException impossible) {
            throw new AssertionError(impossible);
        }
        when(lock.isHeldByCurrentThread()).thenReturn(true);
        return new BusinessLocks(client, new RedisLockProperties());
    }
}
