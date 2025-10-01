package tiktoc.follow.service.impl;


import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.service.RedisService;
import tiktoc.follow.service.IdempotencyService;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * redis幂等键分布式锁
 *
 * @author huangqiang 2025/5/18 下午1:27
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@Service
public class RedisIdempotencyService implements IdempotencyService {
    private static final String LOCK_VALUE = "LOCK_VALUE";
    private final RedisService redisService;
    private final RedissonClient redissonClient;

    @Autowired
    public RedisIdempotencyService(RedisService redisService, RedissonClient redissonClient) {
        this.redisService = redisService;
        this.redissonClient = redissonClient;
    }

    private static boolean doJob(Runnable operation, String lockName, RLock lock) {
        try {
            // redLock自动完成锁续期
            operation.run();
            return true;
        } catch (Exception e) {
            log.error("Exception during idempotent operation (Redisson lock) for key {}: ", lockName, e);
            return false;
        } finally {
            // 只有当前线程持有锁才释放
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    @Override
    public boolean tryExecuteSimpleLock(String key, Runnable operation, long lockTimeoutSeconds) {
        boolean acquired = tryAcquireLock(key, lockTimeoutSeconds);
        if (acquired) {
            try {
                operation.run();
                // 如果operation.run()执行时间可能超过lockTimeoutSeconds，锁可能会被其他请求获取
                // 业务操作完成后，锁会自动因超时而释放，不需要显式释放
                // 如果在操作成功后立即释放，可以调用 releaseLock(key)
                // 通常依赖超时释放更简单，避免业务成功但释放锁失败的问题
                return true;
            } catch (Exception e) {
                // 如果业务操作抛出异常，锁依然会因为超时而释放
                // - 如果操作失败后允许立即重试，则手动释放锁
                // - 如果操作失败后不应立即重试相同请求，则可以让锁超时释放，超时期间由于无法获得锁将无法重试，在锁超时后才允许重试
                log.error("Exception during idempotent operation for key {}: ", key, e);
                return false;
            } finally {
                releaseLock(key);
            }
        } else {
            log.warn("Idempotency lock not acquired for key: {}. Request likely a duplicate or previous one is still processing.", key);
            // 重复请求处理中
            return false;
        }
    }

    @Override
    public boolean tryAcquireLock(String key, long lockTimeoutSeconds) {
        String redisKey = CacheKeyPrefix.IDEMPOTENCY_KEY_PREFIX + key;
        Boolean acquired = redisService.setIfAbsent(redisKey, LOCK_VALUE, Duration.ofSeconds(lockTimeoutSeconds));
        if (acquired != null && acquired) {
            return true;
        } else {
            // 检查锁是否仍然存在，可能是因为之前的请求正在处理或者已经处理完成但锁未超时
            String currentValue = (String) redisService.get(redisKey);
            if (currentValue != null) {
                log.warn("Idempotency lock not acquired for key: {}. Lock already exists with value: {}", redisKey, currentValue);
            } else {
                // setIfAbsent与get之间lock过期
                log.warn("Idempotency lock not acquired for key: {}. setIfAbsent returned false/null but key does not exist, race condition or unexpected Redis behavior?", redisKey);
            }
            return false;
        }
    }

    @Override
    public void releaseLock(String key) {
        String redisKey = CacheKeyPrefix.IDEMPOTENCY_KEY_PREFIX + key;
        Boolean deleted = redisService.del(redisKey);
        if (deleted == null || !deleted) {
            log.warn("Attempted to release lock for key {} but it was not found or not deleted.", redisKey);
        }
    }

    @Override
    public boolean tryExecuteRLock(String key, Runnable operation, long lockTimeoutSeconds) {
        String lockName = CacheKeyPrefix.IDEMPOTENCY_KEY_PREFIX + key;
        RLock lock = redissonClient.getLock(lockName);
        boolean acquired = false;
        try {
            // 加分布式red-lock
            acquired = lock.tryLock(0, lockTimeoutSeconds, TimeUnit.SECONDS);
            if (acquired) {
                return doJob(operation, lockName, lock);
            } else {
                log.warn("Redisson lock not acquired for key: {}. Request likely a duplicate or previous one is still processing.", lockName);
                return false;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("Interrupted while trying to acquire Redisson lock for key: {}", lockName, e);
            return false;
        } finally {
            // 尝试释放：在已获得锁，并且为当前线程持有锁时才释放
            if (acquired && !lock.isHeldByCurrentThread() && lock.isLocked()) {
                log.warn("Lock {} was acquired but is no longer held by current thread after operation or exception.", lockName);
            } else if (!acquired && lock.isHeldByCurrentThread()) {
                log.error("Lock {} was NOT acquired but IS held by current thread. Releasing.", lockName);
                lock.unlock();
            }
        }
    }
}