package tiktoc.follow.service;

/**
 * @author huangqiang 2025/5/18 下午12:41
 * @version 1.0
 * @since 1.0
 */

public interface IdempotencyService {

    /**
     * 尝试为给定的幂等性键执行操作。
     * 如果是第一次尝试（或之前的尝试未完成且锁已超时），则执行提供的操作。
     */
    boolean tryExecuteSimpleLock(String key, Runnable operation, long lockTimeoutSeconds);

    /**
     * 只尝试获取锁，业务逻辑由调用方处理
     * 尝试获取幂等性锁。
     */
    boolean tryAcquireLock(String key, long lockTimeoutSeconds);

    /**
     * 显式释放锁，通常与tryAcquireLock配合使用，或者在tryExecute的finally中补充
     * 如果锁不是通过超时自动释放的，则需要此方法。
     */
    void releaseLock(String key);

    boolean tryExecuteRLock(String key, Runnable operation, long lockTimeoutSeconds);

}