package com.sya.ragnote.lock;

import com.sya.ragnote.config.RedisLockProperties;
import com.sya.ragnote.enums.result.LockResultEnum;
import com.sya.ragnote.exception.ServiceSystemException;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** 业务编排持有锁，独立事务代理返回后关闭 Guard，保证提交和回滚均发生在解锁前。 */
@Component
@RequiredArgsConstructor
public class BusinessLocks {
    private final RedissonClient client;
    private final RedisLockProperties properties;

    public Guard acquire(String key) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new ServiceSystemException(LockResultEnum.OUTER_TRANSACTION_NOT_ALLOWED);
        }
        try {
            RLock lock = client.getLock(key);
            // 此重载只传等待时间，自动启用 watchdog，避免固定租期短于模型或提交耗时。
            if (!lock.tryLock(properties.getWaitMillis(), TimeUnit.MILLISECONDS)) {
                throw new ServiceSystemException(LockResultEnum.RESOURCE_BUSY);
            }
            return new Guard(lock);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new ServiceSystemException(LockResultEnum.LOCK_INTERRUPTED, interrupted);
        } catch (ServiceSystemException business) {
            throw business;
        } catch (RuntimeException failure) {
            throw new ServiceSystemException(LockResultEnum.REDIS_UNAVAILABLE, failure);
        }
    }

    public record Guard(RLock lock) implements AutoCloseable {
        @Override
        public void close() {
            // RLock 按客户端和线程识别所有者；释放时不影响接替本次请求的持有者。
            if (lock.isHeldByCurrentThread()) lock.unlock();
        }
    }
}
